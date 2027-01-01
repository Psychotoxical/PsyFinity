package org.jellyfin.androidtv.psy.player

/** Back within this time after a chapter began goes to the chapter before it instead of to its start. */
private const val CHAPTER_RESTART_MS = 5_000L

/** A longer gap between two key repeats does not count in full, so a stalled remote causes no leap. */
private const val MAX_REPEAT_GAP_MS = 1_000L

private const val SLOWEST_SPEED = 30L

/** Seconds of video per second of holding the key; short videos end at a lower speed so they stay controllable. */
fun holdSpeed(heldMs: Long, durationMs: Long): Long {
	val speed = when {
		heldMs < 1_000 -> SLOWEST_SPEED
		heldMs < 2_000 -> 120L
		heldMs < 3_500 -> 300L
		else -> 600L
	}
	// Crossing the whole video takes at least ten seconds.
	return speed.coerceAtMost((durationMs / 10_000).coerceAtLeast(SLOWEST_SPEED))
}

/** Collects key presses into one position to seek to. Times and positions are in milliseconds. */
class PsyScrubber(private val forwardMs: Long, private val backMs: Long) {
	/** Where playback goes when the search ends; null while nothing is being searched. */
	var target: Long? = null
		private set

	/** Whether the key is held down, as opposed to pressed shortly. */
	var held = false
		private set

	private var direction = 1
	private var pressedAt = 0L
	private var lastTime = 0L
	private var max = 0L

	fun press(direction: Int, time: Long, position: Long, max: Long): Long {
		this.direction = direction
		this.max = max
		pressedAt = time
		lastTime = time
		held = false
		return moveTo((target ?: position) + if (direction > 0) forwardMs else -backMs)
	}

	fun hold(time: Long): Long? {
		val from = target ?: return null
		val gap = (time - lastTime).coerceIn(0, MAX_REPEAT_GAP_MS)
		val speed = holdSpeed(lastTime - pressedAt, max)
		held = true
		lastTime = time
		return moveTo(from + direction * gap * speed)
	}

	/** Moves the search to a fixed position, e.g. the start of a chapter. */
	fun jump(position: Long, max: Long): Long {
		this.max = max
		held = false
		return moveTo(position)
	}

	/** Ends the search and returns where it led. */
	fun take(): Long? = target.also {
		target = null
		held = false
	}

	private fun moveTo(position: Long): Long = position.coerceIn(0, max.coerceAtLeast(0)).also { target = it }
}

/** Start of the next ([direction] 1) or previous (-1) chapter seen from [position]; null when there is none. */
fun chapterTarget(starts: List<Long>, position: Long, direction: Int): Long? =
	if (direction > 0) starts.firstOrNull { it > position }
	else starts.lastOrNull { it <= position - CHAPTER_RESTART_MS } ?: starts.firstOrNull()

/** Lets one stream rebuild run at a time and remembers the last position asked for meanwhile. */
class PsySeekQueue {
	var running = false
		private set
	private var next = -1L

	/** Returns true when the rebuild for [position] may start now; otherwise it is kept for later. */
	fun start(position: Long): Boolean {
		if (running) {
			next = position
			return false
		}
		running = true
		return true
	}

	/** Ends the running rebuild and returns the position asked for meanwhile, or -1. */
	fun finish(): Long = next.also { reset() }

	fun reset() {
		running = false
		next = -1
	}
}
