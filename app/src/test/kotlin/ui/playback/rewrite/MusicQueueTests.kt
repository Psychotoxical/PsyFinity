package org.jellyfin.androidtv.ui.playback.rewrite

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.jellyfin.playback.core.PlaybackManager
import org.jellyfin.playback.core.PlayerState
import org.jellyfin.playback.core.model.PlayState
import org.jellyfin.playback.core.model.PlaybackOrder
import org.jellyfin.playback.core.queue.Queue
import org.jellyfin.playback.core.queue.QueueEntry
import org.jellyfin.playback.core.queue.queue
import org.jellyfin.playback.core.queue.supplier.QueueSupplier
import org.jellyfin.sdk.model.api.BaseItemDto

class MusicQueueTests : FunSpec({
	beforeTest { mockkStatic("org.jellyfin.playback.core.queue.QueueServiceKt") }
	afterTest { unmockkStatic("org.jellyfin.playback.core.queue.QueueServiceKt") }

	class Setup(current: QueueEntry?) {
		val suppliers = mutableListOf<QueueSupplier>()
		val state = mockk<PlayerState>(relaxed = true) {
			every { playState } returns MutableStateFlow(PlayState.PAUSED)
			every { playbackOrder } returns MutableStateFlow(PlaybackOrder.DEFAULT)
		}
		val musicQueue = mockk<Queue>(relaxed = true) {
			every { entry } returns MutableStateFlow(current)
			every { addSupplier(any(), any()) } answers { suppliers += firstArg<QueueSupplier>() }
			every { getSuppliers() } answers { suppliers.toList() }
			every { clear() } answers { suppliers.clear() }
		}
		val playback = mockk<PlaybackManager> {
			every { this@mockk.queue } returns musicQueue
			every { this@mockk.state } returns this@Setup.state
		}
		val manager = RewriteMediaManager(mockk(), playback) { CoroutineScope(Dispatchers.Unconfined) }

		fun queued() = suppliers.flatMap { (it as RewriteMediaManager.BaseItemQueueSupplier).items }
	}

	fun items(amount: Int) = List(amount) { mockk<BaseItemDto>() }

	test("adding to the queue leaves paused music paused and starts an empty queue") {
		val paused = Setup(mockk())
		paused.manager.addToAudioQueue(items(1))
		verify(exactly = 0) { paused.state.play() }

		val empty = Setup(null)
		empty.manager.addToAudioQueue(items(1))
		verify(exactly = 1) { empty.state.play() }
	}

	test("the rest of a list is added behind the loaded part") {
		val setup = Setup(mockk())
		val loaded = items(3)
		val rest = items(4)
		setup.manager.playNow(mockk(), loaded, 1, false) { rest }
		setup.queued() shouldContainExactly loaded + rest
	}

	test("an album started in the middle is queued as a whole and begins with the chosen title") {
		val setup = Setup(null)
		val album = items(12)
		setup.manager.playNow(mockk(), album, 4, false, null)
		setup.queued() shouldContainExactly album
		verify(exactly = 1) { setup.musicQueue.addSupplier(any(), 4) }
	}

	test("the rest of a list is dropped when something else plays or the music was stopped") {
		val setup = Setup(mockk())
		val late = CompletableDeferred<List<BaseItemDto>>()
		setup.manager.playNow(mockk(), items(3), 0, false) { late.await() }
		val other = items(2)
		setup.manager.playNow(mockk(), other, 0, false, null)
		late.complete(items(4))
		setup.queued() shouldContainExactly other

		val stopped = CompletableDeferred<List<BaseItemDto>>()
		setup.manager.playNow(mockk(), items(3), 0, false) { stopped.await() }
		setup.musicQueue.clear()
		stopped.complete(items(4))
		setup.queued() shouldContainExactly emptyList()
	}
})
