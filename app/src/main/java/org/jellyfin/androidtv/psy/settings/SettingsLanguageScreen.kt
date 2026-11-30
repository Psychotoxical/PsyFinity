package org.jellyfin.androidtv.psy.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import org.jellyfin.androidtv.psy.components.PsyLanguage
import org.jellyfin.androidtv.psy.components.languageName
import org.jellyfin.androidtv.psy.components.resolveLanguage
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.form.RadioButton
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.jellyfin.androidtv.ui.startup.StartupActivity

/** Settings → Sprache: like the device, or one of the languages PsyFinity has texts for. A change restarts the app. */
@Composable
fun SettingsLanguageScreen() {
	val context = LocalContext.current
	val choice = remember { PsyLanguage.choice(context) }
	val available = remember { PsyLanguage.available(context) }
	val system = remember {
		val device = android.content.res.Resources.getSystem().configuration.locales[0]?.language
		resolveLanguage(choice = null, system = device, available = available)
	}

	fun pick(value: String) {
		if (value == choice) return
		PsyLanguage.setChoice(context, value)
		restartApp(context)
	}

	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(tr("EINSTELLUNGEN", "SETTINGS")) },
				headingContent = { Text(tr("Sprache", "Language")) },
				captionContent = { Text(tr("PsyFinity startet danach neu.", "PsyFinity restarts after a change.")) },
			)
		}

		item {
			ListButton(
				headingContent = { Text(tr("Wie das Gerät", "Like the device")) },
				captionContent = { Text(languageName(system)) },
				trailingContent = { RadioButton(checked = choice.isEmpty()) },
				onClick = { pick("") },
				modifier = Modifier.focusKey("language_system", initialFocus = choice.isEmpty()),
			)
		}

		items(available) { code ->
			ListButton(
				headingContent = { Text(languageName(code)) },
				trailingContent = { RadioButton(checked = choice == code) },
				onClick = { pick(code) },
				modifier = Modifier.focusKey("language_$code", initialFocus = choice == code),
			)
		}
	}
}

/** Starts PsyFinity fresh, so every screen and every text from Android resources comes in the new language. */
fun restartApp(context: Context) {
	val intent = Intent(context, StartupActivity::class.java)
		.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
	context.startActivity(intent)
	Runtime.getRuntime().exit(0)
}
