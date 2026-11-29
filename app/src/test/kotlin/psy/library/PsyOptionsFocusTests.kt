package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyOptionsFocusTests : FunSpec({
	test("the first visible row of the side menu takes the focus") {
		firstOptionsRow(hasView = true, hasArea = true, hasSort = true) shouldBe PsyOptionsRow.VIEW
		firstOptionsRow(hasView = false, hasArea = true, hasSort = true) shouldBe PsyOptionsRow.AREA
		firstOptionsRow(hasView = false, hasArea = false, hasSort = true) shouldBe PsyOptionsRow.SORT
		firstOptionsRow(hasView = false, hasArea = false, hasSort = false) shouldBe PsyOptionsRow.SEARCH
	}
})
