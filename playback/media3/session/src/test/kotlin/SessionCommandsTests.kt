package org.jellyfin.playback.media3.session

import androidx.media3.common.Player
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.jellyfin.playback.core.model.RepeatMode
import org.jellyfin.playback.core.queue.QueueEntry

class SessionCommandsTests : FunSpec({
	test("the skip keys follow what would really play") {
		skipCommands(previous = null, next = null) shouldBe emptyList()
		skipCommands(previous = QueueEntry(), next = null) shouldContainExactlyInAnyOrder
			listOf(Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
		skipCommands(previous = null, next = QueueEntry()) shouldContainExactlyInAnyOrder
			listOf(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
	}

	test("repeating one title is not mixed up with repeating all") {
		RepeatMode.NONE.toSessionRepeatMode() shouldBe Player.REPEAT_MODE_OFF
		RepeatMode.REPEAT_ENTRY_INFINITE.toSessionRepeatMode() shouldBe Player.REPEAT_MODE_ONE
		repeatModeFromSession(Player.REPEAT_MODE_ONE) shouldBe RepeatMode.REPEAT_ENTRY_INFINITE
		repeatModeFromSession(Player.REPEAT_MODE_ALL) shouldBe RepeatMode.NONE
	}
})
