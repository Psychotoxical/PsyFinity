package org.jellyfin.androidtv.psy.home

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import java.util.UUID

class PsyHomeStateTests : FunSpec({
	val movies = PsyMenuEntry(
		view = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.COLLECTION_FOLDER, name = "Filme", collectionType = CollectionType.MOVIES),
		kind = PsyMenuKind.MOVIES,
		label = "Filme",
	)

	test("failed load keeps the menu") {
		val repo = mockk<PsyHomeRepository>()
		coEvery { repo.load(any()) } throws IllegalStateException("offline")
		coEvery { repo.loadMenuOnly() } returns listOf(movies)

		runBlocking { loadHomeState(repo) } shouldBe PsyHomeState.Failed(listOf(movies))
	}

	test("failed load without menu gives an empty menu") {
		val repo = mockk<PsyHomeRepository>()
		coEvery { repo.load(any()) } throws IllegalStateException("offline")
		coEvery { repo.loadMenuOnly() } throws IllegalStateException("offline")

		runBlocking { loadHomeState(repo) } shouldBe PsyHomeState.Failed(emptyList())
	}

	test("focus is restored to the last line when it is still there") {
		val item = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE, name = "Film A")
		val line = PsyHomeLine(item, "Film A", "Film", item.id, null)
		val data = PsyHomeData(menu = listOf(movies), continueWatching = emptyList(), latest = listOf(line))

		restoreFocus(PsyHomeFocus.Line(PsyHomeList.LATEST, item.id), data) shouldBe PsyHomeFocus.Line(PsyHomeList.LATEST, item.id)
	}

	test("focus falls back to the menu when the line is gone") {
		val data = PsyHomeData(menu = listOf(movies), continueWatching = emptyList(), latest = emptyList())

		restoreFocus(PsyHomeFocus.Line(PsyHomeList.CONTINUE, UUID.randomUUID()), data) shouldBe PsyHomeFocus.Menu(0)
		restoreFocus(PsyHomeFocus.Menu(5), data) shouldBe PsyHomeFocus.Menu(0)
		restoreFocus(null, data) shouldBe PsyHomeFocus.Menu(0)
	}

	test("back from a list goes to the menu, back in the menu asks to close") {
		val vm = PsyHomeViewModel(mockk(relaxed = true))
		vm.focus = PsyHomeFocus.Line(PsyHomeList.CONTINUE, UUID.randomUUID())
		vm.onBack()
		vm.menuFocusPending.value shouldBe true
		vm.exitConfirm.value shouldBe false
		// Handled once: coming back to the home screen later must not pull the focus to the menu again.
		vm.menuFocusHandled()
		vm.menuFocusPending.value shouldBe false

		vm.focus = PsyHomeFocus.Menu(0)
		vm.onBack()
		vm.exitConfirm.value shouldBe true
		vm.dismissExitConfirm()
		vm.exitConfirm.value shouldBe false
	}

	test("play keys go to the upstream key processor, the menu key opens our context menu") {
		forwardsToKeyProcessor(android.view.KeyEvent.KEYCODE_MEDIA_PLAY) shouldBe true
		forwardsToKeyProcessor(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) shouldBe true
		forwardsToKeyProcessor(android.view.KeyEvent.KEYCODE_MENU) shouldBe false
		forwardsToKeyProcessor(android.view.KeyEvent.KEYCODE_DPAD_CENTER) shouldBe false
		opensContextMenu(android.view.KeyEvent.KEYCODE_MENU) shouldBe true
		opensContextMenu(android.view.KeyEvent.KEYCODE_BUTTON_Y) shouldBe true
		opensContextMenu(android.view.KeyEvent.KEYCODE_BACK) shouldBe false
	}

	test("cached counters are reused for the same libraries") {
		val withSummary = movies.copy(summary = "192 · 37 ungesehen")
		mergeSummaries(listOf(movies), listOf(withSummary)) shouldBe listOf(withSummary)
		val other = PsyMenuEntry(BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.COLLECTION_FOLDER, name = "Serien"), PsyMenuKind.SHOWS, "Serien")
		mergeSummaries(listOf(movies, other), listOf(withSummary)) shouldBe listOf(withSummary, other)
		needsSummaryReload(listOf(withSummary, other)) shouldBe true
		needsSummaryReload(listOf(withSummary)) shouldBe false
	}

	test("cached counters count as stale after five minutes") {
		summariesStale(loadedAtMs = 0L, nowMs = 4 * 60_000L) shouldBe false
		summariesStale(loadedAtMs = 0L, nowMs = 5 * 60_000L + 1) shouldBe true
		summariesStale(loadedAtMs = null, nowMs = 0L) shouldBe true
	}

	test("a removed line hands the focus to its neighbour in the same list") {
		fun line(name: String): PsyHomeLine {
			val item = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE, name = name)
			return PsyHomeLine(item, name, "Film", item.id, null)
		}
		val a = line("Film A")
		val b = line("Film B")
		val c = line("Film C")
		val before = PsyHomeData(menu = listOf(movies), continueWatching = listOf(a, b, c), latest = emptyList())
		val after = before.copy(continueWatching = listOf(a, c))
		// B was removed: the line now at its place (C) gets the focus.
		restoreFocus(PsyHomeFocus.Line(PsyHomeList.CONTINUE, b.item.id), after, before) shouldBe PsyHomeFocus.Line(PsyHomeList.CONTINUE, c.item.id)
		// The last line was removed: the one above it.
		restoreFocus(PsyHomeFocus.Line(PsyHomeList.CONTINUE, c.item.id), before.copy(continueWatching = listOf(a, b)), before) shouldBe PsyHomeFocus.Line(PsyHomeList.CONTINUE, b.item.id)
		// The list is empty now: back to the menu.
		restoreFocus(PsyHomeFocus.Line(PsyHomeList.CONTINUE, a.item.id), before.copy(continueWatching = emptyList()), before) shouldBe PsyHomeFocus.Menu(0)
	}

	test("focus on an icon tile is restored") {
		val data = PsyHomeData(menu = listOf(movies), continueWatching = emptyList(), latest = emptyList())
		restoreFocus(PsyHomeFocus.Tile(1), data) shouldBe PsyHomeFocus.Tile(1)
		restoreFocus(PsyHomeFocus.Tile(7), data) shouldBe PsyHomeFocus.Menu(0)
	}

	test("ready state carries both lists") {
		val data = PsyHomeData(menu = listOf(movies), continueWatching = emptyList(), latest = emptyList())
		val repo = mockk<PsyHomeRepository>()
		coEvery { repo.load(any()) } returns data

		runBlocking { loadHomeState(repo) } shouldBe PsyHomeState.Ready(data)
	}

	test("focus captured on resume survives the system focusing the first tile") {
		val viewModel = PsyHomeViewModel(mockk(relaxed = true))
		viewModel.focus = PsyHomeFocus.Menu(0)
		viewModel.onResumed()
		// The kept view gets the Android focus back and Compose focuses the first tile ("Aus").
		viewModel.focus = PsyHomeFocus.Tile(0)

		viewModel.restoreTarget shouldBe PsyHomeFocus.Menu(0)
		viewModel.resumeTick.value shouldBe 1
	}
})
