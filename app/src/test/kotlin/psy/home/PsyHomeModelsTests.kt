package org.jellyfin.androidtv.psy.home

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.UserItemDataDto
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

private val zone: ZoneId = ZoneId.of("Europe/Berlin")
private val t0: Instant = LocalDateTime.of(2026, 11, 28, 20, 15).atZone(zone).toInstant()
private const val TICKS_PER_MINUTE = 600_000_000L

// The SDK hands out dates already converted to the device's local time.
private fun local(instant: Instant) = LocalDateTime.ofInstant(instant, zone)

private fun view(name: String, type: CollectionType?) =
	BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.COLLECTION_FOLDER, name = name, collectionType = type)

private fun userData(id: UUID, played: Instant? = null, positionMin: Long = 0) = UserItemDataDto(
	playbackPositionTicks = positionMin * TICKS_PER_MINUTE,
	playCount = 0,
	isFavorite = false,
	played = false,
	key = id.toString(),
	itemId = id,
	lastPlayedDate = played?.let(::local),
)

private fun movie(name: String, year: Int = 2024, runtimeMin: Long = 120, positionMin: Long = 0, played: Instant? = null, created: Instant? = null): BaseItemDto {
	val id = UUID.randomUUID()
	return BaseItemDto(
		id = id, type = BaseItemKind.MOVIE, name = name, productionYear = year,
		runTimeTicks = runtimeMin * TICKS_PER_MINUTE, dateCreated = created?.let(::local),
		userData = userData(id, played, positionMin),
	)
}

private fun episode(name: String = "Folge", series: String = "Serie B", season: Int = 1, number: Int = 1, runtimeMin: Long = 50, positionMin: Long = 0, played: Instant? = null, id: UUID = UUID.randomUUID()) =
	BaseItemDto(
		id = id, type = BaseItemKind.EPISODE, name = name, seriesName = series,
		parentIndexNumber = season, indexNumber = number, runTimeTicks = runtimeMin * TICKS_PER_MINUTE,
		userData = userData(id, played, positionMin),
	)

