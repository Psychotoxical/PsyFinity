package org.jellyfin.androidtv.psy.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.login.PsyButton
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text

private const val MAX_POINTS = 6

/**
 * "PsyFinity 1.1.0 ist da": what is new, then one button for the next step:
 * allow installing apps (once) → update now → download with progress → the system installer.
 */
@Composable
fun PsyUpdateDialog(updater: PsyUpdater, state: PsyUpdateState, onDismiss: () -> Unit) {
	val release = when (state) {
		is PsyUpdateState.Available -> state.release
		is PsyUpdateState.Downloading -> state.release
		is PsyUpdateState.Installing -> state.release
		is PsyUpdateState.Failed -> state.release
		else -> null
	} ?: return
	val mainFocus = remember { FocusRequester() }
	// Coming back from the system page "Install unknown apps" re-reads the permission.
	var resumes by remember { mutableIntStateOf(0) }
	LifecycleResumeEffect(Unit) {
		resumes++
		onPauseOrDispose { }
	}
	val canInstall = remember(resumes) { updater.canInstall() }
	val canRestart = remember(resumes) { updater.canRestart() }

	Dialog(onDismissRequest = onDismiss) {
		Column(
			verticalArrangement = Arrangement.spacedBy(12.dp),
			modifier = Modifier
				.width(440.dp)
				.clip(RoundedCornerShape(8.dp))
				.background(PsyColors.mantle)
				.padding(horizontal = 24.dp, vertical = 20.dp),
		) {
			Text(tr("PsyFinity ${release.version} ist da", "PsyFinity ${release.version} is here"), color = PsyColors.text, fontSize = 20.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold)
			Text(tr("Installiert: ${updater.currentVersion}", "Installed: ${updater.currentVersion}"), color = PsyColors.subtext0, fontSize = 12.sp)
			val points = releaseSummary(release.notes).take(MAX_POINTS)
			if (points.isNotEmpty()) {
				Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
					points.forEach { point ->
						Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
							Text("•", color = PsyColors.mauve, fontSize = 13.sp)
							Text(point, color = PsyColors.text, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
						}
					}
				}
			}

			when (state) {
				is PsyUpdateState.Downloading -> {
					Text(tr("Lädt … ${(state.progress * 100).toInt()} %", "Downloading … ${(state.progress * 100).toInt()} %"), color = PsyColors.subtext0, fontSize = 13.sp)
					Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(PsyColors.surface1)) {
						Box(Modifier.fillMaxWidth(state.progress).fillMaxHeight().background(PsyColors.mauve))
					}
				}

				is PsyUpdateState.Installing -> Text(tr("Android installiert die neue Version. Bestätige dort mit OK.", "Android installs the new version. Confirm there with OK."), color = PsyColors.subtext0, fontSize = 13.sp)
				else -> {
					if (state is PsyUpdateState.Failed) Text(tr("Das hat nicht geklappt. Nochmal versuchen?", "That did not work. Try again?"), color = PsyColors.red, fontSize = 13.sp)
					// One step at a time: first installing, then opening again after the update.
					when {
						!canInstall -> Text(tr("Einmalig: Erlaube PsyFinity, Apps zu installieren. In der Liste PsyFinity einschalten, dann mit Zurück hierher.", "Once: allow PsyFinity to install apps. Switch PsyFinity on in the list, then press Back."), color = PsyColors.subtext0, fontSize = 13.sp, lineHeight = 18.sp)
						!canRestart -> Text(tr("Einmalig: Damit PsyFinity nach dem Update von selbst wieder aufgeht, „Über anderen Apps einblenden“ für PsyFinity einschalten, dann mit Zurück hierher.", "Once: so PsyFinity opens again on its own after the update, switch on \"Display over other apps\" for PsyFinity, then press Back."), color = PsyColors.subtext0, fontSize = 13.sp, lineHeight = 18.sp)
					}
					Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
						when {
							!canInstall -> PsyButton(tr("Erlauben", "Allow"), onClick = { updater.openInstallPermission() }, primary = true, modifier = Modifier.focusRequester(mainFocus))
							!canRestart -> {
								PsyButton(tr("Erlauben", "Allow"), onClick = { updater.openRestartPermission() }, primary = true, modifier = Modifier.focusRequester(mainFocus))
								PsyButton(tr("Nur aktualisieren", "Just update"), onClick = { updater.update(release) })
							}
							else -> PsyButton(tr("Jetzt aktualisieren", "Update now"), onClick = { updater.update(release) }, primary = true, modifier = Modifier.focusRequester(mainFocus))
						}
						PsyButton(tr("Später", "Later"), onClick = onDismiss)
					}
				}
			}
		}
	}

	LaunchedEffect(state is PsyUpdateState.Available || state is PsyUpdateState.Failed, canInstall, canRestart) { runCatching { mainFocus.requestFocus() } }
}
