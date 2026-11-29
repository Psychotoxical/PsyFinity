package org.jellyfin.androidtv.psy.home

import org.jellyfin.androidtv.psy.components.tr
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.psy.components.PsyListRow
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.navigation.ActivityDestinations
import org.jellyfin.androidtv.ui.playback.MediaManager
import org.koin.compose.koinInject

/** Asked when Back is pressed in the home menu. tr("Nein", "No") has the focus so a double press does not close the app. */
@Composable
fun PsyExitConfirm(onDismiss: () -> Unit) {
	val activity = LocalActivity.current
	val noFocus = remember { FocusRequester() }

	Dialog(onDismissRequest = onDismiss) {
		Column(
			modifier = Modifier
				.width(225.dp)
				.clip(RoundedCornerShape(6.dp))
				.background(PsyColors.mantle)
				.padding(bottom = 5.dp),
		) {
			Text(
				text = tr("PsyFinity beenden?", "Quit PsyFinity?"),
				color = PsyColors.text,
				fontSize = 14.sp,
				fontFamily = PsyType.display,
				fontWeight = FontWeight.Medium,
				modifier = Modifier
					.fillMaxWidth()
					.background(PsyColors.surface0)
					.padding(horizontal = 14.dp, vertical = 11.dp),
			)
			PsyListRow(
				headline = tr("Nein", "No"),
				onClick = onDismiss,
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = 5.dp, vertical = 2.dp)
					.focusRequester(noFocus),
			)
			PsyListRow(
				headline = tr("Ja", "Yes"),
				onClick = {
					onDismiss()
					activity?.finishAffinity()
				},
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = 5.dp, vertical = 2.dp),
			)
		}
	}

	LaunchedEffect(Unit) { runCatching { noFocus.requestFocus() } }
}

/** "Aus" menu: switch user (same flow as the upstream toolbar) or close the app. */
@Composable
fun PsyPowerMenu(onDismiss: () -> Unit) {
	val activity = LocalActivity.current
	val mediaManager = koinInject<MediaManager>()
	val sessionRepository = koinInject<SessionRepository>()
	val firstFocus = remember { FocusRequester() }

	Dialog(onDismissRequest = onDismiss) {
		Column(
			modifier = Modifier
				.width(225.dp)
				.clip(RoundedCornerShape(6.dp))
				.background(PsyColors.mantle)
				.padding(bottom = 5.dp),
		) {
			Text(
				text = "PsyFinity",
				color = PsyColors.text,
				fontSize = 14.sp,
				fontFamily = PsyType.display,
				fontWeight = FontWeight.Medium,
				modifier = Modifier
					.fillMaxWidth()
					.background(PsyColors.surface0)
					.padding(horizontal = 14.dp, vertical = 11.dp),
			)
			PsyListRow(
				headline = tr("Nutzer wechseln", "Switch user"),
				onClick = {
					onDismiss()
					mediaManager.clearAudioQueue()
					sessionRepository.destroyCurrentSession()
					activity?.startActivity(ActivityDestinations.startup(activity))
					activity?.finishAfterTransition()
				},
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = 5.dp, vertical = 2.dp)
					.focusRequester(firstFocus),
			)
			PsyListRow(
				headline = tr("App beenden", "Quit app"),
				onClick = {
					onDismiss()
					activity?.finishAffinity()
				},
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = 5.dp, vertical = 2.dp),
			)
		}
	}

	LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }
}
