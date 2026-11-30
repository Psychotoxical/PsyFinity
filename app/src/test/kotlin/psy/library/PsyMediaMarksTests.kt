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

private fun v(codec: String, width: Int, height: Int, range: VideoRangeType = VideoRangeType.SDR) = MediaStream(
	type = MediaStreamType.VIDEO, codec = codec, width = width, height = height, videoRangeType = range,
	videoRange = if (range == VideoRangeType.SDR) VideoRange.SDR else VideoRange.HDR,
	isInterlaced = false, isDefault = true, isForced = false, isHearingImpaired = false, index = 0,
	isExternal = false, isTextSubtitleStream = false, supportsExternalStream = false,
)

private fun a(codec: String, channels: Int, language: String?, profile: String? = null, index: Int = 1) = MediaStream(
	type = MediaStreamType.AUDIO, codec = codec, channels = channels, language = language, profile = profile,
	videoRange = VideoRange.UNKNOWN, videoRangeType = VideoRangeType.UNKNOWN,
	isInterlaced = false, isDefault = index == 1, isForced = false, isHearingImpaired = false, index = index,
	isExternal = false, isTextSubtitleStream = false, supportsExternalStream = false,
)

private fun item(vararg streams: MediaStream) =
	BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE, runTimeTicks = 72_000_000_000L, mediaStreams = streams.toList())

class PsyMediaMarksTests : FunSpec({
	test("4K Dolby Vision TrueHD Atmos: one mark each, no runtime, the languages last") {
		mediaMarks(item(v("hevc", 3840, 2160, VideoRangeType.DOVI_WITH_HDR10), a("truehd", 8, "eng", "Dolby TrueHD + Dolby Atmos"), a("ac3", 6, "ger", index = 2))) shouldBe listOf(
			PsyMark(PsyMarkKind.RESOLUTION, "4K", true, "res_4k"),
			PsyMark(PsyMarkKind.HDR, "Dolby Vision", true, "hdr_dolby_vision"),
			PsyMark(PsyMarkKind.VIDEO, "HEVC", false, "video_hevc"),
			PsyMark(PsyMarkKind.AUDIO, "TrueHD", true, "audio_truehd"),
			PsyMark(PsyMarkKind.OBJECT_AUDIO, "Atmos", true, "audio_atmos"),
			PsyMark(PsyMarkKind.CHANNELS, "7.1", false, "channels_7_1"),
			PsyMark(PsyMarkKind.LANGUAGES, "EN · DE", false, null),
		)
	}

	test("DTS:X replaces the codec mark, DTS-HD MA and HDR10+ have their own") {
		mediaMarks(item(v("hevc", 3840, 2160, VideoRangeType.HDR10_PLUS), a("dts", 8, null, "DTS-HD MA + DTS:X"))).map { it.drawable } shouldBe
			listOf("res_4k", "hdr_hdr10_plus", "video_hevc", "audio_dtsx", "channels_7_1")
		mediaMarks(item(v("h264", 1920, 1080), a("dts", 6, null, "DTS-HD MA"))).map { it.drawable } shouldBe
			listOf("res_1080", "video_h264", "audio_dts_hd_ma", "channels_5_1")
	}

	test("formats without a wordmark keep their text") {
		mediaMarks(item(v("prores", 1280, 720), a("alac", 3, null))) shouldBe listOf(
			PsyMark(PsyMarkKind.RESOLUTION, "720p", false, "res_720"),
			PsyMark(PsyMarkKind.VIDEO, "PRORES", false, null),
			PsyMark(PsyMarkKind.AUDIO, "ALAC", false, null),
			PsyMark(PsyMarkKind.CHANNELS, "3.0", false, null),
		)
	}

	test("an item without streams has no marks") {
		mediaMarks(BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MOVIE)) shouldBe emptyList()
	}
})
