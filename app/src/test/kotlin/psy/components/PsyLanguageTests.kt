package org.jellyfin.androidtv.psy.components

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private val french = PsyCatalog.parse(
	listOf(
		"# comment lines and empty lines are skipped",
		"",
		"Play	Lire",
		"movie	film",
		"movies	films",
		"{} min left	encore {} min",
		"{} of {}	{2} sur {1}",
		"Untranslated	",
	).joinToString("\n"),
)

class PsyLanguageTests : FunSpec({
	afterTest { PsyLanguage.set("de") }

	test("German devices get the German text, every other language the English one") {
		PsyLanguage.set("de")
		tr("Abspielen", "Play") shouldBe "Abspielen"
		PsyLanguage.set("en")
		tr("Abspielen", "Play") shouldBe "Play"
	}

	test("labels and captions switch with the language") {
		PsyLanguage.set("en")
		org.jellyfin.androidtv.psy.library.PsyLibrarySort.TITLE.label shouldBe "Title"
		org.jellyfin.androidtv.psy.library.PsyLibraryView.LIST.label shouldBe "List"
		org.jellyfin.androidtv.psy.library.playedFilterLabel(false) shouldBe "Unwatched"
		org.jellyfin.androidtv.psy.player.outputPanel(org.jellyfin.androidtv.psy.player.PsyAudioDevice.SPEAKER, passthrough = false).device shouldBe "Speaker"
		PsyLanguage.set("de")
		org.jellyfin.androidtv.psy.library.PsyLibrarySort.TITLE.label shouldBe "Titel"
	}

	test("German counts as one or many") {
		PsyLanguage.set("de")
		count(1, "Film", "Filme", "movie", "movies") shouldBe "1 Film"
		count(3, "Film", "Filme", "movie", "movies") shouldBe "3 Filme"
		PsyLanguage.set("en")
		count(1, "Film", "Filme", "movie", "movies") shouldBe "1 movie"
		count(3, "Film", "Filme", "movie", "movies") shouldBe "3 movies"
	}

	test("the chosen language wins, else the device language if there are texts for it, else English") {
		val available = listOf("de", "en", "fr")
		resolveLanguage(choice = "fr", system = "de", available = available) shouldBe "fr"
		resolveLanguage(choice = "", system = "de", available = available) shouldBe "de"
		resolveLanguage(choice = "", system = "fr", available = available) shouldBe "fr"
		resolveLanguage(choice = "", system = "ja", available = available) shouldBe "en"
		resolveLanguage(choice = "it", system = "de", available = available) shouldBe "de"
		resolveLanguage(choice = null, system = null, available = available) shouldBe "en"
	}

	test("a further language translates the English text, also with numbers and names in it") {
		french.translate("Play") shouldBe "Lire"
		french.translate("12 min left") shouldBe "encore 12 min"
		french.translate("3 of 10") shouldBe "10 sur 3"
		french.translate("Nothing like this") shouldBe null
		french.translate("Untranslated") shouldBe null
	}

	test("a further language falls back to English where its file has no text yet") {
		PsyLanguage.set("fr", french)
		tr("Abspielen", "Play") shouldBe "Lire"
		tr("Pause", "Pause") shouldBe "Pause"
		count(3, "Film", "Filme", "movie", "movies") shouldBe "3 films"
		org.jellyfin.androidtv.psy.home.PsyHomeTexts.forLocale().remaining(12) shouldBe "encore 12 min"
	}

	test("language names are written in their own language") {
		languageName("de") shouldBe "Deutsch"
		languageName("en") shouldBe "English"
		languageName("fr") shouldBe "Français"
	}

	test("source texts become catalog keys with {} for every inserted value") {
		catalogKey("Play") shouldBe "Play"
		catalogKey("Wished: \${line.title}") shouldBe "Wished: {}"
		catalogKey("\$it min left") shouldBe "{} min left"
		catalogKey("Price: \\\$5") shouldBe "Price: \$5"
	}
})
