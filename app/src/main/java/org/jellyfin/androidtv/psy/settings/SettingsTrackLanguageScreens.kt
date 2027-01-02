package org.jellyfin.androidtv.psy.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.psy.components.PsyLanguage
import org.jellyfin.androidtv.psy.components.noAnswer
import org.jellyfin.androidtv.psy.components.showNote
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.form.RadioButton
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.Routes
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.jellyfin.androidtv.util.runCatchingRequest
import org.jellyfin.sdk.model.api.CultureDto
import org.jellyfin.sdk.model.api.UserConfiguration
import org.koin.compose.koinInject
import timber.log.Timber

private class Loaded(val configuration: UserConfiguration, val cultures: List<CultureDto>)

/** Null while the server has not answered yet. */
@Composable
private fun rememberProfile(repository: PsyTrackLanguageRepository): Result<Loaded>? {
	val profile by produceState<Result<Loaded>?>(null) {
		value = runCatchingRequest { Loaded(repository.load(), repository.cultures()) }
			.onFailure { Timber.w(it, "Loading the track languages failed") }
	}
	return profile
}

private fun title() = tr("Ton- und Untertitelsprache", "Audio and subtitle language")

/** Settings → Playback → languages: what is set in the profile, each entry opens its choices. */
@Composable
fun SettingsTrackLanguagesScreen() {
	val router = LocalRouter.current
	val profile = rememberProfile(koinInject())

	fun value(text: (Loaded) -> String): String = profile?.fold(onSuccess = text, onFailure = { noAnswer() }) ?: "…"
	fun language(loaded: Loaded, code: String?) = trackLanguageName(code, trackLanguages(loaded.cultures, code, PsyLanguage.locale))

	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(tr("WIEDERGABE", "PLAYBACK")) },
				headingContent = { Text(title()) },
				captionContent = { Text(tr("Gilt für dein Jellyfin-Konto auf allen Geräten.", "Applies to your Jellyfin account on every device.")) },
			)
		}

		item {
			ListButton(
				headingContent = { Text(tr("Tonsprache", "Audio language")) },
				captionContent = { Text(value { language(it, it.configuration.audioLanguagePreference) ?: tr("Standard des Films", "Film default") }) },
				onClick = { router.push(Routes.PLAYBACK_AUDIO_LANGUAGE) },
				modifier = Modifier.focusKey(Routes.PLAYBACK_AUDIO_LANGUAGE, initialFocus = true),
			)
		}

		item {
			ListButton(
				headingContent = { Text(tr("Untertitelsprache", "Subtitle language")) },
				captionContent = { Text(value { language(it, it.configuration.subtitleLanguagePreference) ?: tr("Jede Sprache", "Any language") }) },
				onClick = { router.push(Routes.PLAYBACK_SUBTITLE_LANGUAGE) },
				modifier = Modifier.focusKey(Routes.PLAYBACK_SUBTITLE_LANGUAGE),
			)
		}

		item {
			ListButton(
				headingContent = { Text(tr("Untertitel zeigen", "Show subtitles")) },
				captionContent = { Text(value { subtitleModeName(it.configuration.subtitleMode) }) },
				onClick = { router.push(Routes.PLAYBACK_SUBTITLE_MODE) },
				modifier = Modifier.focusKey(Routes.PLAYBACK_SUBTITLE_MODE),
			)
		}
	}
}

/** One page of choices. A pick is stored on the server before the page closes; if that fails it stays open. */
@Composable
private fun ChoiceScreen(heading: String, content: LazyListScope.(loaded: Loaded, pick: ((UserConfiguration) -> UserConfiguration) -> Unit) -> Unit) {
	val context = LocalContext.current
	val router = LocalRouter.current
	val repository = koinInject<PsyTrackLanguageRepository>()
	val scope = rememberCoroutineScope()
	val profile = rememberProfile(repository)
	var saving by remember { mutableStateOf(false) }

	fun pick(change: (UserConfiguration) -> UserConfiguration) {
		if (saving) return
		saving = true
		scope.launch {
			runCatchingRequest { repository.change(change) }
				.onSuccess { router.back() }
				.onFailure {
					Timber.w(it, "Saving the track languages failed")
					showNote(context, tr("Die Änderung ließ sich nicht speichern", "Could not save the change"))
				}
			saving = false
		}
	}

	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(title().uppercase()) },
				headingContent = { Text(heading) },
				captionContent = when {
					profile == null -> ({ Text("…") })
					profile.isFailure -> ({ Text(noAnswer()) })
					else -> null
				},
			)
		}
		profile?.getOrNull()?.let { content(it, ::pick) }
	}
}

private fun LazyListScope.languageChoices(
	loaded: Loaded,
	chosen: String?,
	noneLabel: String,
	onPick: (String?) -> Unit,
) {
	val languages = trackLanguages(loaded.cultures, chosen, PsyLanguage.locale)
	item {
		ListButton(
			headingContent = { Text(noneLabel) },
			trailingContent = { RadioButton(checked = chosen.isNullOrBlank()) },
			onClick = { onPick(null) },
			modifier = Modifier.focusKey("track_language_none", initialFocus = languages.none { it.matches(chosen) }),
		)
	}
	items(languages) { language ->
		ListButton(
			headingContent = { Text(language.name) },
			trailingContent = { RadioButton(checked = language.matches(chosen)) },
			onClick = { onPick(language.code) },
			modifier = Modifier.focusKey("track_language_${language.code}", initialFocus = language.matches(chosen)),
		)
	}
}

@Composable
fun SettingsAudioLanguageScreen() = ChoiceScreen(tr("Tonsprache", "Audio language")) { loaded, pick ->
	languageChoices(loaded, loaded.configuration.audioLanguagePreference, tr("Standard des Films", "Film default")) { code ->
		pick { it.withAudioLanguage(code) }
	}
}

@Composable
fun SettingsSubtitleLanguageScreen() = ChoiceScreen(tr("Untertitelsprache", "Subtitle language")) { loaded, pick ->
	languageChoices(loaded, loaded.configuration.subtitleLanguagePreference, tr("Jede Sprache", "Any language")) { code ->
		pick { it.withSubtitleLanguage(code) }
	}
}

@Composable
fun SettingsSubtitleModeScreen() = ChoiceScreen(tr("Untertitel zeigen", "Show subtitles")) { loaded, pick ->
	items(subtitleModes) { mode ->
		val chosen = loaded.configuration.subtitleMode == mode
		ListButton(
			headingContent = { Text(subtitleModeName(mode)) },
			captionContent = subtitleModeNote(mode)?.let { note -> { Text(note) } },
			trailingContent = { RadioButton(checked = chosen) },
			onClick = { pick { it.copy(subtitleMode = mode) } },
			modifier = Modifier.focusKey("subtitle_mode_${mode.name}", initialFocus = chosen),
		)
	}
}
