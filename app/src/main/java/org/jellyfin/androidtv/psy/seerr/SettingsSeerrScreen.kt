package org.jellyfin.androidtv.psy.seerr

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.login.PsyField
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.form.Checkbox
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.compat.rememberPreference
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.koin.compose.koinInject
import timber.log.Timber

/** Settings → Wünsche (Seerr): switch, address, sign-in over Quick Connect, approving for managers. Everything starts off. */
@Composable
fun SettingsSeerrScreen() {
	val userPreferences = koinInject<UserPreferences>()
	val client = koinInject<PsySeerrClient>()
	val scope = rememberCoroutineScope()

	var enabled by rememberPreference(userPreferences, UserPreferences.seerrEnabled)
	var url by rememberPreference(userPreferences, UserPreferences.seerrUrl)
	var approve by rememberPreference(userPreferences, UserPreferences.seerrApprove)
	var status by remember { mutableStateOf<String?>(null) }
	var busy by remember { mutableStateOf(false) }
	// Bumped after sign-in and sign-out so the user line and the approve switch read the stored session again.
	var sessionTick by remember { mutableIntStateOf(0) }

	fun connect() {
		if (busy) return
		busy = true
		status = tr("Verbinde …", "Connecting …")
		scope.launch {
			status = try {
				client.signOut()
				if (!client.reachable()) tr("Seerr antwortet nicht unter dieser Adresse.", "Seerr does not answer at this address.")
				else client.signIn().name.let { tr("Verbunden als $it", "Connected as $it") }
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Seerr sign-in failed")
				tr("Anmeldung fehlgeschlagen. Ist Quick Connect in Jellyfin an?", "Sign-in failed. Is Quick Connect on in Jellyfin?")
			}
			busy = false
			sessionTick++
		}
	}

	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(tr("EINSTELLUNGEN", "SETTINGS")) },
				headingContent = { Text(tr("Wünsche (Seerr)", "Wishes (Seerr)")) },
				captionContent = {
					Text(tr(
						"Filme und Serien bei Seerr (früher Jellyseerr) wünschen, die noch nicht auf dem Server sind.",
						"Wish for movies and series that are not on the server yet, through Seerr (formerly Jellyseerr).",
					))
				},
			)
		}

		item {
			ListButton(
				headingContent = { Text(tr("Wünsche einschalten", "Turn on wishes")) },
				trailingContent = { Checkbox(checked = enabled) },
				captionContent = { Text(tr("Zeigt „Wünsche“ im Menü der Startseite.", "Shows \"Wishes\" in the menu of the home screen.")) },
				onClick = { enabled = !enabled },
				modifier = Modifier.focusKey("psy_seerr_enabled"),
			)
		}

		if (enabled) {
			item {
				PsyField(
					label = tr("Seerr-Adresse, z. B. 192.168.1.5:5055", "Seerr address, e.g. 192.168.1.5:5055"),
					value = url,
					onValueChange = { url = it },
					keyboardType = KeyboardType.Uri,
					imeAction = ImeAction.Done,
					modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
				)
			}

			item {
				val signedIn = remember(sessionTick, url) { client.signedIn }
				ListButton(
					headingContent = { Text(if (signedIn) tr("Neu verbinden", "Connect again") else tr("Verbinden", "Connect")) },
					captionContent = {
						Text(
							status ?: client.userName?.let { tr("Verbunden als $it", "Connected as $it") }
								?: tr("Meldet sich mit deinem Jellyfin-Konto an (Quick Connect, ohne Passwort).", "Signs in with your Jellyfin account (Quick Connect, no password)."),
						)
					},
					// Not disabled while busy: a disabled button drops the focus to the top of the page.
					enabled = seerrBaseUrl(url) != null,
					onClick = ::connect,
					modifier = Modifier.focusKey("psy_seerr_connect"),
				)
			}

			item {
				val manager = remember(sessionTick, url) { canManageRequests(client.permissions) }
				if (manager) {
					ListButton(
						headingContent = { Text(tr("Wünsche anderer genehmigen", "Approve other people's wishes")) },
						trailingContent = { Checkbox(checked = approve) },
						captionContent = { Text(tr("Zeigt offene Wünsche aller Nutzer mit Genehmigen und Ablehnen.", "Shows everybody's open wishes with approve and decline.")) },
						onClick = { approve = !approve },
						modifier = Modifier.focusKey("psy_seerr_approve"),
					)
				}
			}

			item {
				val signedIn = remember(sessionTick, url) { client.signedIn }
				if (signedIn) {
					ListButton(
						headingContent = { Text(tr("Trennen", "Disconnect")) },
						onClick = {
							client.disconnect()
							enabled = false
							status = null
							sessionTick++
						},
						modifier = Modifier.focusKey("psy_seerr_disconnect"),
					)
				}
			}
		}
	}
}
