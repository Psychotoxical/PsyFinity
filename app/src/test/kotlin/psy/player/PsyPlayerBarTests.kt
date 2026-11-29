package org.jellyfin.androidtv.psy.player

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyPlayerBarTests : FunSpec({
	test("the label shows the name of a focused button in the bar") {
		actionLabel(description = "Wiedergabegeschwindigkeit", insideBar = true) shouldBe "Wiedergabegeschwindigkeit"
	}

	test("no label for the seek bar, an unnamed view or focus outside the bar") {
		actionLabel(description = null, insideBar = true) shouldBe ""
		actionLabel(description = "  ", insideBar = true) shouldBe ""
		actionLabel(description = "Menü", insideBar = false) shouldBe ""
	}
})
