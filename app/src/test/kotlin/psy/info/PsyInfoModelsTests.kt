package org.jellyfin.androidtv.psy.info

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.BaseItemPerson
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.NameGuidPair
import org.jellyfin.sdk.model.api.PersonKind
import org.jellyfin.sdk.model.api.UserItemDataDto
import org.jellyfin.sdk.model.api.VideoRange
import org.jellyfin.sdk.model.api.VideoRangeType
import java.time.LocalDateTime
import java.util.UUID

private const val MINUTE = 600_000_000L

private fun person(name: String, kind: PersonKind, role: String? = null) =
	BaseItemPerson(name = name, id = UUID.randomUUID(), role = role, type = kind)

private fun stream(type: MediaStreamType, index: Int, codec: String, language: String? = null, channels: Int? = null, isDefault: Boolean = false, height: Int? = null, title: String? = null) =
	MediaStream(
		type = type, index = index, codec = codec, language = language, channels = channels, isDefault = isDefault, height = height, title = title,
		videoRange = VideoRange.UNKNOWN, videoRangeType = VideoRangeType.UNKNOWN,
		isInterlaced = false, isForced = false, isHearingImpaired = false,
		isExternal = false, isTextSubtitleStream = type == MediaStreamType.SUBTITLE, supportsExternalStream = false,
	)

private fun movie(
	position: Long = 0,
	people: List<BaseItemPerson> = emptyList(),
	runtime: Long? = 118 * MINUTE,
	specials: Int? = null,
	streams: List<MediaStream>? = null,
): BaseItemDto {
	val id = UUID.randomUUID()
	return BaseItemDto(
		id = id, type = BaseItemKind.MOVIE, name = "Film A", productionYear = 2016,
		genres = listOf("Drama", "Mystery"), studios = listOf(NameGuidPair(name = "Studio A", id = UUID.randomUUID())),
		productionLocations = listOf("Land A"), communityRating = 7.4f, officialRating = "FSK-12",
		runTimeTicks = runtime, people = people, specialFeatureCount = specials, mediaStreams = streams,
		userData = UserItemDataDto(playbackPositionTicks = position, playCount = 0, isFavorite = false, played = false, key = "k", itemId = id),
	)
}

