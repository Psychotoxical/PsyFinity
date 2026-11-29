package org.jellyfin.androidtv.psy.library

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Runs server writes one after another and keeps only the latest one that is still waiting:
 * cycling the sort quickly sends a single display preferences update, never several in parallel
 * (the server cannot handle parallel display preference writes).
 */
class PsySerialSaver(
	private val scope: CoroutineScope,
	private val debounceMs: Long = 400,
) {
	private val mutex = Mutex()
	private var waiting: Job? = null

	fun submit(block: suspend () -> Unit) {
		// Only a save that is still waiting is replaced; one that already talks to the server finishes.
		waiting?.cancel()
		val job = scope.launch(start = CoroutineStart.LAZY) {
			delay(debounceMs)
			if (waiting === coroutineContext[Job]) waiting = null
			mutex.withLock { block() }
		}
		waiting = job
		job.start()
	}
}
