package org.jellyfin.androidtv.psy.player

import org.jellyfin.androidtv.psy.components.tr
import android.content.Context
import android.view.ViewGroup
import androidx.activity.ComponentDialog
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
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
 * Audio or subtitle choice in Psy look (design 9), shown over the player: the tracks on the left with
 * language and tags above, codec below; for audio a right column with where the sound goes now.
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
		output: PsyOutputPanel?,
		choices: List<PsyTrackChoice>,
		onPick: (Int) -> Unit,
		onDismiss: () -> Unit,
	): ComponentDialog {
		val dialog = ComponentDialog(context, R.style.Theme_Jellyfin_Dialog)
		val view = ComposeView(context).apply {
			setContent {
				PsyTrackList(title, output, choices) { id ->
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
		// The dialog theme caps the window width; the content decides it here (wide with the output column).
		val widthDp = if (output != null) 760 else 520
		dialog.window?.setLayout((widthDp * context.resources.displayMetrics.density).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
		return dialog
	}
}

@Composable
private fun PsyTrackList(title: String, output: PsyOutputPanel?, choices: List<PsyTrackChoice>, onPick: (Int) -> Unit) {
	val checkedIndex = choices.indexOfFirst { it.checked }.coerceAtLeast(0)
	val focus = remember { FocusRequester() }
	val listState = rememberLazyListState(initialFirstVisibleItemIndex = (checkedIndex - 3).coerceAtLeast(0))
	Column(modifier = Modifier.width(if (output != null) 760.dp else 520.dp).clip(RoundedCornerShape(7.dp)).background(PsyColors.mantle)) {
		Text(
			title,
			color = PsyColors.text,
			fontSize = 19.sp,
			fontFamily = PsyType.display,
			fontWeight = FontWeight.Medium,
			modifier = Modifier.fillMaxWidth().background(PsyColors.surface0).padding(horizontal = 20.dp, vertical = 12.dp),
		)
		// A lazy list cannot report an intrinsic height: with the output column the row gets a fixed one.
		Row(modifier = if (output != null) Modifier.height(330.dp) else Modifier) {
			LazyColumn(state = listState, modifier = Modifier.weight(1f).heightIn(max = 340.dp).padding(7.dp)) {
				itemsIndexed(choices) { index, choice ->
					PsyListRow(
						headline = (listOf(choice.line.title) + choice.line.tags).joinToString(" · "),
						supporting = choice.line.detail.takeIf { it.isNotBlank() },
						onClick = { onPick(choice.id) },
						modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).then(if (index == checkedIndex) Modifier.focusRequester(focus) else Modifier),
						leading = { focused ->
							Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
								if (choice.checked) {
									Image(imageVector = PsyIcons.check, contentDescription = null, colorFilter = ColorFilter.tint(if (focused) PsyColors.crust else PsyColors.mauve), modifier = Modifier.size(16.dp))
								}
							}
						},
					)
				}
			}
			if (output != null) {
				Column(
					modifier = Modifier
						.width(230.dp)
						.fillMaxHeight()
						.background(PsyColors.crust.copy(alpha = 0.35f))
						.padding(horizontal = 17.dp, vertical = 17.dp),
					verticalArrangement = Arrangement.spacedBy(6.dp),
				) {
					Text(tr("AUSGABE GERADE", "OUTPUT NOW"), color = PsyColors.mauve, fontSize = 10.sp, letterSpacing = 1.sp)
					Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
						Image(imageVector = outputIcon(output.device), contentDescription = null, colorFilter = ColorFilter.tint(PsyColors.mauve), modifier = Modifier.size(20.dp))
						Text(output.device, color = PsyColors.text, fontSize = 17.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium)
					}
					Text(output.state, color = PsyColors.subtext0, fontSize = 12.sp)
					Text(output.explanation, color = PsyColors.subtext0, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp))
					output.hint?.let {
						Text(tr("ÜBER HDMI / eARC", "OVER HDMI / eARC"), color = PsyColors.mauve, fontSize = 10.sp, letterSpacing = 1.sp, modifier = Modifier.padding(top = 10.dp))
						Text(it, color = PsyColors.subtext0, fontSize = 12.sp, lineHeight = 16.sp)
					}
				}
			}
		}
	}
	LaunchedEffect(Unit) {
		withFrameNanos { }
		runCatching { focus.requestFocus() }
	}
}

private fun outputIcon(device: String) = when (device) {
	PsyAudioDevice.BLUETOOTH.label -> PsyIcons.bluetooth
	PsyAudioDevice.SPEAKER.label -> PsyIcons.volume
	else -> PsyIcons.tv
}
