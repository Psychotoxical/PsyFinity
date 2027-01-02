package org.jellyfin.androidtv.psy.settings

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.localizationApi
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.model.api.CultureDto
import org.jellyfin.sdk.model.api.SubtitlePlaybackMode
import org.jellyfin.sdk.model.api.UserConfiguration
import java.text.Collator
import java.util.Locale

/** A language to choose from. [codes] are all spellings files and the server use for it ("ger", "deu", "de"). */
data class PsyTrackLanguage(val code: String, val name: String, val codes: Set<String>) {
	fun matches(other: String?): Boolean = other != null && other.lowercase() in codes
}

/** Without a language the track the file marks as default plays. With one, that mark must not win over the language. */
fun UserConfiguration.withAudioLanguage(code: String?): UserConfiguration =
	copy(audioLanguagePreference = code, playDefaultAudioTrack = code == null)

fun UserConfiguration.withSubtitleLanguage(code: String?): UserConfiguration = copy(subtitleLanguagePreference = code)

/**
 * The languages the server knows, named in [locale]. The [chosen] one, the one of the app and English come first,
 * so that they are on the screen right away; the others follow by name.
 */
fun trackLanguages(cultures: List<CultureDto>, chosen: String?, locale: Locale): List<PsyTrackLanguage> {
	val languages = cultures
		.mapNotNull { culture -> trackLanguage(culture, locale) }
		.distinctBy { it.code }
		.sortedWith(compareBy(Collator.getInstance(locale)) { it.name })
	val first = listOf(chosen, locale.language, "en").mapNotNull { code -> languages.firstOrNull { it.matches(code) } }
	return (first + languages).distinctBy { it.code }
}

private fun trackLanguage(culture: CultureDto, locale: Locale): PsyTrackLanguage? {
	val short = culture.twoLetterIsoLanguageName.lowercase()
	val code = culture.threeLetterIsoLanguageName?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
	// Variants such as "pt-BR" and languages without a short code would fill the list with hundreds of entries
	if (short.length != 2) return null
	val name = Locale.forLanguageTag(short).getDisplayLanguage(locale)
		.takeIf { it.isNotBlank() && !it.equals(short, ignoreCase = true) }
		?: culture.displayName
	return PsyTrackLanguage(code, name.replaceFirstChar { it.titlecase(locale) }, culture.threeLetterIsoLanguageNames.map { it.lowercase() }.toSet() + code + short)
}

/** Name of a stored language, or the stored value itself when the server does not list it. */
fun trackLanguageName(code: String?, languages: List<PsyTrackLanguage>): String? = when {
	code.isNullOrBlank() -> null
	code.equals("OriginalLanguage", ignoreCase = true) -> tr("Originalsprache", "Original language")
	else -> languages.firstOrNull { it.matches(code) }?.name ?: code
}

fun subtitleModeName(mode: SubtitlePlaybackMode): String = when (mode) {
	SubtitlePlaybackMode.DEFAULT -> tr("Standard des Films", "Film default")
	SubtitlePlaybackMode.NONE -> tr("Aus", "Off")
	SubtitlePlaybackMode.ONLY_FORCED -> tr("Nur erzwungene", "Only forced")
	SubtitlePlaybackMode.SMART -> tr("Bei fremdem Ton", "With foreign audio")
	SubtitlePlaybackMode.ALWAYS -> tr("Immer", "Always")
}

fun subtitleModeNote(mode: SubtitlePlaybackMode): String? = when (mode) {
	SubtitlePlaybackMode.ONLY_FORCED -> tr("Für fremdsprachige Stellen im Film", "For foreign parts of a film")
	SubtitlePlaybackMode.SMART -> tr("Wenn der Ton nicht in der Untertitelsprache läuft", "When the audio is not in the subtitle language")
	else -> null
}

/** Order in the settings. */
val subtitleModes = listOf(
	SubtitlePlaybackMode.DEFAULT,
	SubtitlePlaybackMode.NONE,
	SubtitlePlaybackMode.ONLY_FORCED,
	SubtitlePlaybackMode.SMART,
	SubtitlePlaybackMode.ALWAYS,
)

/**
 * Reads and writes the language choices in the profile of the signed-in user on the server, which picks the tracks.
 * The requests move to an IO thread themselves, because the client reads the answers on the thread it is called from.
 */
class PsyTrackLanguageRepository(private val api: ApiClient) {
	suspend fun load(): UserConfiguration = withContext(Dispatchers.IO) {
		requireNotNull(api.userApi.getCurrentUser().content.configuration) { "The server sent no user configuration" }
	}

	suspend fun cultures(): List<CultureDto> = withContext(Dispatchers.IO) { api.localizationApi.getCultures().content }

	/** The profile is written as a whole, so [change] goes on top of what is stored now and not of what was shown. */
	suspend fun change(change: (UserConfiguration) -> UserConfiguration) {
		withContext(Dispatchers.IO) { api.userApi.updateUserConfiguration(data = change(load())) }
	}
}
