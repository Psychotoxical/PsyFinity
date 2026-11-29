package org.jellyfin.androidtv.psy.player

import android.content.Context
import android.view.ViewGroup
import androidx.activity.ComponentDialog
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.components.PsyListRow
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text

/** One choice in the dialog; [id] is the stream index (or -1 for "Aus"). */
data class PsyTrackChoice(val id: Int, val line: PsyTrackLine, val checked: Boolean)

/**
 * Audio or subtitle choice in Psy look (mockup 9), shown over the player.
 * [route] is the "Ausgabe gerade" line of the audio dialog.
 */
object PsyTrackDialog {
	private var open: ComponentDialog? = null

	/** Closes an open dialog: the player ended or moved to another item, its tracks no longer apply. */
	@JvmStatic
	fun dismissOpen() {
		open?.takeIf { it.isShowing }?.dismiss()
		open = null
	}

	fun show(
		context: Context,
		title: String,
		route: String?,
		choices: List<PsyTrackChoice>,
		onPick: (Int) -> Unit,
		onDismiss: () -> Unit,
	): ComponentDialog {
		val dialog = ComponentDialog(context, R.style.Theme_Jellyfin_Dialog)
		val view = ComposeView(context).apply {
			setContent {
				PsyTrackList(title, route, choices) { id ->
					dialog.dismiss()
					onPick(id)
				}
			}
		}
		dialog.setContentView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
		dialog.setOnDismissListener {
			if (open === dialog) open = null
			onDismiss()
		}
		dismissOpen()
		open = dialog
		dialog.show()
		return dialog
	}
}

@Composable
private fun PsyTrackList(title: String, route: String?, choices: List<PsyTrackChoice>, onPick: (Int) -> Unit) {
	val checkedIndex = choices.indexOfFirst { it.checked }.coerceAtLeast(0)
	val focus = remember { FocusRequester() }
	val listState = rememberLazyListState(initialFirstVisibleItemIndex = (checkedIndex - 3).coerceAtLeast(0))
	Column(modifier = Modifier.width(420.dp).clip(RoundedCornerShape(6.dp)).background(PsyColors.mantle)) {
		Column(modifier = Modifier.fillMaxWidth().background(PsyColors.surface0).padding(horizontal = 16.dp, vertical = 10.dp)) {
			Text(title, color = PsyColors.text, fontSize = 15.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium)
			route?.let { Text("Ausgabe gerade: $it", color = PsyColors.mauve, fontSize = 12.sp) }
		}
		LazyColumn(state = listState, modifier = Modifier.heightIn(max = 360.dp).padding(5.dp)) {
			itemsIndexed(choices) { index, choice ->
				PsyListRow(
					headline = (listOf(choice.line.title) + choice.line.tags).joinToString(" · "),
					onClick = { onPick(choice.id) },
					modifier = Modifier.fillMaxWidth().then(if (index == checkedIndex) Modifier.focusRequester(focus) else Modifier),
					leading = { focused ->
						Box(modifier = Modifier.size(14.dp), contentAlignment = Alignment.Center) {
							if (choice.checked) {
								Image(imageVector = PsyIcons.check, contentDescription = null, colorFilter = ColorFilter.tint(if (focused) PsyColors.crust else PsyColors.green), modifier = Modifier.size(14.dp))
							}
						}
					},
					trailing = { focused ->
						Text(choice.line.detail, color = if (focused) PsyColors.mantle else PsyColors.subtext0, fontSize = 11.sp, fontFamily = PsyType.mono, maxLines = 1)
					},
				)
			}
		}
	}
	LaunchedEffect(Unit) {
		withFrameNanos { }
		runCatching { focus.requestFocus() }
	}
}
