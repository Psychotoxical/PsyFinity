package org.jellyfin.playback.core.mediastream

import org.jellyfin.playback.core.queue.QueueEntry

/**
 * An entry that could not be started.
 *
 * @property unreachable The source did not answer. The entry stays the current one and is tried again on the next play request.
 * Otherwise the entry is not playable and has been skipped.
 */
data class MediaStreamFailure(val entry: QueueEntry, val unreachable: Boolean)
