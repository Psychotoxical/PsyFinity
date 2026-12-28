package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyHoldScrollTests : FunSpec({
	test("a held key speeds up, in grids less than in lists") {
		listOf(400L, 1_500L, 3_000L, 6_000L).map { holdStep(it, columns = 1) } shouldBe listOf(1, 2, 4, 8)
		listOf(400L, 1_500L, 3_000L, 6_000L).map { holdStep(it, columns = 6) } shouldBe listOf(1, 2, 2, 3)
	}

	test("the jump ends at the first and the last line") {
		holdTarget(index = 10, direction = 1, step = 8, columns = 1, loaded = 100) shouldBe 18
		holdTarget(index = 97, direction = 1, step = 8, columns = 1, loaded = 100) shouldBe 99
		holdTarget(index = 3, direction = -1, step = 8, columns = 1, loaded = 100) shouldBe 0
		holdTarget(index = 99, direction = 1, step = 8, columns = 1, loaded = 100) shouldBe 99
	}

	test("a grid keeps the column") {
		holdTarget(index = 8, direction = 1, step = 3, columns = 6, loaded = 100) shouldBe 26
		holdTarget(index = 8, direction = -1, step = 3, columns = 6, loaded = 100) shouldBe 2
		holdTarget(index = 92, direction = 1, step = 3, columns = 6, loaded = 100) shouldBe 98
	}
})
