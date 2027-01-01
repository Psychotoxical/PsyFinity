package org.jellyfin.androidtv.ui.settings.screen.authentication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.CredentialPromptRepository
import org.jellyfin.androidtv.auth.repository.PasswordCheck
import org.jellyfin.androidtv.auth.store.AuthenticationPreferences
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.login.PsyButton
import org.jellyfin.androidtv.psy.login.PsyField
import org.jellyfin.androidtv.psy.login.PsyStatus
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.form.Checkbox
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.compat.rememberPreference
import org.koin.compose.koinInject

/** Switches on right away; switching off takes an administrator, whose password is asked for below the entry. */
@Composable
fun AlwaysAuthenticateSetting(authenticationPreferences: AuthenticationPreferences) {
	var enabled by rememberPreference(authenticationPreferences, AuthenticationPreferences.alwaysAuthenticate)
	var asking by remember { mutableStateOf(false) }
	val switchFocus = remember { FocusRequester() }
	val credentialPrompt = koinInject<CredentialPromptRepository>()
	val scope = rememberCoroutineScope()
	var refusal by remember { mutableStateOf<String?>(null) }
	var rightsCheck by remember { mutableStateOf<Job?>(null) }

	// Without the rights nobody has to type a password first
	fun askForPassword() {
		if (rightsCheck?.isActive == true) return
		refusal = null
		rightsCheck = scope.launch {
			when (credentialPrompt.isAdministrator()) {
				true -> asking = true
				false -> refusal = notAdministrator()
				null -> refusal = tr("Nicht abgeschaltet, der Server antwortet nicht.", "Not turned off, the server does not answer.")
			}
		}
	}

	// The form takes the focus with it when it goes
	fun closeForm() {
		runCatching { switchFocus.requestFocus() }
		asking = false
	}

	Column {
		ListButton(
			headingContent = { Text(stringResource(R.string.always_authenticate)) },
			trailingContent = { Checkbox(checked = enabled) },
			captionContent = { Text(refusal ?: stringResource(R.string.always_authenticate_description)) },
			onClick = {
				when {
					!enabled -> enabled = true
					asking -> asking = false
					else -> askForPassword()
				}
			},
			modifier = Modifier
				.focusRequester(switchFocus)
				.focusKey("always_authenticate")
		)

		if (asking) TurnOffForm(
			credentialPrompt = credentialPrompt,
			onTurnedOff = {
				enabled = false
				closeForm()
			},
			onCancel = ::closeForm,
		)
	}
}

private fun notAdministrator() = tr("Abschalten kann das nur ein Administrator-Konto.", "Only an administrator account can turn this off.")

@Composable
private fun TurnOffForm(credentialPrompt: CredentialPromptRepository, onTurnedOff: () -> Unit, onCancel: () -> Unit) {
	val scope = rememberCoroutineScope()
	val submitFocus = remember { FocusRequester() }
	var password by remember { mutableStateOf("") }
	var status by remember { mutableStateOf<String?>(null) }
	var failed by remember { mutableStateOf(false) }
	// Belongs to the form: closing it or leaving the page ends the check and the setting stays on
	var job by remember { mutableStateOf<Job?>(null) }

	fun submit() {
		if (job?.isActive == true) return
		failed = false
		status = tr("Passwort wird geprüft …", "Checking the password …")
		job = scope.launch {
			val result = credentialPrompt.turnOff(password)
			if (result == PasswordCheck.CONFIRMED) return@launch onTurnedOff()
			failed = true
			status = when (result) {
				PasswordCheck.REJECTED -> tr("Falsches Passwort", "Wrong password")
				PasswordCheck.NOT_ADMINISTRATOR -> notAdministrator()
				else -> tr("Nicht abgeschaltet, das Passwort ließ sich nicht prüfen.", "Not turned off, the password could not be checked.")
			}
		}
	}

	Column(
		verticalArrangement = Arrangement.spacedBy(10.dp),
		modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
	) {
		PsyField(
			label = credentialPrompt.username?.let { tr("Passwort von $it", "Password of $it") } ?: tr("Passwort", "Password"),
			value = password,
			onValueChange = { password = it },
			password = true,
			onImeAction = ::submit,
			editTrigger = 1,
			downTarget = submitFocus,
		)
		PsyStatus(status, failed)
		Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			PsyButton(tr("Abschalten", "Turn off"), onClick = ::submit, primary = true, modifier = Modifier.focusRequester(submitFocus))
			PsyButton(tr("Abbrechen", "Cancel"), onClick = onCancel)
		}
	}
}
