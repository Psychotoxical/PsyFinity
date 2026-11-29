package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.VideoRange
import org.jellyfin.sdk.model.api.VideoRangeType
import java.util.UUID

private const val TICKS_PER_MINUTE = 600_000_000L

private fun video(codec: String, width: Int, height: Int, range: VideoRangeType = VideoRangeType.SDR, interlaced: Boolean = false) = MediaStream(
	type = MediaStreamType.VIDEO, codec = codec, width = width, height = height, videoRangeType = range,
	videoRange = if (range == VideoRangeType.SDR) VideoRange.SDR else VideoRange.HDR,
	isInterlaced = interlaced, isDefault = true, isForced = false, isHearingImpaired = false, index = 0,
	isExternal = false, isTextSubtitleStream = false, supportsExternalStream = false,
)

private fun audio(codec: String, channels: Int, language: String?, profile: String? = null, isDefault: Boolean = false, index: Int = 1) = MediaStream(
	type = MediaStreamType.AUDIO, codec = codec, channels = channels, language = language, profile = profile,
	videoRange = VideoRange.UNKNOWN, videoRangeType = VideoRangeType.UNKNOWN,
	isInterlaced = false, isDefault = isDefault, isForced = false, isHearingImpaired = false, index = index,
	isExternal = false, isTextSubtitleStream = false, supportsExternalStream = false,
)

private fun movie(runtimeMin: Long, vararg streams: MediaStream) =
	BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE, runTimeTicks = runtimeMin * TICKS_PER_MINUTE, mediaStreams = streams.toList())

class PsyMediaFlagsTests : FunSpec({
	test("4K Dolby Vision with DTS-HD MA") {
		mediaFlags(
			movie(118, video("hevc", 3840, 2160, VideoRangeType.DOVI_WITH_HDR10), audio("dts", 8, "ger", "DTS-HD MA", isDefault = true), audio("ac3", 6, "eng", index = 2)),
			PsyLineKind.MOVIE,
		) shouldBe listOf(
			PsyMediaFlag("118 min", false),
			PsyMediaFlag("2160p", true),
			PsyMediaFlag("Dolby Vision", true),
			PsyMediaFlag("HEVC", false),
			PsyMediaFlag("DTS-HD MA 7.1", true),
			PsyMediaFlag("DE · EN", false),
		)
	}

	test("1080p SDR with EAC3 Atmos") {
		mediaFlags(movie(51, video("h264", 1920, 1080), audio("eac3", 6, "ger", "Dolby Digital Plus + Dolby Atmos")), PsyLineKind.EPISODE) shouldBe listOf(
			PsyMediaFlag("51 min", false),
			PsyMediaFlag("1080p", false),
			PsyMediaFlag("H.264", false),
			PsyMediaFlag("EAC3 Atmos 5.1", false),
			PsyMediaFlag("DE", false),
		)
	}

	test("old TV recording as a file") {
		val item = movie(112, video("mpeg2video", 720, 576, interlaced = true), audio("mp2", 2, "ger")).copy(runTimeTicks = (112 * 60 + 40) * 10_000_000L)
		mediaFlags(item, PsyLineKind.FILE) shouldBe listOf(
			PsyMediaFlag("1:52:40", false),
			PsyMediaFlag("576i", false),
			PsyMediaFlag("MPEG-2", false),
			PsyMediaFlag("MP2 2.0", false),
			PsyMediaFlag("DE", false),
		)
	}

	test("TrueHD Atmos and lossless highlight") {
		audioFlag(audio("truehd", 8, "eng", "Dolby TrueHD + Dolby Atmos")) shouldBe PsyMediaFlag("TrueHD Atmos 7.1", true)
		audioFlag(audio("flac", 2, "eng")) shouldBe PsyMediaFlag("FLAC 2.0", true)
		audioFlag(audio("dts", 6, "eng")) shouldBe PsyMediaFlag("DTS 5.1", false)
		audioFlag(audio("aac", 1, "eng")) shouldBe PsyMediaFlag("AAC 1.0", false)
	}

	test("languages without duplicates, at most three") {
		languagesFlag(listOf(audio("ac3", 6, "ger"), audio("aac", 2, "ger"), audio("ac3", 6, "eng"), audio("ac3", 6, "fre"), audio("ac3", 6, "spa"))) shouldBe PsyMediaFlag("DE · EN · FR", false)
		languagesFlag(listOf(audio("ac3", 6, null))) shouldBe null
	}

	test("no media streams gives only the runtime") {
		mediaFlags(movie(90), PsyLineKind.MOVIE) shouldBe listOf(PsyMediaFlag("90 min", false))
		mediaFlags(BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE), PsyLineKind.MOVIE) shouldBe emptyList()
	}

	test("left panel of a file names its subfolder") {
		val file = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.VIDEO, name = "Band - Live", path = "/media/Konzerte/Festival 2003/Band - Live.mkv")
		leftPanel(file, PsyLibraryLevel.Files(UUID.randomUUID()), libraryRoot = "/media/Konzerte").origin shouldBe "aus: Festival 2003"
		val top = file.copy(path = "/media/Konzerte/Band - Live.mkv")
		leftPanel(top, PsyLibraryLevel.Files(UUID.randomUUID()), libraryRoot = "/media/Konzerte").origin shouldBe null
	}

	test("left panel shows only the first of several ratings") {
		val movie = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE, name = "Film C", officialRating = "DE:FSK 18 / DE:FSK-18 / DE:18")
		leftPanel(movie, PsyLibraryLevel.Movies(UUID.randomUUID()), libraryRoot = null).meta shouldBe listOf("DE:FSK 18")
	}

	test("collection without overview lists its movies") {
		collectionOverview(null, listOf("Film A" to 2025, "Film B" to null)) shouldBe "Film A (2025)\nFilm B"
		collectionOverview("Eigener Text", listOf("Film A" to 2025)) shouldBe "Eigener Text"
	}

	test("left panel of a movie") {
		val movie = BaseItemDto(
			id = UUID.randomUUID(), type = BaseItemKind.MOVIE, name = "Film A", taglines = listOf("Manche Nächte enden nie."),
			productionYear = 2016, runTimeTicks = 118 * TICKS_PER_MINUTE, officialRating = "FSK-12", communityRating = 7.4f, overview = "Text",
		)
		leftPanel(movie, PsyLibraryLevel.Movies(UUID.randomUUID()), libraryRoot = null).let {
			it.title shouldBe "Film A"
			it.tagline shouldBe "Manche Nächte enden nie."
			it.meta shouldBe listOf("2016", "118 min", "FSK-12", "★ 7,4")
			it.body shouldBe "Text"
		}
	}
})
