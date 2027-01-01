package org.jellyfin.playback.core

import io.kotest.assertions.nondeterministic.eventually
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jellyfin.playback.core.mediastream.MediaStreamFailure
import org.jellyfin.playback.core.mediastream.MediaStreamUnreachableException
import org.jellyfin.playback.core.queue.QueueEntry
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class MediaStreamServiceTests : FunSpec({
	beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
	afterTest { Dispatchers.resetMain() }

	suspend fun TestPlayback.collectFailures(block: suspend (List<MediaStreamFailure>) -> Unit) {
		val failures = CopyOnWriteArrayList<MediaStreamFailure>()
		val scope = CoroutineScope(Dispatchers.Unconfined)
		manager.streamFailures.onEach { failures += it }.launchIn(scope)
		try {
			block(failures)
		} finally {
			scope.cancel()
		}
	}

	test("a title skipped while it loads does not start, whether its answer comes or fails") {
		for (fails in listOf(false, true)) {
			val titles = entries(3)
			val asked = CompletableDeferred<Unit>()
			val answer = CompletableDeferred<Unit>()
			val playback = TestPlayback { entry ->
				if (entry === titles[0]) {
					asked.complete(Unit)
					answer.await()
					if (fails) error("file is gone")
				}
				streamOf(entry)
			}

			playback.queue.addSupplier(ListSupplier(titles))
			asked.await()
			playback.queue.next()
			answer.complete(Unit)

			eventually(2.seconds) { playback.played shouldContainExactly listOf(titles[1]) }
			delay(200.milliseconds)
			playback.played shouldContainExactly listOf(titles[1])
			playback.queue.entry.value shouldBe titles[1]
		}
	}

	test("a title that cannot be played is skipped with a message") {
		val titles = entries(2)
		val playback = TestPlayback { entry -> if (entry === titles[0]) error("file is gone") else streamOf(entry) }
		playback.collectFailures { failures ->
			playback.queue.addSupplier(ListSupplier(titles))
			eventually(2.seconds) { playback.played shouldContainExactly listOf(titles[1]) }
			failures shouldContainExactly listOf(MediaStreamFailure(titles[0], unreachable = false))
		}
	}

	test("without an answer the queue stays where it is and play tries again") {
		var online = false
		val titles = entries(3)
		val playback = TestPlayback { entry: QueueEntry ->
			if (!online) throw MediaStreamUnreachableException(IOException("offline"))
			streamOf(entry)
		}
		playback.collectFailures { failures ->
			playback.queue.addSupplier(ListSupplier(titles))
			eventually(2.seconds) { failures shouldContainExactly listOf(MediaStreamFailure(titles[0], unreachable = true)) }
			delay(200.milliseconds)
			playback.queue.entry.value shouldBe titles[0]

			online = true
			playback.manager.state.unpause()
			eventually(2.seconds) { playback.played shouldContainExactly listOf(titles[0]) }
		}
	}
})
