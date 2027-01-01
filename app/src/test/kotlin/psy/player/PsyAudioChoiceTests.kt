package org.jellyfin.androidtv.psy.player

import androidx.media3.common.MimeTypes
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType

private fun track(index: Int, codec: String, profile: String? = null, language: String? = "eng") =
	PsyAudioCandidate(index = index, codec = codec, profile = profile, language = language)

class PsyAudioChoiceTests : FunSpec({
	test("Jellyfin codecs map to the bitstream format the output has to take") {
		bitstreamMime("truehd", null) shouldBe MimeTypes.AUDIO_TRUEHD
		bitstreamMime("eac3", "Dolby Digital Plus + Dolby Atmos") shouldBe MimeTypes.AUDIO_E_AC3_JOC
		bitstreamMime("eac3", null) shouldBe MimeTypes.AUDIO_E_AC3
		bitstreamMime("ac3", null) shouldBe MimeTypes.AUDIO_AC3
		bitstreamMime("dts", "DTS-HD MA") shouldBe MimeTypes.AUDIO_DTS_HD
		bitstreamMime("dts", "DTS:X") shouldBe MimeTypes.AUDIO_DTS_HD
		bitstreamMime("dts", null) shouldBe MimeTypes.AUDIO_DTS
		bitstreamMime("aac", null) shouldBe null
		bitstreamMime("flac", null) shouldBe null
	}

	val atmosFilm = listOf(
		track(1, "truehd", "Dolby TrueHD + Dolby Atmos"),
		track(2, "eac3", "Dolby Digital Plus + Dolby Atmos"),
		track(3, "ac3"),
		track(4, "truehd", language = "ger"),
		track(5, "ac3", language = "ger"),
	)

	test("the default track stays when the output takes it") {
		preferredAudioIndex(atmosFilm, defaultIndex = 1) { true } shouldBe null
	}

	test("no TrueHD at the output: the Atmos track in E-AC3 of the same language") {
		preferredAudioIndex(atmosFilm, defaultIndex = 1) { it != MimeTypes.AUDIO_TRUEHD } shouldBe 2
	}

	test("no TrueHD at the output, but DTS-HD next to it: the DTS-HD track") {
		val film = listOf(track(1, "dts", "DTS-HD MA"), track(2, "truehd"), track(3, "ac3"))
		preferredAudioIndex(film, defaultIndex = 2) { it != MimeTypes.AUDIO_TRUEHD } shouldBe 1
	}

	test("only plain Dolby Digital at the output: the AC3 track of the same language") {
		preferredAudioIndex(atmosFilm, defaultIndex = 1) { it == MimeTypes.AUDIO_AC3 } shouldBe 3
		preferredAudioIndex(atmosFilm, defaultIndex = 4) { it == MimeTypes.AUDIO_AC3 } shouldBe 5
	}

	test("nothing passes through: the default stays and the app decodes it") {
		preferredAudioIndex(atmosFilm, defaultIndex = 1) { false } shouldBe null
	}

	test("another language is never picked") {
		val film = listOf(track(1, "truehd", language = "ger"), track(2, "eac3", language = "eng"))
		preferredAudioIndex(film, defaultIndex = 1) { it != MimeTypes.AUDIO_TRUEHD } shouldBe null
	}

	test("a commentary or audio description never replaces the film sound, nor the other way round") {
		val film = listOf(track(1, "truehd"), track(2, "ac3").copy(kind = trackKind("Director's Commentary")), track(3, "ac3").copy(kind = trackKind("Hörfilm")))
		preferredAudioIndex(film, defaultIndex = 1) { it == MimeTypes.AUDIO_AC3 } shouldBe null
		preferredAudioIndex(film + track(4, "ac3"), defaultIndex = 1) { it == MimeTypes.AUDIO_AC3 } shouldBe 4
		preferredAudioIndex(listOf(track(1, "truehd").copy(kind = PsyTrackKind.COMMENTARY), track(2, "ac3")), defaultIndex = 1) { it == MimeTypes.AUDIO_AC3 } shouldBe null
	}

	test("tracks without a language are not taken for the same language") {
		val film = listOf(track(1, "truehd", language = null), track(2, "ac3", language = null))
		preferredAudioIndex(film, defaultIndex = 1) { it == MimeTypes.AUDIO_AC3 } shouldBe null
	}

	test("a default that is decoded anyway (AAC, FLAC) stays") {
		val film = listOf(track(1, "aac"), track(2, "ac3"))
		preferredAudioIndex(film, defaultIndex = 1) { true } shouldBe null
	}

	test("without a default the first audio track counts as default") {
		preferredAudioIndex(atmosFilm, defaultIndex = null) { it != MimeTypes.AUDIO_TRUEHD } shouldBe 2
	}

	test("the remembered language picks its first track, and nothing while the streams are unknown") {
		fun stream(number: Int, code: String, kind: MediaStreamType) = mockk<MediaStream> {
			every { index } returns number
			every { language } returns code
			every { type } returns kind
		}
		val source = mockk<MediaSourceInfo> {
			every { mediaStreams } returns listOf(
				stream(1, "ger", MediaStreamType.SUBTITLE), stream(3, "eng", MediaStreamType.AUDIO), stream(5, "ger", MediaStreamType.AUDIO),
			)
		}
		audioIndexForLanguage(source, "ger") shouldBe 5
		audioIndexForLanguage(source, "fre") shouldBe null
		audioIndexForLanguage(source, null) shouldBe null
		audioIndexForLanguage(null, "ger") shouldBe null
		audioIndexForLanguage(mockk { every { mediaStreams } returns null }, "ger") shouldBe null
	}
})
