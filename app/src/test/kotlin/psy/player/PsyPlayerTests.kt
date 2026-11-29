package org.jellyfin.androidtv.psy.player

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.VideoRange
import org.jellyfin.sdk.model.api.VideoRangeType

private fun stream(
	type: MediaStreamType, index: Int, codec: String, language: String? = null, channels: Int? = null,
	isDefault: Boolean = false, isForced: Boolean = false, hearingImpaired: Boolean = false, title: String? = null, profile: String? = null,
) = MediaStream(
	type = type, index = index, codec = codec, language = language, channels = channels, title = title, profile = profile,
	isDefault = isDefault, isForced = isForced, isHearingImpaired = hearingImpaired,
	videoRange = VideoRange.UNKNOWN, videoRangeType = VideoRangeType.UNKNOWN, isInterlaced = false,
	isExternal = false, isTextSubtitleStream = type == MediaStreamType.SUBTITLE, supportsExternalStream = false,
)

class PsyPlayerTests : FunSpec({
	test("defaults: highest bitrate and libass on") {
		UserPreferences.maxBitrate.defaultValue shouldBe "200"
		UserPreferences.assDirectPlay.defaultValue shouldBe true
	}

	test("long plots scroll by themselves unless switched off in the settings") {
		UserPreferences.plotAutoScroll.defaultValue shouldBe true
	}

	test("audio track line with language, tags, codec and channels") {
		trackLine(stream(MediaStreamType.AUDIO, 1, "dts", "ger", 8, isDefault = true, profile = "DTS-HD MA")) shouldBe
			PsyTrackLine("Deutsch", listOf("Standard"), "DTS-HD MA 7.1")
		trackLine(stream(MediaStreamType.AUDIO, 2, "ac3", "eng", 2, title = "Director's Commentary")) shouldBe
			PsyTrackLine("Englisch", listOf("Kommentar"), "AC3 2.0")
		trackLine(stream(MediaStreamType.AUDIO, 3, "eac3", "ger", 6, title = "Hörfilm")) shouldBe
			PsyTrackLine("Deutsch", listOf("Hörfilm"), "EAC3 5.1")
	}

	test("subtitle line with forced and hearing impaired") {
		trackLine(stream(MediaStreamType.SUBTITLE, 4, "subrip", "ger", isForced = true)) shouldBe PsyTrackLine("Deutsch", listOf("Erzwungen"), "SRT")
		trackLine(stream(MediaStreamType.SUBTITLE, 5, "pgssub", "eng", hearingImpaired = true)) shouldBe PsyTrackLine("Englisch", listOf("Hörgeschädigt"), "PGS")
	}

	test("a track without language still says something") {
		trackLine(stream(MediaStreamType.AUDIO, 7, "aac", channels = 2)) shouldBe PsyTrackLine("Spur 7", emptyList(), "AAC 2.0")
	}

	test("audio route text") {
		audioRoute(PsyAudioDevice.BLUETOOTH, passthrough = false) shouldBe "Bluetooth · dekodiert"
		audioRoute(PsyAudioDevice.HDMI_EARC, passthrough = true) shouldBe "eARC · durchgereicht"
		audioRoute(PsyAudioDevice.HDMI, passthrough = true) shouldBe "HDMI · durchgereicht"
		audioRoute(PsyAudioDevice.SPEAKER, passthrough = false) shouldBe "Lautsprecher · dekodiert"
	}

	test("only HDMI, ARC, eARC and USB pass a bitstream through; Bluetooth and the speaker decode") {
		passthroughOn(PsyAudioDevice.HDMI_EARC, formatSupported = true) shouldBe true
		passthroughOn(PsyAudioDevice.HDMI, formatSupported = true) shouldBe true
		passthroughOn(PsyAudioDevice.SPEAKER, formatSupported = true) shouldBe false
		passthroughOn(PsyAudioDevice.BLUETOOTH, formatSupported = true) shouldBe false
		passthroughOn(PsyAudioDevice.HDMI, formatSupported = false) shouldBe false
	}

	test("a new stream is needed only when passthrough audio can no longer pass through") {
		needsNewStream(passthroughBefore = true, passthroughNow = false) shouldBe true
		needsNewStream(passthroughBefore = true, passthroughNow = true) shouldBe false
		needsNewStream(passthroughBefore = false, passthroughNow = true) shouldBe false
		needsNewStream(passthroughBefore = false, passthroughNow = false) shouldBe false
	}
})
