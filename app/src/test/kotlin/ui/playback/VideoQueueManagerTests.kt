package org.jellyfin.androidtv.ui.playback

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.sdk.model.api.BaseItemDto
import java.util.UUID

private fun video(series: UUID? = null) = mockk<BaseItemDto> {
	every { id } returns UUID.randomUUID()
	every { seriesId } returns series
}

private fun VideoQueueManager.start(vararg items: BaseItemDto) {
	setCurrentVideoQueue(items.toList())
	setCurrentMediaPosition(0)
}

private fun VideoQueueManager.languages() = lastPlayedAudio to lastPlayedSubtitles

private val VideoQueueManager.lastPlayedAudio get() = getLastPlayedAudioLanguageIsoCode()
private val VideoQueueManager.lastPlayedSubtitles get() = getLastPlayedSubtitleLanguageIsoCode()

class VideoQueueManagerTests : FunSpec({
	test("Languages picked for a film do not carry over to the next film") {
		val manager = VideoQueueManager()
		val film = video()
		manager.start(film)
		manager.setLastPlayedAudioLanguageIsoCode("eng")
		manager.setLastPlayedSubtitleLanguageIsoCode("ger")
		manager.languages() shouldBe ("eng" to "ger")

		manager.start(video())
		manager.languages() shouldBe (null to null)

		manager.start(film)
		manager.languages() shouldBe ("eng" to "ger")
	}

	test("Languages picked for an episode stay for the series, in the queue and in a new one") {
		val manager = VideoQueueManager()
		val series = UUID.randomUUID()
		manager.start(video(series), video(series), video(UUID.randomUUID()))
		manager.setLastPlayedAudioLanguageIsoCode("eng")

		manager.setCurrentMediaPosition(1)
		manager.lastPlayedAudio shouldBe "eng"
		manager.setCurrentMediaPosition(2)
		manager.lastPlayedAudio shouldBe null

		manager.start(video(series))
		manager.lastPlayedAudio shouldBe "eng"
	}

	test("A pick for another film replaces both languages") {
		val manager = VideoQueueManager()
		manager.start(video())
		manager.setLastPlayedSubtitleLanguageIsoCode("")
		manager.start(video())
		manager.setLastPlayedAudioLanguageIsoCode("eng")
		manager.languages() shouldBe ("eng" to null)
	}
})