class PsyHomeModelsTests : FunSpec({
	val texts = PsyHomeTexts.German

	test("unknown library types become own menu entries") {
		menuKindOf(CollectionType.HOMEVIDEOS) shouldBe PsyMenuKind.OTHER
		menuKindOf(CollectionType.FOLDERS) shouldBe PsyMenuKind.OTHER
		menuKindOf(null) shouldBe PsyMenuKind.OTHER
		menuKindOf(CollectionType.MOVIES) shouldBe PsyMenuKind.MOVIES
		menuKindOf(CollectionType.TVSHOWS) shouldBe PsyMenuKind.SHOWS
	}

	test("music counter in singular and plural") {
		PsyHomeTexts.German.musicSummary(1, 1) shouldBe "1 Interpret · 1 Album"
		PsyHomeTexts.German.musicSummary(16, 90) shouldBe "16 Interpreten · 90 Alben"
	}

	test("menu orders movies, shows, music, then others; collections live inside the movie list") {
		val menu = buildMenu(
			listOf(
				view("Konzerte", CollectionType.FOLDERS),
				view("Sammlungen", CollectionType.BOXSETS),
				view("Serien", CollectionType.TVSHOWS),
				view("Musik", CollectionType.MUSIC),
				view("Filme", CollectionType.MOVIES),
				view("Live", CollectionType.LIVETV),
			)
		)
		menu.map { it.label } shouldBe listOf("Filme", "Serien", "Musik", "Konzerte")
		menu.map { it.kind } shouldBe listOf(PsyMenuKind.MOVIES, PsyMenuKind.SHOWS, PsyMenuKind.MUSIC, PsyMenuKind.OTHER)
	}

	test("continue list merges, dedupes and sorts by last played") {
		val sharedId = UUID.randomUUID()
		val lines = continueLines(
			resume = listOf(
				movie("Film A", played = t0.minusSeconds(5 * 3600), positionMin = 10),
				episode(name = "Folge 1", number = 1, played = t0.minusSeconds(3600), positionMin = 5, id = sharedId),
			),
			nextUp = listOf(episode(name = "Folge 1", number = 1, id = sharedId), episode(name = "Folge 2", number = 2)),
			now = t0, zone = zone, texts = texts,
		)
		lines.map { it.title to it.item.name } shouldBe listOf("Serie B" to "Folge 1", "Film A" to "Film A", "Serie B" to "Folge 2")
	}

	test("continue list keeps at most twelve lines") {
		val many = (1..20).map { movie("Film $it", played = t0.minusSeconds(it * 60L), positionMin = 1) }
		continueLines(many, emptyList(), t0, zone, texts).size shouldBe 12
	}

	test("episode detail text") {
		continueLines(listOf(episode(name = "Die Rechnung", season = 3, number = 4, runtimeMin = 51, positionMin = 19, played = t0)), emptyList(), t0, zone, texts)
			.single().detail shouldBe "S03E04 Die Rechnung · noch 32 min"
	}

	test("movie detail text with remaining time") {
		continueLines(listOf(movie("Film A", runtimeMin = 118, positionMin = 72, played = t0)), emptyList(), t0, zone, texts)
			.single().detail shouldBe "Film · noch 46 min"
	}

	test("music videos and plain videos are not called movies") {
		val clip = movie("Konzert A", runtimeMin = 60, positionMin = 30, played = t0).copy(type = BaseItemKind.MUSIC_VIDEO)
		val video = movie("Aufnahme B", runtimeMin = 60, positionMin = 50, played = t0).copy(type = BaseItemKind.VIDEO)
		continueLines(listOf(clip, video), emptyList(), t0, zone, texts).map { it.detail } shouldBe
			listOf("Musikvideo · noch 30 min", "Video · noch 10 min")
	}

	test("latest movie detail text with year and day") {
		latestLines(listOf(movie("Film A", year = 2024, created = t0.minusSeconds(86_400))), t0, zone, texts)
			.single().detail shouldBe "Film · 2024 · gestern"
	}

	test("latest grouped series shows new episode count") {
		val series = BaseItemDto(
			id = UUID.randomUUID(), type = BaseItemKind.SERIES, name = "Serie C",
			childCount = 3, dateCreated = local(t0.minusSeconds(3 * 86_400)),
		)
		latestLines(listOf(series), t0, zone, texts).single().detail shouldBe "3 neue Folgen · vor 3 Tagen"
	}

	test("added just before midnight yesterday is yesterday, not today") {
		val lateYesterday = LocalDateTime.of(2026, 11, 27, 23, 30).atZone(zone).toInstant()
		latestLines(listOf(movie("Film A", year = 2020, created = lateYesterday)), t0, zone, texts)
			.single().detail shouldBe "Film · 2020 · gestern"
	}

	test("latest order uses the newest episode of a grouped series") {
		val oldSeries = BaseItemDto(
			id = UUID.randomUUID(), type = BaseItemKind.SERIES, name = "Serie C", childCount = 3,
			dateCreated = local(t0.minusSeconds(400 * 86_400L)), dateLastMediaAdded = local(t0.minusSeconds(3600)),
		)
		val films = (1..12).map { movie("Film $it", created = t0.minusSeconds(it * 86_400L)) }
		val ordered = latestOrder(films + oldSeries)
		ordered.first().name shouldBe "Serie C"
		latestLines(ordered, t0, zone, texts).first().detail shouldBe "3 neue Folgen · heute"
	}

	test("relative dates") {
		relativeDay(t0.minusSeconds(3600), t0, zone, texts) shouldBe "heute"
		relativeDay(t0.minusSeconds(86_400), t0, zone, texts) shouldBe "gestern"
		relativeDay(t0.minusSeconds(3 * 86_400), t0, zone, texts) shouldBe "vor 3 Tagen"
		relativeDay(t0.minusSeconds(10 * 86_400), t0, zone, texts) shouldBe "18.11.2026"
	}

	test("menu summary texts") {
		texts.movieSummary(192, 37) shouldBe "192 · 37 ungesehen"
		texts.movieSummary(5, 0) shouldBe "5 · alle gesehen"
		texts.showSummary(24) shouldBe "24 Serien"
		texts.fileSummary(86) shouldBe "86 Dateien"
	}

	test("empty server answers give empty lists, not errors") {
		continueLines(emptyList(), emptyList(), t0, zone, texts) shouldBe emptyList()
		latestLines(emptyList(), t0, zone, texts) shouldBe emptyList()
	}
})
