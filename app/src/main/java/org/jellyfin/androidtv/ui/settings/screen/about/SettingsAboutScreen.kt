package org.jellyfin.androidtv.ui.settings.screen.about

import android.content.ClipData
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import org.jellyfin.androidtv.BuildConfig
import org.jellyfin.androidtv.R
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.psy.components.PSYFINITY_MOTTO
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.update.PsyUpdateDialog
import org.jellyfin.androidtv.psy.update.PsyUpdateState
import org.jellyfin.androidtv.psy.update.PsyUpdater
import org.koin.compose.koinInject
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.jellyfin.androidtv.ui.base.Icon
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.Routes
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.jellyfin.androidtv.ui.settings.util.copyAction

@Composable
fun SettingsAboutScreen(launchedFromLogin: Boolean = false) {
	val router = LocalRouter.current

	SettingsColumn {
		if (launchedFromLogin) item {
			ListSection(
				overlineContent = { Text(stringResource(R.string.pref_login).uppercase()) },
				headingContent = { Text(stringResource(R.string.pref_about_title)) },
			)
		} else item {
			ListSection(
				overlineContent = { Text(stringResource(R.string.settings).uppercase()) },
				headingContent = { Text(stringResource(R.string.pref_about_title)) },
			)
		}

		// Motto: small and muted, under the heading and above the version.
		item {
			Text(
				text = PSYFINITY_MOTTO,
				color = PsyColors.subtext0,
				fontSize = 13.sp,
				modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
			)
		}

		item {
			val heading = stringResource(R.string.pref_about_version)
			val caption = "PsyFinity ${BuildConfig.VERSION_NAME} ${BuildConfig.BUILD_TYPE}"
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_psyfinity), contentDescription = null) },
				headingContent = { Text(heading) },
				captionContent = { Text(caption) },
				onClick = copyAction(ClipData.newPlainText(heading, caption)),
				modifier = Modifier.focusKey("version")
			)
		}

		// PsyFinity: look for a newer release on GitHub and install it from here.
		item {
			val updater = koinInject<PsyUpdater>()
			val state by updater.state.collectAsState()
			var dialogOpen by remember { mutableStateOf(false) }
			val caption = when {
				!updater.enabled -> tr("In der Testversion aus", "Off in the test build")
				state is PsyUpdateState.Checking -> tr("Sucht …", "Checking …")
				state is PsyUpdateState.UpToDate -> tr("Das ist die neueste Version", "This is the newest version")
				state is PsyUpdateState.Available -> tr("${(state as PsyUpdateState.Available).release.version} ist da: OK zum Installieren", "${(state as PsyUpdateState.Available).release.version} is here: OK to install")
				state is PsyUpdateState.Downloading || state is PsyUpdateState.Installing -> tr("Aktualisiert …", "Updating …")
				state == PsyUpdateState.Failed(null) -> tr("Suche fehlgeschlagen: OK für neuen Versuch", "Check failed: OK to try again")
				else -> tr("Bei GitHub nachsehen", "Look on GitHub")
			}
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_loop), contentDescription = null) },
				headingContent = { Text(tr("Nach Updates suchen", "Check for updates")) },
				captionContent = { Text(caption) },
				onClick = {
					if (state is PsyUpdateState.Available || (state as? PsyUpdateState.Failed)?.release != null) dialogOpen = true else updater.check()
				},
				modifier = Modifier.focusKey("psy_update")
			)
			if (dialogOpen) PsyUpdateDialog(updater, state, onDismiss = { dialogOpen = false })
		}

		item {
			val heading = stringResource(R.string.pref_device_model)
			val caption = "${Build.MANUFACTURER} ${Build.MODEL}"
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_tv), contentDescription = null) },
				headingContent = { Text(heading) },
				captionContent = { Text(caption) },
				onClick = copyAction(ClipData.newPlainText(heading, caption)),
				modifier = Modifier.focusKey("device_model")
			)
		}

		// PsyFinity: the studio logos come from Kodi and need their credit (CC BY-SA 3.0).
		item {
			val heading = tr("Studio-Logos", "Studio logos")
			val caption = tr("„Studio Icons - White“ von Team Kodi, CC BY-SA 3.0", "\"Studio Icons - White\" by Team Kodi, CC BY-SA 3.0")
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_movie), contentDescription = null) },
				headingContent = { Text(heading) },
				captionContent = { Text(caption) },
				onClick = copyAction(ClipData.newPlainText(heading, "https://github.com/XBMC-Addons/resource.images.studios.white")),
				modifier = Modifier.focusKey("psy_studio_logos")
			)
		}

		// PsyFinity is a fork: the original app and its license are named here.
		item {
			val heading = stringResource(R.string.pref_about_based_on)
			val caption = stringResource(R.string.pref_about_based_on_caption)
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_jellyfin), contentDescription = null) },
				headingContent = { Text(heading) },
				captionContent = { Text(caption) },
				onClick = copyAction(ClipData.newPlainText(heading, "https://github.com/jellyfin/jellyfin-androidtv")),
				modifier = Modifier.focusKey("based_on")
			)
		}

		item {
			val heading = stringResource(R.string.pref_about_source)
			val caption = "github.com/Psychotoxical/PsyFinity"
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_psyfinity), contentDescription = null) },
				headingContent = { Text(heading) },
				captionContent = { Text(caption) },
				onClick = copyAction(ClipData.newPlainText(heading, "https://$caption")),
				modifier = Modifier.focusKey("source")
			)
		}

		item {
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_guide), contentDescription = null) },
				headingContent = { Text(stringResource(R.string.licenses_link)) },
				onClick = { router.push(Routes.LICENSES) },
				modifier = Modifier.focusKey(Routes.LICENSES)
			)
		}

		if (!launchedFromLogin) item {
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_flask), contentDescription = null) },
				headingContent = { Text(stringResource(R.string.pref_developer_link)) },
				onClick = { router.push(Routes.DEVELOPER) },
				modifier = Modifier.focusKey(Routes.DEVELOPER)
			)
		}
	}
}
