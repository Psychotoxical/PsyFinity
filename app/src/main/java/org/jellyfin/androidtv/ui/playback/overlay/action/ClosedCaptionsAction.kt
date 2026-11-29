package org.jellyfin.androidtv.ui.playback.overlay.action

import org.jellyfin.androidtv.psy.components.tr
import android.content.Context
import android.view.View
import androidx.activity.ComponentDialog
import android.widget.Toast
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.psy.player.PsyTrackChoice
import org.jellyfin.androidtv.psy.player.PsyTrackDialog
import org.jellyfin.androidtv.psy.player.PsyTrackLine
import org.jellyfin.androidtv.psy.player.trackLine
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.jellyfin.androidtv.ui.playback.overlay.CustomPlaybackTransportControlGlue
import org.jellyfin.androidtv.ui.playback.overlay.VideoPlayerAdapter
import org.jellyfin.androidtv.ui.playback.setSubtitleIndex
import org.jellyfin.sdk.model.api.MediaStreamType
import timber.log.Timber

class ClosedCaptionsAction(
	context: Context,
	customPlaybackTransportControlGlue: CustomPlaybackTransportControlGlue,
) : CustomAction(context, customPlaybackTransportControlGlue) {
	private var popup: ComponentDialog? = null

	init {
		initializeWithIcon(R.drawable.ic_select_subtitle)
	}

	override fun handleClickAction(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
		view: View,
	) {
		if (playbackController.currentStreamInfo == null) {
			Timber.w("StreamInfo null trying to obtain subtitles")
			Toast.makeText(context, "Unable to obtain subtitle info", Toast.LENGTH_LONG).show()
			return
		}

		videoPlayerAdapter.leanbackOverlayFragment.setFading(false)
		removePopup()

		// Psy: own dialog with language, tags and format; "Aus" first as upstream.
		val current = playbackController.subtitleStreamIndex
		val off = PsyTrackChoice(-1, PsyTrackLine(tr("Aus", "Off"), emptyList(), ""), current == -1)
		val subtitles = playbackController.currentMediaSource.mediaStreams.orEmpty()
			.filter { it.type == MediaStreamType.SUBTITLE }
			.map { PsyTrackChoice(it.index, trackLine(it), it.index == current) }
		popup = PsyTrackDialog.show(
			context = context,
			title = tr("Untertitel", "Subtitles"),
			output = null,
			choices = listOf(off) + subtitles,
			// The player may have ended meanwhile (dialog over Next Up): then there is nothing to switch.
			onPick = { index -> if (playbackController.hasFragment()) playbackController.setSubtitleIndex(index) },
			onDismiss = {
				videoPlayerAdapter.leanbackOverlayFragment.setFading(true)
				popup = null
			},
		)
	}

	fun removePopup() {
		popup?.dismiss()
	}
}
