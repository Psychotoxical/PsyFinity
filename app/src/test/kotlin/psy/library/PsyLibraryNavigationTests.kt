package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.psy.home.PsyMenuEntry
import org.jellyfin.androidtv.psy.home.PsyMenuKind
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import java.util.UUID

class PsyLibraryNavigationTests : FunSpec({
	fun entry(kind: PsyMenuKind): Pair<PsyMenuEntry, UUID> {
		val id = UUID.randomUUID()
		return PsyMenuEntry(BaseItemDto(id = id, type = BaseItemKind.COLLECTION_FOLDER, name = "X"), kind, "X") to id
	}

	fun line(type: BaseItemKind, kind: PsyLineKind, seriesId: UUID? = null): PsyLibraryLine =
		PsyLibraryLine(BaseItemDto(id = UUID.randomUUID(), type = type, seriesId = seriesId), "t", null, false, null, kind)

	test("menu entries open their list level") {
		entry(PsyMenuKind.MOVIES).let { (e, id) -> menuDestinationLevel(e) shouldBe PsyLibraryLevel.Movies(id) }
		entry(PsyMenuKind.SHOWS).let { (e, id) -> menuDestinationLevel(e) shouldBe PsyLibraryLevel.Shows(id) }
		entry(PsyMenuKind.OTHER).let { (e, id) -> menuDestinationLevel(e) shouldBe PsyLibraryLevel.Files(id) }
	}

	test("collections, series and seasons open the next level, the rest opens nothing") {
		val view = PsyLibraryLevel.Movies(UUID.randomUUID())
		val boxSet = line(BaseItemKind.BOX_SET, PsyLineKind.COLLECTION)
		childLevel(boxSet, view) shouldBe PsyLibraryLevel.Collection(boxSet.item.id)
		val series = line(BaseItemKind.SERIES, PsyLineKind.SERIES)
		childLevel(series, PsyLibraryLevel.Shows(UUID.randomUUID())) shouldBe PsyLibraryLevel.Seasons(series.item.id)
		val seriesId = UUID.randomUUID()
		val season = line(BaseItemKind.SEASON, PsyLineKind.SEASON, seriesId)
		childLevel(season, PsyLibraryLevel.Seasons(seriesId)) shouldBe PsyLibraryLevel.Episodes(seriesId, season.item.id)
		childLevel(line(BaseItemKind.MOVIE, PsyLineKind.MOVIE), view) shouldBe null
		childLevel(line(BaseItemKind.EPISODE, PsyLineKind.EPISODE), view) shouldBe null
	}

	test("levels survive the trip through fragment arguments") {
		listOf(
			PsyLibraryLevel.Movies(UUID.randomUUID()),
			PsyLibraryLevel.Collection(UUID.randomUUID()),
			PsyLibraryLevel.Shows(UUID.randomUUID()),
			PsyLibraryLevel.Seasons(UUID.randomUUID()),
			PsyLibraryLevel.Episodes(UUID.randomUUID(), UUID.randomUUID()),
			PsyLibraryLevel.Files(UUID.randomUUID()),
		).forEach { decodeLevel(encodeLevel(it)) shouldBe it }
		decodeLevel("garbage") shouldBe null
	}

	test("library root is the shortest parent folder of the files") {
		libraryRoot(listOf("/m/Konzerte/Fest/a.mkv", "/m/Konzerte/b.mkv", "/m/Konzerte/Fest/Tag 2/c.mkv")) shouldBe "/m/Konzerte"
		libraryRoot(emptyList()) shouldBe null
	}

	test("a library opened from Google TV: movies, shows and other libraries get the Psy list, music opens the artists, live tv stays upstream") {
		fun view(type: CollectionType?) = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.COLLECTION_FOLDER, name = "Bibliothek A", collectionType = type)
		view(CollectionType.MOVIES).let { userViewLevel(it) shouldBe PsyLibraryLevel.Movies(it.id) }
		view(CollectionType.TVSHOWS).let { userViewLevel(it) shouldBe PsyLibraryLevel.Shows(it.id) }
		view(CollectionType.MUSICVIDEOS).let { userViewLevel(it) shouldBe PsyLibraryLevel.Files(it.id) }
		view(null).let { userViewLevel(it) shouldBe PsyLibraryLevel.Files(it.id) }
		view(CollectionType.MUSIC).let { userViewLevel(it) shouldBe PsyLibraryLevel.Artists(it.id) }
		userViewLevel(view(CollectionType.LIVETV)) shouldBe null
	}
})
