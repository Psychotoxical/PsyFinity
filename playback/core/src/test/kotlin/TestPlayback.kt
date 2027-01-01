package org.jellyfin.playback.core

import io.mockk.every
import io.mockk.mockk
import org.jellyfin.playback.core.backend.PlayerBackend
import org.jellyfin.playback.core.backend.PlayerBackendEventListener
import org.jellyfin.playback.core.mediastream.MediaConversionMethod
import org.jellyfin.playback.core.mediastream.MediaStreamResolver
import org.jellyfin.playback.core.mediastream.MediaStreamService
import org.jellyfin.playback.core.mediastream.PlayableMediaStream
import org.jellyfin.playback.core.queue.QueueEntry
import org.jellyfin.playback.core.queue.QueueService
import org.jellyfin.playback.core.queue.supplier.QueueSupplier
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Real queue and stream service on a backend that only writes down what it is told to play. */
class TestPlayback(resolve: (suspend (QueueEntry) -> PlayableMediaStream?)? = null) {
	lateinit var events: PlayerBackendEventListener
	val played = CopyOnWriteArrayList<QueueEntry>()

	private val backend = mockk<PlayerBackend>(relaxed = true) {
		every { setListener(any()) } answers { firstArg<PlayerBackendEventListener?>()?.let { events = it } }
		every { playItem(any()) } answers { played += firstArg<QueueEntry>() }
	}

	private val resolver = object : MediaStreamResolver {
		override suspend fun getStream(queueEntry: QueueEntry) = resolve?.invoke(queueEntry)
	}

	val queue = QueueService()
	val manager = PlaybackManager(
		backend = backend,
		services = listOfNotNull(queue, if (resolve != null) MediaStreamService(listOf(resolver), Duration.ZERO) else null).toMutableList(),
		options = PlaybackManagerOptions(NoOpPlayerVolumeState(), { 10.seconds }, { 10.seconds }),
	)
}

fun streamOf(entry: QueueEntry) = PlayableMediaStream(
	identifier = "",
	conversionMethod = MediaConversionMethod.None,
	container = mockk(),
	tracks = emptyList(),
	queueEntry = entry,
	url = "",
)

class ListSupplier(private val entries: List<QueueEntry>) : QueueSupplier {
	override val size get() = entries.size
	override suspend fun getItem(index: Int) = entries.getOrNull(index)
}

fun entries(amount: Int) = List(amount) { QueueEntry() }
