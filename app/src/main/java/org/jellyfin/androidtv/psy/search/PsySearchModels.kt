package org.jellyfin.androidtv.psy.search

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind

/** Result groups in the order they are shown. */
enum class PsySearchGroup(val label: String, val kinds: List<BaseItemKind>) {
	MOVIES("Filme", listOf(BaseItemKind.MOVIE)),
	SHOWS("Serien", listOf(BaseItemKind.SERIES)),
	EPISODES("Folgen", listOf(BaseItemKind.EPISODE)),
	PEOPLE("Personen", listOf(BaseItemKind.PERSON)),

	/** Concerts and other plain videos (upstream special case: video media that is no movie or episode). */
	VIDEOS("Konzerte", listOf(BaseItemKind.VIDEO)),
}

sealed interface PsySearchRow {
	data class Header(val label: String, val count: Int) : PsySearchRow
	data class Hit(val item: BaseItemDto, val group: PsySearchGroup) : PsySearchRow
}

/** One list: a header per group that has hits, then its hits. */
fun searchSections(results: Map<PsySearchGroup, List<BaseItemDto>>): List<PsySearchRow> = PsySearchGroup.entries.flatMap { group ->
	val hits = results[group].orEmpty()
	if (hits.isEmpty()) emptyList()
	else listOf(PsySearchRow.Header(group.label, hits.size)) + hits.map { PsySearchRow.Hit(it, group) }
}

sealed interface PsySearchOutcome {
	data class Hits(val rows: List<PsySearchRow>) : PsySearchOutcome
	data object Empty : PsySearchOutcome
	data object Failed : PsySearchOutcome
}

/** Hits are shown even when some groups failed; no hits and a failure means the server was not reachable. */
fun searchOutcome(answers: Map<PsySearchGroup, Result<List<BaseItemDto>>>): PsySearchOutcome {
	val rows = searchSections(answers.mapValues { it.value.getOrDefault(emptyList()) })
	return when {
		rows.isNotEmpty() -> PsySearchOutcome.Hits(rows)
		answers.values.any { it.isFailure } -> PsySearchOutcome.Failed
		else -> PsySearchOutcome.Empty
	}
}

fun searchReady(term: String): Boolean = term.trim().length >= 2

/** Runs only the latest submitted block, after a pause; a newer one cancels the older, also while it runs. */
class PsyLatest(private val scope: CoroutineScope, private val debounceMs: Long = 400) {
	private var job: Job? = null

	fun submit(block: suspend () -> Unit) {
		job?.cancel()
		job = scope.launch {
			delay(debounceMs)
			block()
		}
	}

	fun cancel() {
		job?.cancel()
	}
}
