package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.util.UUID

class PsyLibraryViewTests : FunSpec({
	val view = UUID.randomUUID()

	test("movies offer the list and six Estuary views, shows also the banner, other levels only the list") {
		viewOptions(PsyLibraryLevel.Movies(view)) shouldBe listOf(
			PsyLibraryView.LIST, PsyLibraryView.WIDE_LIST, PsyLibraryView.INFO_WALL, PsyLibraryView.WALL,
			PsyLibraryView.POSTER, PsyLibraryView.SHIFT, PsyLibraryView.FANART,
		)
		viewOptions(PsyLibraryLevel.Shows(view)).last() shouldBe PsyLibraryView.BANNER
		viewOptions(PsyLibraryLevel.Seasons(view)) shouldBe listOf(PsyLibraryView.LIST)
		viewOptions(PsyLibraryLevel.Artists(view)) shouldBe listOf(PsyLibraryView.LIST)
	}

	test("the side menu steps through the views and wraps around") {
		nextView(PsyLibraryView.LIST, PsyLibraryLevel.Movies(view)) shouldBe PsyLibraryView.WIDE_LIST
		nextView(PsyLibraryView.FANART, PsyLibraryLevel.Movies(view)) shouldBe PsyLibraryView.LIST
		nextView(PsyLibraryView.FANART, PsyLibraryLevel.Shows(view)) shouldBe PsyLibraryView.BANNER
	}

	test("a stored view is read back, unknown or unoffered values fall back to the list") {
		viewFromStored("WALL", PsyLibraryLevel.Movies(view)) shouldBe PsyLibraryView.WALL
		viewFromStored("BANNER", PsyLibraryLevel.Movies(view)) shouldBe PsyLibraryView.LIST
		viewFromStored("", PsyLibraryLevel.Shows(view)) shouldBe PsyLibraryView.LIST
		PsyLibraryView.INFO_WALL.label shouldBe "InfoWall"
	}

	test("left opens the side menu in lists always, in grids only from the first column, in rows only from the first item") {
		leftOpensOptions(PsyLibraryView.LIST, index = 7) shouldBe true
		leftOpensOptions(PsyLibraryView.FANART, index = 7) shouldBe true
		leftOpensOptions(PsyLibraryView.WALL, index = 6) shouldBe true
		leftOpensOptions(PsyLibraryView.WALL, index = 7) shouldBe false
		leftOpensOptions(PsyLibraryView.INFO_WALL, index = 4) shouldBe true
		leftOpensOptions(PsyLibraryView.INFO_WALL, index = 5) shouldBe false
		leftOpensOptions(PsyLibraryView.BANNER, index = 2) shouldBe true
		leftOpensOptions(PsyLibraryView.BANNER, index = 3) shouldBe false
		leftOpensOptions(PsyLibraryView.SHIFT, index = 0) shouldBe true
		leftOpensOptions(PsyLibraryView.SHIFT, index = 1) shouldBe false
	}
})
