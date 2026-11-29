package org.jellyfin.androidtv.psy.info

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyInfoFocusTests : FunSpec({
	test("first visit starts on the first button") {
		restoreInfoFocus(null, buttons = 3, cast = 5) shouldBe PsyInfoFocus.Button(0)
	}

	test("a button that is gone falls back to the last one") {
		restoreInfoFocus(PsyInfoFocus.Button(5), buttons = 3, cast = 5) shouldBe PsyInfoFocus.Button(2)
	}

	test("the actor comes back after the person page") {
		restoreInfoFocus(PsyInfoFocus.Cast(4), buttons = 3, cast = 10) shouldBe PsyInfoFocus.Cast(4)
	}

	test("without cast the focus goes to the first button") {
		restoreInfoFocus(PsyInfoFocus.Cast(4), buttons = 3, cast = 0) shouldBe PsyInfoFocus.Button(0)
	}

	test("the plot stays the plot") {
		restoreInfoFocus(PsyInfoFocus.Plot, buttons = 1, cast = 0) shouldBe PsyInfoFocus.Plot
	}
})
