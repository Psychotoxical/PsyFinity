package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class PsyPlaylistPagingTests : FunSpec({
	beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
	afterTest { Dispatchers.resetMain() }

	val level = PsyLibraryLevel.PlaylistTracks(UUID.randomUUID())

	fun entry(song: UUID, entry: String) =
		libraryLine(BaseItemDto(id = song, type = BaseItemKind.AUDIO, name = "Song", playlistItemId = entry), level)

	fun repository(lines: List<PsyLibraryLine>) = mockk<PsyLibraryRepository>(relaxed = true) {
		coEvery { page(any(), any(), any(), any(), any(), any()) } answers {
			val start = arg<Int>(3)
			PsyLibraryPage(lines.drop(start).take(arg(5)), lines.size)
		}
	}

	test("a song that is in the playlist twice stays there twice") {
		val song = UUID.randomUUID()
		val lines = List(250) { entry(if (it % 100 == 8) song else UUID.randomUUID(), "entry $it") }
		val viewModel = PsyLibraryViewModel(repository(lines))
		viewModel.start(level)
		viewModel.focus(90)
		viewModel.focus(190)

		viewModel.state.value.shouldBeInstanceOf<PsyLibraryState.Ready>().lines shouldBe lines
	}

	test("lines the server sends again do not hold up the next page") {
		val first = List(2) { entry(UUID.randomUUID(), "entry $it") }
		val third = entry(UUID.randomUUID(), "entry 2")
		val state = PsyLibraryState.Ready(first, total = 4)
			.plus(PsyLibraryPage(listOf(first.last()), 4))
		state.received shouldBe 3
		state.plus(PsyLibraryPage(listOf(third), 4)).lines shouldBe first + third
		state.plus(PsyLibraryPage(emptyList(), 4)).hasMore shouldBe false
	}

	test("the rest of a long playlist is offered to the music queue") {
		val lines = List(1300) { entry(UUID.randomUUID(), "entry $it") }
		val viewModel = PsyLibraryViewModel(repository(lines))
		viewModel.start(level)

		viewModel.remainingTracks()!!() shouldBe lines.drop(100).map { it.item }
		PsyLibraryViewModel(repository(lines.take(40))).apply { start(level) }.remainingTracks() shouldBe null
	}
})
