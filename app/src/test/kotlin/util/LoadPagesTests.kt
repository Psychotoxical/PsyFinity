package org.jellyfin.androidtv.util

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class LoadPagesTests : FunSpec({
	fun source(size: Int): suspend (Int, Int) -> LoadedPage<Int> =
		{ start, limit -> LoadedPage((0 until size).drop(start).take(limit), size) }

	test("all pages are loaded in order") {
		loadPages(load = source(1234)) shouldBe (0 until 1234).toList()
		loadPages(startIndex = 100, load = source(1234)) shouldBe (100 until 1234).toList()
	}

	test("the limit holds, and an empty page ends a list with a wrong total") {
		loadPages(limit = 700, load = source(1234)).size shouldBe 700
		loadPages { _, _ -> LoadedPage(emptyList<Int>(), 50) } shouldBe emptyList()
	}
})
