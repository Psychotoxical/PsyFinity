package org.jellyfin.androidtv.ui.playback.rewrite

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.flow.MutableStateFlow
import org.jellyfin.playback.core.PlaybackManager
import org.jellyfin.playback.core.queue.Queue
import org.jellyfin.playback.core.queue.QueueEntry
import org.jellyfin.playback.core.queue.queue

class MusicHistoryTests : FunSpec({
	test("a jump in the queue can be undone with previous") {
		mockkStatic("org.jellyfin.playback.core.queue.QueueServiceKt")
		try {
			val entry = mockk<QueueEntry>()
			var played: QueueEntry? = null
			val queue = mockk<Queue> {
				every { entryIndex } returns MutableStateFlow(4)
				every { indexOf(entry) } returns 7
				coEvery { setIndex(any(), any()) } returns entry
				coEvery { peekPrevious() } answers { played }
			}
			val playback = mockk<PlaybackManager> { every { this@mockk.queue } returns queue }
			val manager = RewriteMediaManager(mockk(), playback)

			manager.playFrom(entry) shouldBe true
			coVerify { queue.setIndex(7, true) }

			manager.hasPrevAudioItem() shouldBe false
			played = entry
			manager.hasPrevAudioItem() shouldBe true
		} finally {
			unmockkStatic("org.jellyfin.playback.core.queue.QueueServiceKt")
		}
	}
})
