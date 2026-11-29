package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.BaseItemPerson
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.PersonKind
import org.jellyfin.sdk.model.api.SortOrder
import java.time.LocalDateTime
import java.util.UUID

class PsyPersonLevelTests : FunSpec({
	val person = UUID.randomUUID()
	val level = PsyLibraryLevel.Person(person)

	test("person query finds everything with the person, newest first") {
		val q = libraryQuery(level, PsyLibrarySort.TITLE, PsyLibraryFilter(), 0)!!
		q.personIds shouldBe listOf(person)
		// Guest stars and musicians often appear only in episodes or music videos: those count too.
		q.includeItemTypes shouldBe listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES, BaseItemKind.EPISODE, BaseItemKind.MUSIC_VIDEO, BaseItemKind.VIDEO)
		q.recursive shouldBe true
		q.sortBy shouldBe listOf(ItemSortBy.PREMIERE_DATE, ItemSortBy.SORT_NAME)
		q.sortOrder shouldBe listOf(SortOrder.DESCENDING, SortOrder.ASCENDING)
		q.fields!! shouldContain ItemFields.PEOPLE
		q.parentId shouldBe null
	}

	test("a line shows the role of the person and the year, a series says Serie") {
		val movie = BaseItemDto(
			id = UUID.randomUUID(), type = BaseItemKind.MOVIE, name = "Film A", productionYear = 2016,
			people = listOf(BaseItemPerson(name = "Person A", id = person, role = "Rolle A", type = PersonKind.ACTOR)),
		)
		val series = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.SERIES, name = "Serie A")
		libraryLine(movie, level).role shouldBe "Rolle A"
		libraryLine(movie, level).trailing shouldBe "2016"
		libraryLine(series, level).trailing shouldBe "Serie"
		libraryLine(series, level).role shouldBe null
		val episode = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.EPISODE, name = "Folge A", seriesName = "Serie A")
		libraryLine(episode, level).trailing shouldBe "Serie A"
	}

	test("person panel with and without birth data") {
		val full = BaseItemDto(
			id = person, type = BaseItemKind.PERSON, name = "Person A", overview = "Bio A",
			premiereDate = LocalDateTime.of(1984, 3, 1, 0, 0), productionLocations = listOf("Ort A"),
		)
		personPanel(full, movies = 5, series = 1) shouldBe PsyLeftPanel(
			title = "Person A", tagline = "geboren 1984 in Ort A", meta = listOf("5 Filme", "1 Serie"), body = "Bio A", origin = null,
		)
		val bare = BaseItemDto(id = person, type = BaseItemKind.PERSON, name = "Person A")
		personPanel(bare, movies = 1, series = 0) shouldBe PsyLeftPanel(
			title = "Person A", tagline = null, meta = listOf("1 Film"), body = null, origin = null,
		)
	}

	test("series count includes the series of guest episodes once") {
		fun line(type: BaseItemKind, name: String, series: String? = null) =
			libraryLine(BaseItemDto(id = UUID.randomUUID(), type = type, name = name, seriesName = series), level)
		personSeriesCount(listOf(
			line(BaseItemKind.MOVIE, "Film A"),
			line(BaseItemKind.SERIES, "Serie A"),
			line(BaseItemKind.EPISODE, "Folge 1", "Serie B"),
			line(BaseItemKind.EPISODE, "Folge 2", "Serie B"),
		)) shouldBe 2
	}

	test("person level survives the fragment arguments") {
		decodeLevel(encodeLevel(level)) shouldBe level
	}
})
