package org.jellyfin.androidtv.ui.playback.overlay

import android.graphics.Bitmap
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import coil3.request.Disposable
import org.jellyfin.androidtv.R

/** How long the name of a chapter stays above the bar after jumping to it. */
private const val CHAPTER_NAME_MS = 3_000L

/** The seek bar's extras in the player row: preview picture, chapter marks and chapter name. */
class PsySeekPreview(private val row: View) {
	private val seekBar: View = row.findViewById(androidx.leanback.R.id.playback_progress)
	private val marks: PsyChapterMarks = row.findViewById(R.id.psy_chapter_marks)
	private val picture: ImageView = row.findViewById(R.id.psy_seek_preview)
	private val label: TextView = row.findViewById(R.id.psy_action_label)

	var provider: CustomSeekProvider? = null
	private var request: Disposable? = null
	private var loading = false
	private var wanted: Long? = null
	private var active = false
	private var shownName = ""
	// The label also names the focused button: only take away what was put there
	private val clearName = Runnable { if (label.text.toString() == shownName) label.text = "" }

	val isSeekBarFocused get() = seekBar.isFocused

	fun focusSeekBar() {
		seekBar.requestFocus()
	}

	fun setChapters(chapters: List<PsyChapter>, duration: Long) = marks.setChapters(chapters.map { it.startMs }, duration)

	fun show(position: Long, duration: Long, chapterName: String?) {
		active = true
		label.removeCallbacks(clearName)
		shownName = chapterName.orEmpty()
		label.text = shownName
		if (!chapterName.isNullOrEmpty()) label.postDelayed(clearName, CHAPTER_NAME_MS)
		moveTo(position.toFloat() / duration.coerceAtLeast(1))
		load(position)
	}

	fun hide() {
		active = false
		wanted = null
		loading = false
		request?.dispose()
		request = null
		picture.visibility = View.INVISIBLE
		picture.setImageDrawable(null)
	}

	// One picture at a time: a held key asks for more than can be loaded, only the newest position counts.
	private fun load(position: Long) {
		if (loading) {
			wanted = position
			return
		}
		wanted = null
		loading = true
		request = provider?.loadThumbnail(
			currentTimeMs = position,
			onPlaceholder = {},
			onLoaded = ::loaded,
			onFailed = ::finished,
		)
		if (request == null) loading = false
	}

	private fun loaded(bitmap: Bitmap) {
		if (!active) return
		picture.setImageBitmap(bitmap)
		picture.visibility = View.VISIBLE
		finished()
	}

	private fun finished() {
		loading = false
		if (active) wanted?.let(::load)
	}

	private fun moveTo(fraction: Float) {
		val bar = IntArray(2).also(seekBar::getLocationInWindow)
		val parent = IntArray(2).also((picture.parent as View)::getLocationInWindow)
		val width = picture.width.takeIf { it > 0 } ?: (picture.layoutParams.height * 16 / 9)
		val left = bar[0] - parent[0]
		val center = left + fraction * seekBar.width
		picture.translationX = (center - width / 2f).coerceIn(left.toFloat(), (left + seekBar.width - width).coerceAtLeast(left).toFloat())
	}
}