class PsyInfoModelsTests : FunSpec({
	val now = LocalDateTime.of(2026, 11, 29, 20, 15, 10)

	test("data rows in the order of the mockup") {
		val item = movie(people = listOf(person("Person A", PersonKind.DIRECTOR), person("Person B", PersonKind.WRITER), person("Person C", PersonKind.WRITER)))
		infoRows(item, now) shouldBe listOf(
			PsyInfoRow("Regie", "Person A"),
			PsyInfoRow("Drehbuch", "Person B, Person C"),
			PsyInfoRow("Bewertung", "★ 7,4 · FSK-12"),
			PsyInfoRow("Genre", "Drama, Mystery"),
			PsyInfoRow("Land", "Land A"),
			PsyInfoRow("Studio", "Studio A"),
			PsyInfoRow("Laufzeit", "118 min · endet um 22:13"),
		)
	}

	test("missing values leave their row out") {
		val item = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE, name = "Film A")
		infoRows(item, now) shouldBe emptyList()
	}

	test("a started movie ends counting from the remaining time") {
		val rows = infoRows(movie(position = 100 * MINUTE), now)
		rows.last() shouldBe PsyInfoRow("Laufzeit", "118 min · endet um 20:33")
	}

	test("an episode shows its series first and S01E02 in the title") {
		val episode = BaseItemDto(
			id = UUID.randomUUID(), type = BaseItemKind.EPISODE, name = "Folge A", seriesName = "Serie A",
			parentIndexNumber = 1, indexNumber = 2, seasonName = "Staffel 1",
		)
		infoRows(episode, now).first() shouldBe PsyInfoRow("Serie", "Serie A")
		infoTitle(episode) shouldBe "S01E02 · Folge A"
		infoSubtitle(episode) shouldBe "Serie A · Staffel 1"
		infoTitle(movie()) shouldBe "Film A"
		infoSubtitle(movie()) shouldBe "Drama · Mystery"
	}

	test("buttons: started movie resumes, extras and same director when there") {
		val item = movie(position = 46 * MINUTE, people = listOf(person("Person A", PersonKind.DIRECTOR)), specials = 3, streams = listOf(stream(MediaStreamType.VIDEO, 0, "h264")))
		infoButtons(item, hasTrailer = true) shouldBe listOf(
			PsyInfoButton.RESUME, PsyInfoButton.FROM_START, PsyInfoButton.TRAILER,
			PsyInfoButton.MEDIA_DETAILS, PsyInfoButton.EXTRAS, PsyInfoButton.SAME_DIRECTOR,
		)
	}

	test("buttons: collection and versions come last, only when there") {
		val twoVersions = movie().copy(mediaSources = listOf(mockk<MediaSourceInfo>(relaxed = true), mockk<MediaSourceInfo>(relaxed = true)))
		infoButtons(twoVersions, hasTrailer = false, hasCollection = true) shouldBe
			listOf(PsyInfoButton.PLAY, PsyInfoButton.COLLECTION, PsyInfoButton.VERSIONS)
		val oneVersion = movie().copy(mediaSources = listOf(mockk<MediaSourceInfo>(relaxed = true)))
		infoButtons(oneVersion, hasTrailer = false, hasCollection = false) shouldBe listOf(PsyInfoButton.PLAY)
	}

	test("buttons: a new movie without trailer, extras or director only plays") {
		infoButtons(movie(), hasTrailer = false) shouldBe listOf(PsyInfoButton.PLAY)
	}

	test("cast keeps actors and guest stars in server order") {
		val item = movie(people = listOf(
			person("Person A", PersonKind.DIRECTOR),
			person("Person B", PersonKind.ACTOR, "Rolle B"),
			person("Person C", PersonKind.GUEST_STAR, "Rolle C"),
			person("Person D", PersonKind.WRITER),
		))
		cast(item).map { it.name to it.role } shouldBe listOf("Person B" to "Rolle B", "Person C" to "Rolle C")
	}

	test("an episode without own actors borrows the cast of its series, keeps its director") {
		val episode = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.EPISODE, name = "Folge A", people = listOf(person("Person A", PersonKind.DIRECTOR)))
		val series = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.SERIES, name = "Serie A", people = listOf(person("Person B", PersonKind.ACTOR, "Rolle B")))
		val merged = withSeriesCast(episode, series)
		cast(merged).map { it.name } shouldBe listOf("Person B")
		infoRows(merged, now).first() shouldBe PsyInfoRow("Regie", "Person A")
		withSeriesCast(movie(people = listOf(person("Person C", PersonKind.ACTOR))), series) .people!!.map { it.name } shouldBe listOf("Person C")
	}

	test("resume starts at the saved point minus the preroll, never below zero") {
		resumeStartMs(positionTicks = 46 * MINUTE, prerollSeconds = 0) shouldBe 46 * 60_000
		resumeStartMs(positionTicks = 46 * MINUTE, prerollSeconds = 10) shouldBe 46 * 60_000 - 10_000
		resumeStartMs(positionTicks = 5 * 10_000_000L, prerollSeconds = 10) shouldBe 0
	}

	test("a long text is split into pieces the full-text dialog can scroll through") {
		val sentence = "Satz mit etwas Text darin. "
		val text = sentence.repeat(40).trim() + "\n\nZweiter Absatz."
		val pieces = textChunks(text, max = 300)
		pieces.all { it.length <= 300 } shouldBe true
		pieces.joinToString(" ").replace(" ", "") shouldBe text.replace("\n", "").replace(" ", "")
		pieces.last() shouldBe "Zweiter Absatz."
		textChunks("", max = 300) shouldBe emptyList()
	}

	test("auto scroll: nothing to do when the text fits, otherwise a slow constant speed") {
		autoScrollDurationMs(distancePx = 0, density = 2f) shouldBe 0
		// 120 dp at 8 dp per second
		autoScrollDurationMs(distancePx = 240, density = 2f) shouldBe 15_000
		// very short overflow still moves calmly, not in a jerk
		autoScrollDurationMs(distancePx = 4, density = 2f) shouldBe 2_500
		// time to read the start before the text moves
		AUTO_SCROLL_PAUSE_MS shouldBe 8_000L
	}

	test("media details list every stream by kind") {
		val item = movie(streams = listOf(
			stream(MediaStreamType.VIDEO, 0, "hevc", height = 2160),
			stream(MediaStreamType.AUDIO, 1, "truehd", language = "ger", channels = 8, isDefault = true),
			stream(MediaStreamType.AUDIO, 2, "ac3", language = "eng", channels = 6, title = "Kommentar"),
			stream(MediaStreamType.SUBTITLE, 3, "subrip", language = "ger"),
		))
		mediaDetailLines(item) shouldBe listOf(
			"Bild · 2160p · HEVC",
			"Ton · DE · TrueHD 7.1 · Standard",
			"Ton · EN · AC3 5.1 · Kommentar",
			"Untertitel · DE · SUBRIP",
		)
	}
})
