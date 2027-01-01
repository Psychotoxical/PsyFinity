package org.jellyfin.androidtv.ui

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.StillWatchingBehavior
import org.jellyfin.androidtv.ui.playback.PlaybackControllerContainer
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind

class StillWatchingTests : FunSpec({
	test("an episode in which the remote was used does not count as unattended") {
		val preferences = mockk<UserPreferences> {
			every { this@mockk[UserPreferences.screensaverInAppEnabled] } returns false
			every { this@mockk[UserPreferences.stillWatchingBehavior] } returns StillWatchingBehavior.SHORT
		}
		val container = PlaybackControllerContainer().apply {
			playbackController = mockk { every { duration } returns 65 * 60_000L }
		}
		val tracker = InteractionTrackerViewModel(preferences, container)
		tracker.notifyStart(mockk<BaseItemDto> { every { type } returns BaseItemKind.EPISODE })

		tracker.notifyInteraction(canCancel = true, userInitiated = true)
		tracker.onEpisodeWatched()
		tracker.getShowStillWatching() shouldBe false

		tracker.onEpisodeWatched()
		tracker.getShowStillWatching() shouldBe true
	}
})
