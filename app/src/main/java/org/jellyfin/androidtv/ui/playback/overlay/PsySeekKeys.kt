package org.jellyfin.androidtv.ui.playback.overlay

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import org.jellyfin.androidtv.psy.player.PsyScrubber
import org.jellyfin.androidtv.psy.player.chapterTarget
import org.jellyfin.androidtv.util.Utils

/** A chapter of the playing video. */
data class PsyChapter(val startMs: Long, val name: String?)

val VideoPlayerAdapter.chapters: List<PsyChapter>
	get() = currentlyPlayingItem?.chapters.orEmpty()
		.map { PsyChapter(it.startPositionTicks / 10_000, it.name) }
		.sortedBy { it.startMs }

/** Presses within this time after a release are added to the same jump. */
private const val PRESS_PAUSE_MS = 350L

/** Without a further key event the search ends by itself, in case the release never arrives. */
private const val LOST_RELEASE_MS = 1_500L

/** As long as this after a chapter jump, up and down keep changing chapters although the bar is visible. */
private const val CHAPTER_KEYS_MS = 3_000L

/**
 * Seeking with the remote. A short press jumps, a held key searches faster and faster and jumps on release,
 * back cancels. Up and down change chapters while the bar is hidden. Playback continues during the search.
 */
class PsySeekKeys(
	private val adapter: VideoPlayerAdapter,
	private val glue: CustomPlaybackTransportControlGlue,
	forwardMs: Long,
	backMs: Long,
) {
	private val handler = Handler(Looper.getMainLooper())
	private val scrubber = PsyScrubber(forwardMs, backMs)
	private val commitTask = Runnable { commit() }
	private var activeKey = KeyEvent.KEYCODE_UNKNOWN
	private var chapterKeysUntil = 0L

	/** Returns true when the key was used for seeking. */
	fun onKey(keyCode: Int, event: KeyEvent, barVisible: Boolean): Boolean {
		// A new press of the same key means its release got lost.
		val newPress = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
		if (keyCode == activeKey && !newPress) return continueKey(event)
		if (event.action != KeyEvent.ACTION_DOWN) return false
		if (scrubber.target != null && keyCode in cancelKeys) {
			cancel()
			return true
		}
		if (scrubber.target != null && keyCode in confirmKeys) {
			activeKey = keyCode
			commit()
			return true
		}
		// A key still held after cancelling must not start the seek bar's own search.
		if (event.repeatCount > 0 && keyCode in directionKeys && glue.isSeekBarFocused) return true
		if (event.repeatCount > 0 || adapter.isLiveTv || !adapter.canSeek() || adapter.duration <= 0) return false

		val direction = when (keyCode) {
			KeyEvent.KEYCODE_DPAD_LEFT -> if (!barVisible || glue.isSeekBarFocused) -1 else return false
			KeyEvent.KEYCODE_DPAD_RIGHT -> if (!barVisible || glue.isSeekBarFocused) 1 else return false
			in rewindKeys -> -1
			in forwardKeys -> 1
			KeyEvent.KEYCODE_DPAD_UP -> return chapter(1, keyCode, event, barVisible)
			KeyEvent.KEYCODE_DPAD_DOWN -> return chapter(-1, keyCode, event, barVisible)
			else -> return false
		}
		chapterKeysUntil = 0
		activeKey = keyCode
		glue.focusSeekBar()
		scrubber.press(direction, event.eventTime, adapter.currentPosition, maxPosition())
		show(chapterName = null)
		commitIn(LOST_RELEASE_MS)
		return true
	}

	/** Forgets a running search without seeking. */
	fun cancel() {
		handler.removeCallbacks(commitTask)
		scrubber.take()
		activeKey = KeyEvent.KEYCODE_UNKNOWN
		chapterKeysUntil = 0
		adapter.setScrubPosition(-1)
		glue.hideSeekPreview()
	}

	private fun continueKey(event: KeyEvent): Boolean {
		if (event.action == KeyEvent.ACTION_UP) {
			activeKey = KeyEvent.KEYCODE_UNKNOWN
			if (scrubber.held) commit() else if (scrubber.target != null) commitIn(PRESS_PAUSE_MS)
			return true
		}
		val chapterKey = event.keyCode == KeyEvent.KEYCODE_DPAD_UP || event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
		if (event.action == KeyEvent.ACTION_DOWN && !chapterKey && scrubber.hold(event.eventTime) != null) {
			show(chapterName = null)
			commitIn(LOST_RELEASE_MS)
		}
		return true
	}

	private fun chapter(direction: Int, keyCode: Int, event: KeyEvent, barVisible: Boolean): Boolean {
		if (barVisible && event.eventTime > chapterKeysUntil) return false
		val chapters = adapter.chapters
		if (chapters.size < 2) return false

		chapterKeysUntil = event.eventTime + CHAPTER_KEYS_MS
		activeKey = keyCode
		glue.focusSeekBar()
		val position = scrubber.target ?: adapter.currentPosition
		val target = chapterTarget(chapters.map { it.startMs }, position, direction) ?: return true
		scrubber.jump(target, maxPosition())
		show(chapterName = chapters.last { it.startMs <= target }.name)
		commitIn(LOST_RELEASE_MS)
		return true
	}

	private fun maxPosition() = Utils.getSafeSeekPosition(adapter.duration, adapter.duration)

	private fun show(chapterName: String?) {
		val target = scrubber.target ?: return
		adapter.setScrubPosition(target)
		glue.showSeekPreview(target, chapterName)
	}

	private fun commitIn(delay: Long) {
		handler.removeCallbacks(commitTask)
		handler.postDelayed(commitTask, delay)
	}

	private fun commit() {
		handler.removeCallbacks(commitTask)
		val target = scrubber.take() ?: return
		adapter.seekTo(target)
		adapter.setScrubPosition(-1)
		glue.hideSeekPreview()
	}

	private companion object {
		val directionKeys = setOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)
		val confirmKeys = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER)
		val forwardKeys = setOf(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2)
		val rewindKeys = setOf(KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2)
		val cancelKeys = setOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE)
	}
}
