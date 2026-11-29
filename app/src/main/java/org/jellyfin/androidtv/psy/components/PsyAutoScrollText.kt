package org.jellyfin.androidtv.psy.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jellyfin.androidtv.psy.info.AUTO_SCROLL_PAUSE_MS
import org.jellyfin.androidtv.psy.info.autoScrollDurationMs
import org.jellyfin.androidtv.ui.base.Text

/**
 * Plot text that scrolls by itself when it is longer than its box: pause at the top, slowly to the end,
 * pause, back to the top, again. Without [autoScroll] it is cut with an ellipsis as before.
 */
@Composable
fun PsyAutoScrollText(
	text: String,
	color: Color,
	autoScroll: Boolean,
	fontSize: TextUnit = 12.5.sp,
	lineHeight: TextUnit = 17.sp,
	fallbackMaxLines: Int = 7,
	modifier: Modifier = Modifier,
) {
	if (!autoScroll) {
		Text(text, color = color, fontSize = fontSize, lineHeight = lineHeight, maxLines = fallbackMaxLines, overflow = TextOverflow.Ellipsis, modifier = modifier)
		return
	}
	val scroll = rememberScrollState()
	val density = LocalDensity.current.density
	LaunchedEffect(text, scroll.maxValue) {
		scroll.scrollTo(0)
		val distance = scroll.maxValue
		if (distance <= 0) return@LaunchedEffect
		while (true) {
			delay(AUTO_SCROLL_PAUSE_MS)
			scroll.animateScrollTo(distance, tween(durationMillis = autoScrollDurationMs(distance, density), easing = LinearEasing))
			delay(AUTO_SCROLL_PAUSE_MS)
			scroll.animateScrollTo(0, tween(durationMillis = 600))
		}
	}
	// The box scrolls only by itself; the remote moves the focus, never the text.
	// Lines leaving the box fade out at the edges instead of being cut in half.
	val fade = scroll.maxValue > 0
	Text(
		text,
		color = color,
		fontSize = fontSize,
		lineHeight = lineHeight,
		modifier = modifier
			.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
			.drawWithContent {
				drawContent()
				if (fade) {
					val top = if (scroll.value > 0) 0.12f else 0f
					val bottom = if (scroll.value < scroll.maxValue) 0.88f else 1f
					drawRect(
						brush = Brush.verticalGradient(
							0f to Color.Transparent.takeIf { top > 0f }.let { it ?: Color.Black },
							top to Color.Black,
							bottom to Color.Black,
							1f to if (bottom < 1f) Color.Transparent else Color.Black,
						),
						blendMode = BlendMode.DstIn,
					)
				}
			}
			.verticalScroll(scroll, enabled = false),
	)
}
