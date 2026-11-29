package org.jellyfin.androidtv.psy.components

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.psy.library.PsyContextActionRunner
import org.jellyfin.androidtv.psy.library.contextActions
import org.jellyfin.androidtv.psy.library.contextLabel
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.sdk.model.api.BaseItemDto
import org.koin.compose.koinInject
import timber.log.Timber

/** What the menu does with one key event while [armed] says whether a fresh OK press has been seen. */
data class MenuKeyGate(val consume: Boolean, val armed: Boolean)

/**
 * The menu opens while OK may still be held (long press): its repeats and its release would land on the
 * first entry and choose it. Until a fresh OK press arrives, OK repeats and releases are swallowed.
 */
fun menuKeyGate(armed: Boolean, confirmKey: Boolean, down: Boolean, repeatCount: Int): MenuKeyGate = when {
	!confirmKey || armed -> MenuKeyGate(consume = false, armed = armed)
	down && repeatCount == 0 -> MenuKeyGate(consume = false, armed = true)
	else -> MenuKeyGate(consume = true, armed = false)
}

private val confirmKeys = setOf(android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_NUMPAD_ENTER)

/**
 * Context menu (OK long press or menu key) in the style of design 10.
 * [onChanged] runs after an action that changes the item, so the caller can reload its lists.
 */
@Composable
fun PsyContextMenu(
	item: BaseItemDto,
	inContinueList: Boolean,
	isFile: Boolean,
	withDetails: Boolean = true,
	/** Scope of the calling screen: the action keeps running after the dialog closes. */
	scope: CoroutineScope,
	onDismiss: () -> Unit,
	onChanged: () -> Unit,
) {
	val runner = koinInject<PsyContextActionRunner>()
	val context = LocalActivity.current ?: return
	val actions = remember(item) { contextActions(item, inContinueList, isFile, withDetails) }
	val position = item.userData?.playbackPositionTicks ?: 0

	PsyChoiceMenu(
		title = item.name.orEmpty(),
		labels = actions.map { contextLabel(it, position) },
		onDismiss = onDismiss,
		onChoose = { index ->
			val action = actions[index]
			scope.launch {
				try {
					if (runner.run(action, item, context)) onChanged()
				} catch (error: CancellationException) {
					throw error
				} catch (error: Exception) {
					Timber.w(error, "Context action %s failed", action)
				}
			}
		},
	)
}

/** Small menu with a title and [labels]; closes itself before [onChoose] runs. Safe to open with a long press. */
@Composable
fun PsyChoiceMenu(
	title: String,
	labels: List<String>,
	onDismiss: () -> Unit,
	onChoose: (index: Int) -> Unit,
) {
	val firstFocus = remember { FocusRequester() }
	var armed by remember { mutableStateOf(false) }

	Dialog(onDismissRequest = onDismiss) {
		Column(
			modifier = Modifier
				.width(270.dp)
				.clip(RoundedCornerShape(6.dp))
				.background(PsyColors.mantle)
				.padding(bottom = 5.dp)
				.onPreviewKeyEvent { event ->
					val native = event.nativeKeyEvent
					val gate = menuKeyGate(armed, native.keyCode in confirmKeys, event.type == KeyEventType.KeyDown, native.repeatCount)
					armed = gate.armed
					gate.consume
				},
		) {
			Text(
				text = title,
				color = PsyColors.text,
				fontSize = 14.sp,
				fontFamily = PsyType.display,
				fontWeight = FontWeight.Medium,
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier
					.fillMaxWidth()
					.background(PsyColors.surface0)
					.padding(horizontal = 14.dp, vertical = 11.dp),
			)
			labels.forEachIndexed { index, label ->
				PsyListRow(
					headline = label,
					onClick = {
						onDismiss()
						onChoose(index)
					},
					modifier = Modifier
						.fillMaxWidth()
						.padding(horizontal = 5.dp, vertical = 2.dp)
						.then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
				)
			}
		}
	}

	LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }
}
