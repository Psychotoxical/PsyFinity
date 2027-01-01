package org.jellyfin.playback.core.mediastream

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.playback.core.plugin.PlayerService
import org.jellyfin.playback.core.queue.Queue
import org.jellyfin.playback.core.queue.QueueEntry
import org.jellyfin.playback.core.queue.queue
import org.jellyfin.playback.core.timedevent.TimedEvent
import org.jellyfin.playback.core.timedevent.addTimedEvent
import org.jellyfin.playback.core.timedevent.timedEvents
import timber.log.Timber
import kotlin.time.Duration

internal class MediaStreamService(
	private val mediaStreamResolvers: Collection<MediaStreamResolver>,
	private val preloadDuration: Duration,
) : PlayerService() {
	private companion object {
		private const val TIMED_EVENT_PRELOAD = "MediaStreamServicePreloadNext"
	}

	override suspend fun onInitialize() {
		coroutineScope.launch(Dispatchers.Main) {
			// The request for an entry is cancelled when another entry becomes the current one
			manager.queue.entry.collectLatest { entry ->
				Timber.d("Queue entry changed to $entry")

				if (entry == null) {
					manager.backend.stop()
				} else {
					entry.ensurePreloadTimedEvent()
					// Keep the entry when the source did not answer and try again when the user asks to play
					while (!playEntry(entry)) state.playRequests.first()
				}
			}
		}
	}

	/** @throws MediaStreamUnreachableException when no resolver has a stream and at least one of them got no answer */
	@Suppress("TooGenericExceptionCaught")
	private suspend fun QueueEntry.ensureMediaStream(): Boolean {
		if (mediaStream != null) return true

		var unreachable: MediaStreamUnreachableException? = null
		for (resolver in mediaStreamResolvers) {
			try {
				mediaStream = withContext(Dispatchers.IO) { resolver.getStream(this@ensureMediaStream) } ?: continue
				return true
			} catch (error: CancellationException) {
				throw error
			} catch (error: MediaStreamUnreachableException) {
				unreachable = error
			} catch (error: Exception) {
				Timber.e(error, "Media stream resolver failed for $this")
			}
		}

		if (unreachable != null) throw unreachable
		return false
	}

	private fun QueueEntry.ensurePreloadTimedEvent() {
		if (preloadDuration <= Duration.ZERO) return

		val hasEvent = timedEvents?.any { it.key == TIMED_EVENT_PRELOAD } == true
		if (hasEvent) return

		addTimedEvent(
			TimedEvent.Block(
				key = TIMED_EVENT_PRELOAD,
				start = -preloadDuration,
				end = Duration.INFINITE,
				onActivate = { preloadNextEntry() }
			)
		)
	}

	/** @return false when the source did not answer and the entry should be tried again */
	private suspend fun playEntry(entry: QueueEntry): Boolean {
		val backend = manager.backend
		val hasMediaStream = try {
			entry.ensureMediaStream()
		} catch (error: MediaStreamUnreachableException) {
			if (manager.queue.entry.value !== entry) return true

			Timber.w(error, "No answer for entry $entry")
			backend.stop()
			manager.mutableStreamFailures.tryEmit(MediaStreamFailure(entry, unreachable = true))
			return false
		}

		// The answer can arrive right before the change of the entry is noticed
		if (manager.queue.entry.value !== entry) return true

		if (hasMediaStream) {
			backend.playItem(entry)
		} else {
			Timber.e("Unable to resolve stream for entry $entry")

			manager.mutableStreamFailures.tryEmit(MediaStreamFailure(entry, unreachable = false))
			if (manager.queue.peekNext() != null) {
				manager.queue.next(usePlaybackOrder = true, useRepeatMode = false)
			} else {
				// Same as the end of the queue, entries added later start right away
				manager.queue.setIndex(Queue.INDEX_NONE, true)
			}
		}

		return true
	}

	private fun preloadNextEntry() = coroutineScope.launch(Dispatchers.Main) {
		// Peek into the next item to preload
		val nextItem = manager.queue.peekNext() ?: return@launch

		// Preload media stream information
		val hasMediaStream = try {
			nextItem.ensureMediaStream()
		} catch (error: MediaStreamUnreachableException) {
			Timber.w(error, "No answer while preloading entry $nextItem")
			false
		}

		if (hasMediaStream) {
			// Preload media in backend
			manager.backend.prepareItem(nextItem)
		}
	}
}
