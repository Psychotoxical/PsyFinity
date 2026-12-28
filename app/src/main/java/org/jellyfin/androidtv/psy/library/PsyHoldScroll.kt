package org.jellyfin.androidtv.psy.library

/** How many lines one key repeat moves after the key was held for [heldMs]; grids show several titles per line and need less. */
fun holdStep(heldMs: Long, columns: Int): Int = when {
	heldMs < 1_000 -> 1
	heldMs < 2_000 -> 2
	heldMs < 3_500 -> if (columns > 1) 2 else 4
	else -> if (columns > 1) 3 else 8
}

/**
 * Where a held key leads from [index]: [step] lines on in direction [direction] (1 or -1), in the same column.
 * Near the end it goes as far as the [loaded] entries reach; the same index means there is nothing further.
 */
fun holdTarget(index: Int, direction: Int, step: Int, columns: Int, loaded: Int): Int {
	val room = if (direction > 0) (loaded - 1 - index) / columns else index / columns
	return index + direction * minOf(step, room) * columns
}
