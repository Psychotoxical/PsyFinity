package org.jellyfin.androidtv.psy.trailer

import androidx.compose.ui.input.key.Key
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaUrl
import java.util.UUID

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

	test("all YouTube trailers of an item in order, without doubles, so a refused one can give way to the next") {
		val item = BaseItemDto(
			id = UUID.randomUUID(),
			type = BaseItemKind.MOVIE,
			remoteTrailers = listOf(
				MediaUrl(url = "https://www.youtube.com/watch?v=aaaaaaaaaaa"),
				MediaUrl(url = "https://vimeo.com/1"),
				MediaUrl(url = "https://youtu.be/bbbbbbbbbbb"),
				MediaUrl(url = "https://youtu.be/aaaaaaaaaaa"),
			),
		)
		youtubeTrailerIds(item) shouldBe listOf("aaaaaaaaaaa", "bbbbbbbbbbb")
	}

	test("YouTube's error codes become a short reason") {
		trailerRefusal(150) shouldBe PsyTrailerRefusal.EMBEDDING
		trailerRefusal(101) shouldBe PsyTrailerRefusal.EMBEDDING
		trailerRefusal(153) shouldBe PsyTrailerRefusal.EMBEDDING
		trailerRefusal(100) shouldBe PsyTrailerRefusal.GONE
		trailerRefusal(5) shouldBe PsyTrailerRefusal.OTHER
	}

	test("play and pause do what they say, only the combined key switches") {
		trailerCommand(Key.MediaPlay) shouldBe "psyPlay()"
		trailerCommand(Key.MediaPause) shouldBe "psyPause()"
		trailerCommand(Key.MediaPlayPause) shouldBe "psyToggle()"
		trailerCommand(Key.DirectionUp) shouldBe null
		val page = trailerPage("abcdefghijk", "https://example.org")
		listOf("psyPlay()", "psyPause()", "psyToggle()").forEach { page.contains("function $it") shouldBe true }
	}
})
