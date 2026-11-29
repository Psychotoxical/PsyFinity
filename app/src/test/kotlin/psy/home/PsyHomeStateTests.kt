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

	test("play and menu keys go to the upstream key processor like on the upstream home rows") {
		forwardsToKeyProcessor(android.view.KeyEvent.KEYCODE_MEDIA_PLAY) shouldBe true
		forwardsToKeyProcessor(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) shouldBe true
		forwardsToKeyProcessor(android.view.KeyEvent.KEYCODE_MENU) shouldBe true
		forwardsToKeyProcessor(android.view.KeyEvent.KEYCODE_BUTTON_Y) shouldBe true
		forwardsToKeyProcessor(android.view.KeyEvent.KEYCODE_DPAD_CENTER) shouldBe false
		forwardsToKeyProcessor(android.view.KeyEvent.KEYCODE_BACK) shouldBe false
	}

	test("ready state carries both lists") {
		val data = PsyHomeData(menu = listOf(movies), continueWatching = emptyList(), latest = emptyList())
		val repo = mockk<PsyHomeRepository>()
		coEvery { repo.load(any()) } returns data

		runBlocking { loadHomeState(repo) } shouldBe PsyHomeState.Ready(data)
	}
})
