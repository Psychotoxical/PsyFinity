package org.jellyfin.androidtv.psy.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text

/** Dimmed panel laid over the fanart background. */
@Composable
fun PsyPanel(
	modifier: Modifier = Modifier,
	shape: Shape = RoundedCornerShape(6.dp),
	content: @Composable BoxScope.() -> Unit,
) {
	Box(
		modifier = modifier
			.clip(shape)
			.background(PsyColors.panel),
		content = content,
	)
}

/** Pause before and between the runs of a long focused title. */
private const val MARQUEE_DELAY_MS = 1_500

/**
 * One line in a Psy list: focused = mauve surface with crust text.
 * [onLongClick] is reserved for the context menu (long press OK).
 */
@Composable
fun PsyListRow(
	headline: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	supporting: String? = null,
	onLongClick: (() -> Unit)? = null,
	onFocus: () -> Unit = {},
	leading: (@Composable (focused: Boolean) -> Unit)? = null,
	trailing: (@Composable (focused: Boolean) -> Unit)? = null,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	LaunchedEffect(focused) { if (focused) onFocus() }

	val textColor = if (focused) PsyColors.crust else PsyColors.text
	val supportColor = if (focused) PsyColors.mantle else PsyColors.subtext0

	Row(
		modifier = modifier
			.heightIn(min = if (supporting == null) 37.dp else 48.dp)
			.clip(RoundedCornerShape(4.dp))
			.background(if (focused) PsyColors.mauve else PsyColors.mantle.copy(alpha = 0f))
			.combinedClickable(
				interactionSource = interactionSource,
				indication = null,
				role = Role.Button,
				onClick = onClick,
				onLongClick = onLongClick,
			)
			.padding(horizontal = 12.dp, vertical = 5.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(10.dp),
	) {
		leading?.invoke(focused)
		Column(modifier = Modifier.weight(1f)) {
			Text(
				text = headline,
				color = textColor,
				fontSize = 14.sp,
				fontFamily = PsyType.body,
				fontWeight = FontWeight.Medium,
				maxLines = 1,
				// The focused line shows its whole title: a long one runs slowly to the left, the others keep the dots.
				overflow = if (focused) TextOverflow.Clip else TextOverflow.Ellipsis,
				modifier = if (focused) {
					Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = MARQUEE_DELAY_MS, repeatDelayMillis = MARQUEE_DELAY_MS, spacing = MarqueeSpacing(48.dp), velocity = 30.dp)
				} else {
					Modifier
				},
			)
			if (supporting != null) {
				Text(
					text = supporting,
					color = supportColor,
					fontSize = 11.sp,
					fontFamily = PsyType.body,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}
		}
		trailing?.invoke(focused)
	}
}

/** Media flag chip such as "2160p" or "DTS-HD MA 7.1". */
@Composable
fun PsyFlag(text: String, highlighted: Boolean = false) {
	val color = if (highlighted) PsyColors.mauve else PsyColors.surface1
	Text(
		text = text,
		color = if (highlighted) PsyColors.mauve else PsyColors.text,
		fontSize = 10.sp,
		fontFamily = PsyType.mono,
		fontWeight = FontWeight.Medium,
		maxLines = 1,
		modifier = Modifier
			.border(1.dp, color, RoundedCornerShape(3.dp))
			.background(PsyColors.base.copy(alpha = 0.8f), RoundedCornerShape(3.dp))
			.padding(horizontal = 7.dp, vertical = 3.dp),
	)
}

/** The PsyFinity wordmark in the accent gradient (mauve to blue). */
@Composable
fun PsyWordmark(modifier: Modifier = Modifier, height: Int = 29) {
	Image(
		painter = painterResource(R.drawable.psy_wordmark),
		contentDescription = "PsyFinity",
		modifier = modifier.height(height.dp),
	)
}
