package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.UserItemDataDto
import java.util.UUID

private const val TICKS_PER_MINUTE = 600_000_000L

private fun data(id: UUID, played: Boolean = false, unplayed: Int? = null, positionMin: Long = 0) = UserItemDataDto(
	playbackPositionTicks = positionMin * TICKS_PER_MINUTE, playCount = 0, isFavorite = false, played = played,
	key = id.toString(), itemId = id, unplayedItemCount = unplayed,
)

private fun item(type: BaseItemKind, name: String, block: (UUID) -> BaseItemDto.() -> BaseItemDto = { { this } }): BaseItemDto {
	val id = UUID.randomUUID()
	return block(id)(BaseItemDto(id = id, type = type, name = name, userData = data(id)))
}

class PsyLibraryModelsTests : FunSpec({
	val view = UUID.randomUUID()

	test("movie line shows the year") {
		val line = libraryLine(item(BaseItemKind.MOVIE, "Film A") { { copy(productionYear = 2016) } }, PsyLibraryLevel.Movies(view))
		line.kind shouldBe PsyLineKind.MOVIE
		line.title shouldBe "Film A"
		line.trailing shouldBe "2016"
	}

	test("collection line shows the number of movies") {
		val line = libraryLine(item(BaseItemKind.BOX_SET, "Reihe A") { { copy(childCount = 4) } }, PsyLibraryLevel.Movies(view))
		line.kind shouldBe PsyLineKind.COLLECTION
		line.trailing shouldBe "4 Filme"
	}

	test("series and season lines show watched of total") {
		val series = item(BaseItemKind.SERIES, "Serie A") { id -> { copy(recursiveItemCount = 8, userData = data(id, unplayed = 5)) } }
		libraryLine(series, PsyLibraryLevel.Shows(view)).trailing shouldBe "3 / 8"
		val season = item(BaseItemKind.SEASON, "Staffel 3") { id -> { copy(childCount = 8, userData = data(id, unplayed = 8)) } }
		libraryLine(season, PsyLibraryLevel.Seasons(UUID.randomUUID())).let {
			it.title shouldBe "Staffel 3"
			it.trailing shouldBe "0 / 8"
			it.kind shouldBe PsyLineKind.SEASON
		}
	}

	test("episode line is numbered and shows the runtime") {
		val episode = item(BaseItemKind.EPISODE, "Die Rechnung") { id -> { copy(indexNumber = 4, runTimeTicks = 51 * TICKS_PER_MINUTE, userData = data(id, played = true)) } }
		libraryLine(episode, PsyLibraryLevel.Episodes(UUID.randomUUID(), UUID.randomUUID())).let {
			it.title shouldBe "4. Die Rechnung"
			it.trailing shouldBe "51 min"
			it.watched shouldBe true
		}
	}

	test("file line drops the extension and shows h:mm:ss") {
		val file = item(BaseItemKind.VIDEO, "Band - Live 1987.ts") { { copy(runTimeTicks = (112 * 60 + 40) * 10_000_000L) } }
		libraryLine(file, PsyLibraryLevel.Files(view)).let {
			it.kind shouldBe PsyLineKind.FILE
			it.title shouldBe "Band - Live 1987"
			it.trailing shouldBe "1:52:40"
		}
	}

	test("missing values give no trailing text") {
		libraryLine(item(BaseItemKind.MOVIE, "Film B"), PsyLibraryLevel.Movies(view)).trailing shouldBe null
		libraryLine(item(BaseItemKind.SERIES, "Serie B"), PsyLibraryLevel.Shows(view)).trailing shouldBe null
	}

	test("movie query groups collections") {
		val q = libraryQuery(PsyLibraryLevel.Movies(view), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0)!!
		q.parentId shouldBe view
		q.includeItemTypes shouldBe listOf(BaseItemKind.MOVIE)
		q.collapseBoxSetItems shouldBe true
		q.recursive shouldBe true
		q.sortBy shouldBe listOf(ItemSortBy.SORT_NAME)
		q.limit shouldBe 100
	}

	test("file query is recursive over all video kinds, sorted by name") {
		val q = libraryQuery(PsyLibraryLevel.Files(view), PsyLibrarySort.TITLE, PsyLibraryFilter(), 100)!!
		q.recursive shouldBe true
		q.includeItemTypes!!.shouldContainAll(BaseItemKind.VIDEO, BaseItemKind.MOVIE, BaseItemKind.MUSIC_VIDEO)
		q.startIndex shouldBe 100
	}

	test("collection query is sorted by year") {
		val boxSet = UUID.randomUUID()
		val q = libraryQuery(PsyLibraryLevel.Collection(boxSet), PsyLibrarySort.ADDED, PsyLibraryFilter(), 0)!!
		q.parentId shouldBe boxSet
		q.sortBy shouldBe listOf(ItemSortBy.PRODUCTION_YEAR, ItemSortBy.SORT_NAME)
		q.sortOrder shouldBe listOf(SortOrder.ASCENDING, SortOrder.ASCENDING)
	}

	test("filters map to the request") {
		val q = libraryQuery(PsyLibraryLevel.Movies(view), PsyLibrarySort.TITLE, PsyLibraryFilter(played = false, favoritesOnly = true), 0)!!
		q.isPlayed shouldBe false
		q.isFavorite shouldBe true
	}

	test("equal sort values are ordered by name, so pages do not overlap") {
		val q = libraryQuery(PsyLibraryLevel.Movies(view), PsyLibrarySort.RATING, PsyLibraryFilter(), 0)!!
		q.sortBy shouldBe listOf(ItemSortBy.COMMUNITY_RATING, ItemSortBy.SORT_NAME)
		// One direction per key, as upstream: the chosen one for the sort, names always A → Z.
		q.sortOrder shouldBe listOf(SortOrder.DESCENDING, SortOrder.ASCENDING)
	}

	test("a reload loads enough lines to reach the focused one") {
		pageLimitFor(0) shouldBe 100
		pageLimitFor(99) shouldBe 100
		pageLimitFor(250) shouldBe 300
		libraryQuery(PsyLibraryLevel.Movies(view), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0, limit = 300)!!.limit shouldBe 300
	}

	test("an appended page skips lines that are already loaded") {
		val a = libraryLine(item(BaseItemKind.MOVIE, "Film A"), PsyLibraryLevel.Movies(view))
		val b = libraryLine(item(BaseItemKind.MOVIE, "Film B"), PsyLibraryLevel.Movies(view))
		val c = libraryLine(item(BaseItemKind.MOVIE, "Film C"), PsyLibraryLevel.Movies(view))
		appendLines(listOf(a, b), listOf(b, c)) shouldBe listOf(a, b, c)
	}

	test("seasons and episodes go through the tv shows api") {
		libraryQuery(PsyLibraryLevel.Seasons(UUID.randomUUID()), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0) shouldBe null
		libraryQuery(PsyLibraryLevel.Episodes(UUID.randomUUID(), UUID.randomUUID()), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0) shouldBe null
	}

	test("next page loads sixty lines before the end, so a held key does not run into the gap") {
		shouldLoadMore(39, 100) shouldBe false
		shouldLoadMore(40, 100) shouldBe true
		PsyLibraryState.Ready(emptyList(), total = 439, received = 438).hasMore shouldBe true
		PsyLibraryState.Ready(emptyList(), total = 439, received = 439).hasMore shouldBe false
	}
})
