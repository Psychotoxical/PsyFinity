package org.jellyfin.androidtv.ui.playback.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import org.jellyfin.androidtv.R

/** Lines at the chapter starts, drawn over the seek bar. */
class PsyChapterMarks @JvmOverloads constructor(
	context: Context,
	attrs: AttributeSet? = null,
) : View(context, attrs) {
	private val barHeight = resources.getDimension(androidx.leanback.R.dimen.lb_playback_transport_progressbar_bar_height)
	private val lineWidth = 2 * resources.displayMetrics.density
	private val paint = Paint().apply { color = ContextCompat.getColor(context, R.color.not_quite_black) }
	private var fractions = emptyList<Float>()

	fun setChapters(starts: List<Long>, duration: Long) {
		// The start of the video needs no mark.
		fractions = if (duration <= 0) emptyList() else starts.filter { it in 1..<duration }.map { it.toFloat() / duration }
		invalidate()
	}

	override fun onDraw(canvas: Canvas) {
		super.onDraw(canvas)
		// The seek bar insets its track by half its height on both ends.
		val track = width - barHeight
		val top = (height - barHeight) / 2
		for (fraction in fractions) {
			val x = barHeight / 2 + fraction * track
			canvas.drawRect(x - lineWidth / 2, top, x + lineWidth / 2, top + barHeight, paint)
		}
	}
}
