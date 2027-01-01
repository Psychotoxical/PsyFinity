package org.jellyfin.playback.core

import io.kotest.assertions.nondeterministic.eventually
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jellyfin.playback.core.model.PlaybackOrder
import org.jellyfin.playback.core.model.RepeatMode
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class QueueTests : FunSpec({
	beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
	afterTest { Dispatchers.resetMain() }

	test("titles added after the end of the queue play instead of the old ones") {
		val playback = TestPlayback()
		// Lets the services subscribe to the player events
		delay(200.milliseconds)

		val old = entries(1)
		val added = entries(2)
		playback.queue.addSupplier(ListSupplier(old))
		eventually(2.seconds) { playback.queue.entry.value shouldBe old.single() }

		playback.events.onMediaStreamEnd(streamOf(old.single()), Duration.ZERO)
		eventually(2.seconds) { playback.queue.entry.value shouldBe null }

		playback.queue.addSupplier(ListSupplier(added))
		eventually(2.seconds) { playback.queue.entry.value shouldBe added.first() }
		playback.queue.estimatedSize shouldBe 2
	}

	test("a new queue does not take over the shuffle plan or the removed titles of the old one") {
		val playback = TestPlayback()
		playback.manager.state.setPlaybackOrder(PlaybackOrder.SHUFFLE)
		delay(200.milliseconds)

		repeat(20) {
			val long = entries(40)
			playback.queue.addSupplier(ListSupplier(long))
			eventually(2.seconds) { playback.queue.entry.value shouldBe long.first() }
			playback.queue.peekNext(30)
			playback.queue.removeEntry(long.last())
			playback.queue.clear()

			val short = entries(3)
			playback.queue.addSupplier(ListSupplier(short))
			eventually(2.seconds) { playback.queue.entry.value shouldBe short.first() }
			playback.queue.estimatedSize shouldBe 3
			playback.queue.peekNext(5) shouldContainExactlyInAnyOrder short.drop(1)
			playback.queue.clear()
		}
	}

	test("repeating a title does not fill the history") {
		val playback = TestPlayback()
		val titles = entries(3)
		playback.queue.addSupplier(ListSupplier(titles))
		eventually(2.seconds) { playback.queue.entry.value shouldBe titles.first() }

		playback.manager.state.setRepeatMode(RepeatMode.REPEAT_ENTRY_INFINITE)
		repeat(5) { playback.queue.next(useRepeatMode = true) }
		playback.queue.peekPrevious() shouldBe null

		playback.manager.state.setRepeatMode(RepeatMode.NONE)
		playback.queue.peekNext(5) shouldContainExactly titles.drop(1)
	}
})
