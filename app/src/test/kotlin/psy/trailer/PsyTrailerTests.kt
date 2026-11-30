package org.jellyfin.androidtv.psy.trailer

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyTrailerTests : FunSpec({
	test("the video id comes from every usual YouTube link") {
		youtubeId("https://www.youtube.com/watch?v=dQw4w9WgXcQ") shouldBe "dQw4w9WgXcQ"
		youtubeId("http://youtube.com/watch?feature=share&v=dQw4w9WgXcQ") shouldBe "dQw4w9WgXcQ"
		youtubeId("https://youtu.be/dQw4w9WgXcQ?t=5") shouldBe "dQw4w9WgXcQ"
		youtubeId("https://www.youtube.com/embed/dQw4w9WgXcQ") shouldBe "dQw4w9WgXcQ"
		youtubeId("https://m.youtube.com/shorts/dQw4w9WgXcQ") shouldBe "dQw4w9WgXcQ"
	}

	test("other links and broken ids give no video") {
		youtubeId("https://vimeo.com/123456") shouldBe null
		youtubeId("https://www.youtube.com/watch?v=short") shouldBe null
		youtubeId("not a link") shouldBe null
	}
})
