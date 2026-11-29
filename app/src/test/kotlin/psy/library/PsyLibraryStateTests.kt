package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import java.util.UUID

class PsyLibraryStateTests : FunSpec({
	val level = PsyLibraryLevel.Movies(UUID.randomUUID())

	test("empty answer gives the empty state") {
		val repo = mockk<PsyLibraryRepository>()
		coEvery { repo.page(level, any(), any(), 0, any()) } returns PsyLibraryPage(emptyList(), 0)
		runBlocking { loadFirstPage(repo, level, PsyLibrarySort.TITLE, PsyLibraryFilter()) } shouldBe PsyLibraryState.Empty
	}

	test("failure gives the failed state") {
		val repo = mockk<PsyLibraryRepository>()
		coEvery { repo.page(level, any(), any(), 0, any()) } throws IllegalStateException("offline")
		runBlocking { loadFirstPage(repo, level, PsyLibrarySort.TITLE, PsyLibraryFilter()) } shouldBe PsyLibraryState.Failed
	}

	test("lines and total are kept") {
		val repo = mockk<PsyLibraryRepository>()
		coEvery { repo.page(level, any(), any(), 0, any()) } returns PsyLibraryPage(List(3) { mockk(relaxed = true) }, 439)
		runBlocking { loadFirstPage(repo, level, PsyLibrarySort.TITLE, PsyLibraryFilter()) }
			.shouldBeInstanceOf<PsyLibraryState.Ready>().total shouldBe 439
	}

	test("an empty or failed list still offers the options, a failed one also a retry") {
		emptyActions(PsyLibraryState.Empty) shouldBe listOf(PsyEmptyAction.OPTIONS)
		emptyActions(PsyLibraryState.Failed) shouldBe listOf(PsyEmptyAction.RETRY, PsyEmptyAction.OPTIONS)
		emptyActions(PsyLibraryState.Loading) shouldBe emptyList()
	}

	test("coming back reloads the list unless it is still loading") {
		shouldReloadOnReturn(PsyLibraryState.Loading) shouldBe false
		shouldReloadOnReturn(PsyLibraryState.Empty) shouldBe true
		shouldReloadOnReturn(PsyLibraryState.Failed) shouldBe true
		shouldReloadOnReturn(PsyLibraryState.Ready(emptyList(), 0)) shouldBe true
	}

	test("after the restore the live focus wins (a dialog closing must not jump back)") {
		val viewModel = PsyLibraryViewModel(mockk(relaxed = true))
		viewModel.focus(3)
		viewModel.onResumed()
		viewModel.restoreIndex() shouldBe 3
		viewModel.restoreHandled()
		viewModel.focus(40)
		viewModel.restoreIndex() shouldBe 40
	}

	test("only the last of several quick saves runs, one after another") {
		val ran = mutableListOf<Int>()
		runBlocking {
			val saver = PsySerialSaver(this, debounceMs = 50)
			saver.submit { ran += 1 }
			saver.submit { ran += 2 }
			saver.submit { ran += 3 }
		}
		ran shouldBe listOf(3)
	}
	test("a line that is already on screen gets the focus back without the list moving") {
		restoreScrollTarget(index = 227, visible = 222..232) shouldBe null
		restoreScrollTarget(index = 227, visible = 0..10) shouldBe 222
		restoreScrollTarget(index = 3, visible = IntRange.EMPTY) shouldBe 0
	}
})
