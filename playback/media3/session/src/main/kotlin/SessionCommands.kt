package org.jellyfin.playback.media3.session

import androidx.media3.common.Player
import org.jellyfin.playback.core.model.RepeatMode
import org.jellyfin.playback.core.queue.QueueEntry

/** Skip commands to offer, based on what "previous" and "next" would really play (history and playback order included). */
internal fun skipCommands(previous: QueueEntry?, next: QueueEntry?): List<Int> = buildList {
	if (previous != null) {
		add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
		add(Player.COMMAND_SEEK_TO_PREVIOUS)
	}

	if (next != null) {
		add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
		add(Player.COMMAND_SEEK_TO_NEXT)
	}
}

@Player.RepeatMode
internal fun RepeatMode.toSessionRepeatMode(): Int = when (this) {
	RepeatMode.NONE -> Player.REPEAT_MODE_OFF
	RepeatMode.REPEAT_ENTRY_ONCE,
	RepeatMode.REPEAT_ENTRY_INFINITE -> Player.REPEAT_MODE_ONE
}

/** The queue can only repeat a single entry, so a request to repeat all of it is not carried out. */
internal fun repeatModeFromSession(@Player.RepeatMode repeatMode: Int): RepeatMode = when (repeatMode) {
	Player.REPEAT_MODE_ONE -> RepeatMode.REPEAT_ENTRY_INFINITE
	else -> RepeatMode.NONE
}
