package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.ItemFields
import java.util.UUID

class PsyLettersTests : FunSpec({
	val movies = PsyLibraryLevel.Movies(UUID.randomUUID())

	test("umlauts count as their base letter, digits and signs go under #") {
		letterOf("matrix") shouldBe 'M'
		letterOf("Überfall") shouldBe 'U'
		letterOf("0000000300") shouldBe '#'
		letterOf("...und dann") shouldBe '#'
		letterOf(null) shouldBe '#'
	}

	test("a letter leads to its first line, whatever comes in between") {
		letterIndex(listOf("0000000300", "alien", "aliens", "matrix", "zulu", "über").map(::letterOf)) shouldBe
			mapOf('#' to 0, 'A' to 1, 'M' to 3, 'Z' to 4, 'U' to 5)
	}

	test("up and down skip letters without lines and stop at the ends") {
		val used = setOf('#', 'A', 'M')
		nextLetter('A', 1, used) shouldBe 'M'
		nextLetter('M', -1, used) shouldBe 'A'
		nextLetter('M', 1, used) shouldBe 'M'
		nextLetter('#', -1, used) shouldBe '#'
	}

	test("letters are offered for movies and series by title only") {
		offersLetters(movies, PsyLibrarySort.TITLE) shouldBe true
		offersLetters(PsyLibraryLevel.Shows(UUID.randomUUID()), PsyLibrarySort.TITLE) shouldBe true
		offersLetters(movies, PsyLibrarySort.ADDED) shouldBe false
		offersLetters(PsyLibraryLevel.Collection(UUID.randomUUID()), PsyLibrarySort.TITLE) shouldBe false
	}

	test("right opens the letters where nothing lies to the right") {
		rightOpensLetters(PsyLibraryView.LIST, 4, 10) shouldBe true
		rightOpensLetters(PsyLibraryView.WALL, 4, 10) shouldBe false
		rightOpensLetters(PsyLibraryView.WALL, 5, 10) shouldBe true
		rightOpensLetters(PsyLibraryView.WALL, 9, 10) shouldBe true
		rightOpensLetters(PsyLibraryView.POSTER, 9, 10) shouldBe false
	}

	test("the letters come from the same list, in the same order and with the same filter") {
		val filter = PsyLibraryFilter(played = false, favoritesOnly = true)
		val page = requireNotNull(libraryQuery(movies, PsyLibrarySort.TITLE, filter, 0))
		val names = requireNotNull(sortNamesQuery(movies, PsyLibrarySort.TITLE, filter, PsyLibrarySort.TITLE.order))
		names.limit shouldBe null
		names.fields shouldBe setOf(ItemFields.SORT_NAME)
		names.copy(limit = page.limit, fields = page.fields, enableImages = page.enableImages, enableUserData = page.enableUserData) shouldBe page
	}
})
