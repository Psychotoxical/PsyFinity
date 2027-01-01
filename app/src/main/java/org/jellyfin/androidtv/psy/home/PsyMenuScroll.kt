package org.jellyfin.androidtv.psy.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

internal val PSY_MENU_LINE_HEIGHT = 48.dp
private val FADE_HEIGHT = 36.dp

/** The libraries of the main menu. Scrolls with the focus once they do not fit; a soft edge shows that there is more. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PsyMenuScroll(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
	val scroll = rememberScrollState()
	val margin = with(LocalDensity.current) { PSY_MENU_LINE_HEIGHT.toPx() }
	// One more line stays visible around the focused one, so the soft edge never covers it
	val bringIntoView = remember(margin) {
		object : BringIntoViewSpec {
			override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) =
				menuScrollDistance(offset, size, containerSize, margin)
		}
	}
	CompositionLocalProvider(LocalBringIntoViewSpec provides bringIntoView) {
		Column(modifier = modifier.softEdges(scroll).verticalScroll(scroll), content = content)
	}
}

/** How far to scroll until the line at [offset] is visible with [margin] above and below it, 0 when it already is. */
internal fun menuScrollDistance(offset: Float, size: Float, containerSize: Float, margin: Float): Float {
	// In a very low menu the line itself matters more than what surrounds it
	val room = margin.coerceAtMost((containerSize - size) / 2).coerceAtLeast(0f)
	val above = offset - room
	val below = offset + size + room - containerSize
	return when {
		above < 0f -> above
		below > 0f -> below
		else -> 0f
	}
}

/** Fades out an edge only as far as content is hidden behind it. */
private fun Modifier.softEdges(scroll: ScrollState) = this
	.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
	.drawWithContent {
		drawContent()
		val top = scroll.value.toFloat().coerceAtMost(FADE_HEIGHT.toPx())
		val bottom = (scroll.maxValue - scroll.value).toFloat().coerceAtMost(FADE_HEIGHT.toPx())
		if (top > 0f) drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), endY = top), blendMode = BlendMode.DstIn)
		if (bottom > 0f) drawRect(
			Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - bottom, endY = size.height),
			blendMode = BlendMode.DstIn,
		)
	}

/** Menu lines scrolled out of sight lie behind the fixed parts: leaving those towards the screen edge must not jump there. */
internal fun Modifier.keepFocusFrom(edge: FocusDirection) = this
	.focusProperties { onExit = { if (requestedFocusDirection == edge) cancelFocusChange() } }
	.focusGroup()
