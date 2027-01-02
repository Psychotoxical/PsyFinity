package org.jellyfin.androidtv.psy.settings

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.CultureDto
import org.jellyfin.sdk.model.api.SubtitlePlaybackMode
import org.jellyfin.sdk.model.api.UserConfiguration
import java.util.Locale

private fun culture(short: String, name: String, vararg codes: String) = CultureDto(
	name = name,
	displayName = name,
	twoLetterIsoLanguageName = short,
	threeLetterIsoLanguageName = codes.firstOrNull(),
	threeLetterIsoLanguageNames = codes.toList(),
)

private val cultures = listOf(
	culture("sv", "Swedish", "swe"),
	culture("en", "English", "eng"),
	culture("fr", "French", "fre", "fra"),
	culture("de", "German", "ger", "deu"),
	culture("cs", "Czech", "cze", "ces"),
	culture("pt-br", "Portuguese (Brazil)", "pob"),
	culture("", "Ancient Greek", "grc"),
)

private fun configuration() = UserConfiguration(
	playDefaultAudioTrack = true,
	displayMissingEpisodes = true,
	groupedFolders = emptyList(),
	subtitleMode = SubtitlePlaybackMode.SMART,
	displayCollectionsView = false,
	enableLocalPassword = false,
	orderedViews = emptyList(),
	latestItemsExcludes = emptyList(),
	myMediaExcludes = emptyList(),
	hidePlayedInLatest = true,
	rememberAudioSelections = true,
	rememberSubtitleSelections = true,
	enableNextEpisodeAutoPlay = true,
)

class PsyTrackLanguagesTests : FunSpec({
	test("An audio language wins over the track a film marks as default") {
		val changed = configuration().withAudioLanguage("ger")
		changed shouldBe configuration().copy(audioLanguagePreference = "ger", playDefaultAudioTrack = false)
	}

	test("Without an audio language the track a film marks as default plays again") {
		configuration().withAudioLanguage("ger").withAudioLanguage(null) shouldBe configuration()
	}

	test("The subtitle language leaves everything else in the profile alone") {
		configuration().withSubtitleLanguage("ger") shouldBe configuration().copy(subtitleLanguagePreference = "ger")
	}

	test("The chosen language, the one of the app and English come before the others") {
		trackLanguages(cultures, "fra", Locale.GERMAN).map { it.name } shouldContainExactly
			listOf("Französisch", "Deutsch", "Englisch", "Schwedisch", "Tschechisch")
		trackLanguages(cultures, null, Locale.ENGLISH).map { it.name } shouldContainExactly
			listOf("English", "Czech", "French", "German", "Swedish")
	}

	test("A stored language is found under every spelling") {
		val languages = trackLanguages(cultures, null, Locale.GERMAN)
		listOf("ger", "deu", "de", "DEU").forEach { trackLanguageName(it, languages) shouldBe "Deutsch" }
		trackLanguageName(null, languages) shouldBe null
		trackLanguageName("", languages) shouldBe null
		trackLanguageName("xyz", languages) shouldBe "xyz"
	}
})
