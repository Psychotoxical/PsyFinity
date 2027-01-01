package org.jellyfin.androidtv.psy.home

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyMenuScrollTests : FunSpec({
	// Lines of 48 in a menu of 290
	fun distance(offset: Float, container: Float = 290f) = menuScrollDistance(offset, size = 48f, containerSize = container, margin = 48f)

	test("a line with its neighbours in view does not move the menu") {
		distance(48f) shouldBe 0f
		distance(194f) shouldBe 0f
	}

	test("a line at an edge or beyond scrolls until its neighbour is visible too") {
		distance(240f) shouldBe 46f
		distance(290f) shouldBe 96f
		distance(0f) shouldBe -48f
		distance(-48f) shouldBe -96f
	}

	test("a menu too low for the neighbours centres the line") {
		distance(0f, container = 100f) shouldBe -26f
		distance(26f, container = 100f) shouldBe 0f
		distance(0f, container = 40f) shouldBe 8f
	}
})
