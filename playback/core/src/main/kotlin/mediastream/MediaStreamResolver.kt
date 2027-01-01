package org.jellyfin.playback.core.mediastream

import org.jellyfin.playback.core.queue.QueueEntry

/** The source of a media stream did not answer. This says nothing about the entry itself. */
class MediaStreamUnreachableException(cause: Throwable) : Exception(cause)

/**
 * Determine the media stream for a given queue item.
 */
interface MediaStreamResolver {
	/**
	 * @return [PlayableMediaStream] or null if no stream can be determined by this resolver
	 * @throws MediaStreamUnreachableException if the source did not answer, so the entry may be playable later
	 */
	suspend fun getStream(
		queueEntry: QueueEntry,
	): PlayableMediaStream?
}
