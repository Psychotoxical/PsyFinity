package org.jellyfin.androidtv.psy.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.jellyfin.androidtv.ui.search.SearchRepository
import org.jellyfin.sdk.model.api.BaseItemDto

sealed interface PsySearchState {
	/** Fewer than two characters typed: nothing is asked. */
	data object Idle : PsySearchState
	data object Loading : PsySearchState
	data class Ready(val rows: List<PsySearchRow>) : PsySearchState
	data object Empty : PsySearchState
	data object Failed : PsySearchState
}

class PsySearchViewModel(private val repo: SearchRepository) : ViewModel() {
	private val _term = MutableStateFlow("")
	val term: StateFlow<String> = _term.asStateFlow()

	private val _state = MutableStateFlow<PsySearchState>(PsySearchState.Idle)
	val state: StateFlow<PsySearchState> = _state.asStateFlow()

	/** Index of the focused row, kept while a hit is open. */
	var focusedRow: Int = -1

	/** Started with a term from outside (Google TV search): the first hit gets the focus, the keyboard stays shut. */
	var focusFirstHit: Boolean = false

	private val _resumeTick = MutableStateFlow(0)

	/** Counts the returns from a hit, so the screen puts the focus back (the view is kept meanwhile). */
	val resumeTick: StateFlow<Int> = _resumeTick.asStateFlow()

	fun onReturned() {
		_resumeTick.value += 1
	}

	private val latest = PsyLatest(viewModelScope)

	fun setTerm(value: String) {
		if (value == _term.value) return
		_term.value = value
		focusedRow = -1
		if (!searchReady(value)) {
			latest.cancel()
			_state.value = PsySearchState.Idle
			return
		}
		latest.submit {
			_state.value = PsySearchState.Loading
			_state.value = search(value.trim())
		}
	}

	private suspend fun search(term: String): PsySearchState = coroutineScope {
		val answers = PsySearchGroup.entries.map { group -> async { group to repo.search(term, group.kinds) } }.awaitAll().toMap()
		when (val outcome = searchOutcome(answers)) {
			is PsySearchOutcome.Hits -> PsySearchState.Ready(outcome.rows)
			PsySearchOutcome.Empty -> PsySearchState.Empty
			PsySearchOutcome.Failed -> PsySearchState.Failed
		}
	}
}
