package org.jellyfin.androidtv.psy.player

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.playback.core.model.PlaybackOrder
import org.jellyfin.playback.core.model.RepeatMode
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.NameGuidPair
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

class PsyNowPlayingTests : FunSpec({
	fun track(name: String = "Lied A") = BaseItemDto(
		id = UUID.randomUUID(),
		type = BaseItemKind.AUDIO,
		name = name,
		artists = listOf("Band A"),
		album = "Album A",
		productionYear = 1994,
		runTimeTicks = 245 * 10_000_000L,
	)

	test("the info below the cover: title, artist, album with year") {
		nowPlayingInfo(track()) shouldBe PsyNowPlayingInfo("Lied A", "Band A", "Album A · 1994")
		nowPlayingInfo(track().copy(artists = null, albumArtist = "Band B", productionYear = null)) shouldBe PsyNowPlayingInfo("Lied A", "Band B", "Album A")
	}

	test("the fullscreen player shows year and genre below the artist, and who comes next") {
		fullscreenMeta(track().copy(genres = listOf("Rock", "Pop"))) shouldBe "1994 · Rock"
		fullscreenMeta(track().copy(productionYear = null)) shouldBe null
		nextText(PsyQueueLine("Lied B", "Band A", "4:05")) shouldBe "Band A – Lied B"
		nextText(PsyQueueLine("Lied B", null, null)) shouldBe "Lied B"
	}

	test("queue lines: title, artist and length") {
		queueLine(track("Lied B")) shouldBe PsyQueueLine("Lied B", "Band A", "4:05")
	}

	test("shuffle and repeat light up when active") {
		shuffleOn(PlaybackOrder.DEFAULT) shouldBe false
		shuffleOn(PlaybackOrder.SHUFFLE) shouldBe true
		repeatOn(RepeatMode.NONE) shouldBe false
		repeatOn(RepeatMode.REPEAT_ENTRY_INFINITE) shouldBe true
	}

	test("the middle shows lyrics when wanted and there, otherwise the artist image, otherwise the text") {
		middleContent(showLyrics = true, hasLyrics = true, hasArtistImage = true) shouldBe PsyMiddle.LYRICS
		middleContent(showLyrics = false, hasLyrics = true, hasArtistImage = true) shouldBe PsyMiddle.ARTIST_IMAGE
		middleContent(showLyrics = true, hasLyrics = false, hasArtistImage = true) shouldBe PsyMiddle.ARTIST_IMAGE
		middleContent(showLyrics = false, hasLyrics = true, hasArtistImage = false) shouldBe PsyMiddle.LYRICS
		middleContent(showLyrics = true, hasLyrics = false, hasArtistImage = false) shouldBe PsyMiddle.TEXT
	}

	test("the artist of a track: album artist first, then the first artist") {
		val band = UUID.randomUUID()
		val guest = UUID.randomUUID()
		artistIdOf(track().copy(albumArtists = listOf(NameGuidPair(id = band, name = "Band A")), artistItems = listOf(NameGuidPair(id = guest, name = "Gast A")))) shouldBe band
		artistIdOf(track().copy(artistItems = listOf(NameGuidPair(id = guest, name = "Gast A")))) shouldBe guest
		artistIdOf(track()) shouldBe null
	}

	test("time line: played and total, under an hour without hours") {
		timeText(65.seconds) shouldBe "1:05"
		timeText(3725.seconds) shouldBe "1:02:05"
	}
})
