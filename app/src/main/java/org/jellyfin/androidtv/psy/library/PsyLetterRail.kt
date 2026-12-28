package org.jellyfin.androidtv.psy.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text

val PSY_LETTER_RAIL_WIDTH = 38.dp

/**
 * The letters at the right edge of a list. It takes the focus as a whole: up and down pick the letter,
 * OK, left and Back return to the list. [used] is null while the letters of the library are still loading.
 */
@Composable
fun PsyLetterRail(
	selected: Char?,
	used: Set<Char>?,
	onPick: (Char) -> Unit,
	onClose: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val focus = remember { FocusRequester() }
	LaunchedEffect(Unit) { focus.requestFocus() }
	BackHandler(onBack = onClose)

	Column(
		modifier = modifier
			.width(PSY_LETTER_RAIL_WIDTH)
			.fillMaxHeight()
			.clip(RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp))
			.background(PsyColors.crust.copy(alpha = 0.95f))
			.padding(vertical = 3.dp, horizontal = 5.dp)
			.focusRequester(focus)
			.onPreviewKeyEvent { event ->
				val down = event.type == KeyEventType.KeyDown
				when (event.key) {
					Key.DirectionUp, Key.DirectionDown -> {
						if (down && selected != null && used != null) {
							val next = nextLetter(selected, if (event.key == Key.DirectionUp) -1 else 1, used)
							if (next != selected) onPick(next)
						}
						true
					}
					Key.DirectionLeft -> {
						// On release, so the held key does not go on to open the side menu.
						if (!down) onClose()
						true
					}
					Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
						// On release, so the line that gets the focus does not take the rest of the press as a click.
						if (!down) onClose()
						true
					}
					Key.DirectionRight -> true
					else -> false
				}
			}
			.focusable()
			.clearAndSetSemantics { contentDescription = tr("Buchstabe ${selected ?: ""}", "Letter ${selected ?: ""}") },
	) {
		psyLetters.forEach { letter ->
			val current = letter == selected
			Box(
				modifier = Modifier
					.weight(if (current) 1.35f else 1f)
					.fillMaxWidth()
					.clip(RoundedCornerShape(4.dp))
					.background(if (current) PsyColors.mauve else PsyColors.mauve.copy(alpha = 0f)),
				contentAlignment = Alignment.Center,
			) {
				Text(
					letter.toString(),
					color = when {
						current -> PsyColors.crust
						used != null && letter !in used -> PsyColors.overlay0.copy(alpha = 0.7f)
						else -> PsyColors.text
					},
					fontSize = if (current) 13.sp else 11.5.sp,
					lineHeight = 14.sp,
					fontFamily = PsyType.body,
					fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
					maxLines = 1,
				)
			}
		}
	}
}
