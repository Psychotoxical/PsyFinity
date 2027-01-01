package org.jellyfin.playback.jellyfin.mediastream

import org.jellyfin.playback.core.element.ElementKey
import org.jellyfin.playback.core.element.element
import org.jellyfin.playback.core.queue.QueueEntry
import org.jellyfin.sdk.model.api.MediaSourceInfo

private val mediaSourceKey = ElementKey<MediaSourceInfo>("MediaSourceInfo")

/**
 * Get or set the [MediaSourceInfo] the stream of this [QueueEntry] was made from.
 */
var QueueEntry.mediaSource by element(mediaSourceKey)
