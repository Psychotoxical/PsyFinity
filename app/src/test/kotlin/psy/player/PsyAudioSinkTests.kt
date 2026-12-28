package org.jellyfin.androidtv.psy.player

import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyAudioSinkTests : FunSpec({
	test("DTS-HD asks for less memory than the audio service of a Fire TV Cube refuses") {
		passthroughBufferSize(2_250_000, 20_000, C.ENCODING_DTS_HD) shouldBe DTS_HD_BUFFER_LIMIT
		passthroughBufferSize(700_000, 20_000, C.ENCODING_DTS_HD) shouldBe 700_000
	}

	test("the smallest size the output accepts wins over the limit, other formats keep theirs") {
		passthroughBufferSize(2_250_000, 1_500_000, C.ENCODING_DTS_HD) shouldBe 1_500_000
		passthroughBufferSize(2_250_000, 20_000, C.ENCODING_DOLBY_TRUEHD) shouldBe 2_250_000
	}

	test("plain DTS goes out as DTS-HD only where the output knows nothing else") {
		passthroughMime(MimeTypes.AUDIO_DTS) { it == MimeTypes.AUDIO_DTS_HD } shouldBe MimeTypes.AUDIO_DTS_HD
		passthroughMime(MimeTypes.AUDIO_DTS) { true } shouldBe MimeTypes.AUDIO_DTS
		passthroughMime(MimeTypes.AUDIO_DTS) { false } shouldBe null
	}

	test("other formats are never renamed") {
		passthroughMime(MimeTypes.AUDIO_TRUEHD) { it == MimeTypes.AUDIO_DTS_HD } shouldBe null
	}
})
