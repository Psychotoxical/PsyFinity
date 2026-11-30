package org.jellyfin.androidtv.psy.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jellyfin.androidtv.psy.theme.PsyColors

/** Softly pulsing green dot: something new is waiting here (wishes). */
@Composable
fun PsyNewDot(modifier: Modifier = Modifier, size: Dp = 9.dp, color: Color = PsyColors.green) {
	val transition = rememberInfiniteTransition(label = "new-dot")
	val alpha by transition.animateFloat(
		initialValue = 1f,
		targetValue = 0.3f,
		animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
		label = "new-dot-alpha",
	)
	Box(modifier = modifier.size(size).alpha(alpha).background(color, CircleShape))
}
