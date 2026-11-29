package org.jellyfin.androidtv.psy.components

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyContextMenuKeysTests : FunSpec({
	test("the held OK that opened the menu does not choose an entry") {
		// Repeats of the long press and its release reach the first entry: both are swallowed.
		menuKeyGate(armed = false, confirmKey = true, down = true, repeatCount = 4) shouldBe MenuKeyGate(consume = true, armed = false)
		menuKeyGate(armed = false, confirmKey = true, down = false, repeatCount = 0) shouldBe MenuKeyGate(consume = true, armed = false)
	}

	test("a fresh OK press after opening chooses the entry") {
		menuKeyGate(armed = false, confirmKey = true, down = true, repeatCount = 0) shouldBe MenuKeyGate(consume = false, armed = true)
		menuKeyGate(armed = true, confirmKey = true, down = false, repeatCount = 0) shouldBe MenuKeyGate(consume = false, armed = true)
	}

	test("arrows and back always pass") {
		menuKeyGate(armed = false, confirmKey = false, down = true, repeatCount = 3) shouldBe MenuKeyGate(consume = false, armed = false)
	}
})
