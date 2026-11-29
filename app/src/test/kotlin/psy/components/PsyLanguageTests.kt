package org.jellyfin.androidtv.psy.components

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyLanguageTests : FunSpec({
	afterTest { PsyLanguage.german = true }

	test("German devices get the German text, every other language the English one") {
		PsyLanguage.german = PsyLanguage.isGerman("de")
		tr("Abspielen", "Play") shouldBe "Abspielen"
		PsyLanguage.german = PsyLanguage.isGerman("en")
		tr("Abspielen", "Play") shouldBe "Play"
		PsyLanguage.isGerman("fr") shouldBe false
	}

	test("labels and captions switch with the language") {
		PsyLanguage.german = false
		org.jellyfin.androidtv.psy.library.PsyLibrarySort.TITLE.label shouldBe "Title"
		org.jellyfin.androidtv.psy.library.PsyLibraryView.LIST.label shouldBe "List"
		org.jellyfin.androidtv.psy.library.playedFilterLabel(false) shouldBe "Unwatched"
		org.jellyfin.androidtv.psy.player.outputPanel(org.jellyfin.androidtv.psy.player.PsyAudioDevice.SPEAKER, passthrough = false).device shouldBe "Speaker"
		PsyLanguage.german = true
		org.jellyfin.androidtv.psy.library.PsyLibrarySort.TITLE.label shouldBe "Titel"
	}

	test("German counts as one or many") {
		PsyLanguage.german = true
		count(1, "Film", "Filme", "movie", "movies") shouldBe "1 Film"
		count(3, "Film", "Filme", "movie", "movies") shouldBe "3 Filme"
		PsyLanguage.german = false
		count(1, "Film", "Filme", "movie", "movies") shouldBe "1 movie"
		count(3, "Film", "Filme", "movie", "movies") shouldBe "3 movies"
	}
})
