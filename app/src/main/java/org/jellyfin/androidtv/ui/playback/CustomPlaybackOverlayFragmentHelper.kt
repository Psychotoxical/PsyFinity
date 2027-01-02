package org.jellyfin.androidtv.ui.playback

import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.model.DataRefreshService
import org.jellyfin.androidtv.data.repository.ItemMutationRepository
import org.jellyfin.androidtv.psy.player.PsySceneCastDialog
import org.jellyfin.androidtv.psy.player.PsySceneTimeline
import org.jellyfin.androidtv.ui.GuideChannelHeader
import org.jellyfin.androidtv.ui.asTimerInfoDto
import org.jellyfin.androidtv.ui.livetv.TvManager
import org.jellyfin.androidtv.ui.playback.overlay.SkipOffer
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.liveTvApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.koin.android.ext.android.inject
import timber.log.Timber
import java.time.Instant
import java.util.UUID
import kotlin.time.Duration

fun CustomPlaybackOverlayFragment.toggleFavorite() {
	val header = mSelectedProgramView as? GuideChannelHeader
	val channel = header?.channel ?: return

	val itemMutationRepository by inject<ItemMutationRepository>()
	val dataRefreshService by inject<DataRefreshService>()

	lifecycleScope.launch {
		runCatching {
			val userData = itemMutationRepository.setFavorite(
				item = header.channel.id,
				favorite = !(channel.userData?.isFavorite ?: false)
			)

			header.channel = header.channel.copy(userData = userData)
			header.findViewById<View>(R.id.favImage).isVisible = userData.isFavorite
			dataRefreshService.lastFavoriteUpdate = Instant.now()
		}
	}
}

fun CustomPlaybackOverlayFragment.refreshSelectedProgram() {
	val api by inject<ApiClient>()

	lifecycleScope.launch {
		runCatching {
			val item = withContext(Dispatchers.IO) {
				api.userLibraryApi.getItem(mSelectedProgram.id).content
			}
			mSelectedProgram = item
		}.onFailure { error ->
			Timber.e(error, "Unable to get program details")
		}

		detailUpdateInternal();
	}
}

fun CustomPlaybackOverlayFragment.playChannel(id: UUID) {
	val api by inject<ApiClient>()
	val playbackControllerContainer by inject<PlaybackControllerContainer>()

	lifecycleScope.launch {
		runCatching {
			withContext(Dispatchers.IO) {
				api.userLibraryApi.getItem(id).content
			}
		}.fold(
			onSuccess = { channel ->
				playbackControllerContainer.playbackController?.setItems(listOf(channel))
				playbackControllerContainer.playbackController?.play(0)
			},
			onFailure = {
				Toast.makeText(
					requireContext(),
					getString(R.string.msg_video_playback_error),
					Toast.LENGTH_LONG
				).show()

				closePlayer()
			},
		)
	}
}

fun CustomPlaybackOverlayFragment.cancelTimer(id: String) {
	val api by inject<ApiClient>()
	val playbackControllerContainer by inject<PlaybackControllerContainer>()

	lifecycleScope.launch {
		runCatching {
			withContext(Dispatchers.IO) {
				api.liveTvApi.cancelTimer(id)
			}
		}.fold(
			onSuccess = {
				Toast.makeText(
					requireContext(),
					getString(R.string.msg_recording_cancelled),
					Toast.LENGTH_LONG
				).show()
				playbackControllerContainer.playbackController?.updateTvProgramInfo()
				TvManager.forceReload()
			},
			onFailure = {
				Toast.makeText(
					requireContext(),
					getString(R.string.msg_unable_to_cancel),
					Toast.LENGTH_LONG
				).show()

				closePlayer()
			},
		)
	}
}

fun CustomPlaybackOverlayFragment.cancelSeriesTimer(id: String) {
	val api by inject<ApiClient>()
	val playbackControllerContainer by inject<PlaybackControllerContainer>()

	lifecycleScope.launch {
		runCatching {
			withContext(Dispatchers.IO) {
				api.liveTvApi.cancelSeriesTimer(id)
			}
		}.fold(
			onSuccess = {
				Toast.makeText(
					requireContext(),
					getString(R.string.msg_recording_cancelled),
					Toast.LENGTH_LONG
				).show()
				playbackControllerContainer.playbackController?.updateTvProgramInfo()
				TvManager.forceReload()
			},
			onFailure = {
				Toast.makeText(
					requireContext(),
					getString(R.string.msg_unable_to_cancel),
					Toast.LENGTH_LONG
				).show()

				closePlayer()
			},
		)
	}
}

fun CustomPlaybackOverlayFragment.recordProgram(program: BaseItemDto, isSeries: Boolean) {
	val api by inject<ApiClient>()
	val playbackControllerContainer by inject<PlaybackControllerContainer>()

	lifecycleScope.launch {
		runCatching {
			withContext(Dispatchers.IO) {
				val defaultTimer by api.liveTvApi.getDefaultTimer(program.id.toString())

				if (isSeries) {
					api.liveTvApi.createSeriesTimer(defaultTimer)
				} else {
					api.liveTvApi.createTimer(defaultTimer.asTimerInfoDto())
				}
			}
		}.fold(
			onSuccess = {
				Toast.makeText(
					requireContext(),
					getString(R.string.msg_set_to_record),
					Toast.LENGTH_LONG
				).show()
				playbackControllerContainer.playbackController?.updateTvProgramInfo()
				TvManager.forceReload()
			},
			onFailure = {
				Toast.makeText(
					requireContext(),
					getString(R.string.msg_unable_to_create_recording),
					Toast.LENGTH_LONG
				).show()
			}
		)
	}
}

/** Who is on screen when in the playing file, null while unknown or when the server cannot tell. */
val CustomPlaybackOverlayFragment.sceneTimeline: PsySceneTimeline?
	get() {
		val playbackControllerContainer by inject<PlaybackControllerContainer>()
		return sceneCast.timelineOf(playbackControllerContainer.playbackController?.currentMediaSource?.id)
	}

fun CustomPlaybackOverlayFragment.loadSceneCast() {
	val api by inject<ApiClient>()
	val playbackControllerContainer by inject<PlaybackControllerContainer>()
	val sourceId = playbackControllerContainer.playbackController?.currentMediaSource?.id

	lifecycleScope.launch {
		withContext(Dispatchers.IO) { sceneCast.load(api, sourceId) }
		leanbackOverlayFragment?.sceneCastChanged()
	}
}

fun CustomPlaybackOverlayFragment.showSceneCast() {
	val api by inject<ApiClient>()
	val playbackControllerContainer by inject<PlaybackControllerContainer>()
	val position = playbackControllerContainer.playbackController?.currentPosition ?: return
	val actors = sceneTimeline?.actorsAt(position) ?: return

	// Pausing would bring the controls up behind the row; the next key in the player allows them again.
	leanbackOverlayFragment.setShouldShowOverlay(false)
	PsySceneCastDialog.show(requireContext(), api, actors) { keyCode, event -> onKey(view, keyCode, event) }
}

fun CustomPlaybackOverlayFragment.askToSkip(start: Duration, end: Duration) {
	binding.skipOverlay.offer = SkipOffer(start, end)
}
