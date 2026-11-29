package org.jellyfin.androidtv.ui.playback.overlay.action

import org.jellyfin.androidtv.psy.components.tr
import android.content.Context
import android.view.View
import androidx.activity.ComponentDialog
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.psy.player.PsyTrackChoice
import org.jellyfin.androidtv.psy.player.PsyTrackDialog
import org.jellyfin.androidtv.psy.player.outputPanel
import org.jellyfin.androidtv.psy.player.currentAudioDevice
import org.jellyfin.androidtv.psy.player.isPassedThrough
import org.jellyfin.androidtv.psy.player.trackLine
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.jellyfin.androidtv.ui.playback.currentAudioMime
import org.jellyfin.androidtv.ui.playback.overlay.CustomPlaybackTransportControlGlue
import org.jellyfin.androidtv.ui.playback.overlay.VideoPlayerAdapter

class SelectAudioAction(
	context: Context,
	customPlaybackTransportControlGlue: CustomPlaybackTransportControlGlue,
) : CustomAction(context, customPlaybackTransportControlGlue) {
	private var popup: ComponentDialog? = null

	init {
		initializeWithIcon(R.drawable.ic_select_audio)
	}

	override fun handleClickAction(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
		view: View,
	) {
		val audioTracks = playbackController.currentStreamInfo?.selectableAudioStreams ?: return
		val currentAudioIndex = playbackController.audioStreamIndex
		videoPlayerAdapter.leanbackOverlayFragment.setFading(false)

		// Psy: own dialog with language, tags, codec and the current audio route instead of a plain popup menu.
		dismissPopup()
		val output = outputPanel(currentAudioDevice(context), isPassedThrough(context, playbackController.currentAudioMime()))
		popup = PsyTrackDialog.show(
			context = context,
			title = tr("Tonspur", "Audio track"),
			output = output,
			choices = audioTracks.map { PsyTrackChoice(it.index, trackLine(it), it.index == currentAudioIndex) },
			onPick = { index -> if (playbackController.hasFragment()) playbackController.switchAudioStream(index) },
			onDismiss = {
				videoPlayerAdapter.leanbackOverlayFragment.setFading(true)
				popup = null
			},
		)
	}

	fun dismissPopup() {
		popup?.dismiss()
	}
}
