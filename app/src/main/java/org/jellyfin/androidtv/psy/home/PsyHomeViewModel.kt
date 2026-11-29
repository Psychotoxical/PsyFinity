package org.jellyfin.androidtv.psy.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID

sealed interface PsyHomeState {
	data object Loading : PsyHomeState
	data class Ready(val data: PsyHomeData) : PsyHomeState
	data class Failed(val menu: List<PsyMenuEntry>) : PsyHomeState
}

enum class PsyHomeList { CONTINUE, LATEST }

/** Where the focus was, so it can come back after opening details or playback. */
sealed interface PsyHomeFocus {
	data class Menu(val index: Int) : PsyHomeFocus
	data class Line(val list: PsyHomeList, val itemId: UUID) : PsyHomeFocus
}

/** The remembered focus if it still exists in [data], otherwise the first menu entry. */
fun restoreFocus(focus: PsyHomeFocus?, data: PsyHomeData): PsyHomeFocus {
	when (focus) {
		is PsyHomeFocus.Line -> {
			val lines = if (focus.list == PsyHomeList.CONTINUE) data.continueWatching else data.latest
			if (lines.any { it.item.id == focus.itemId }) return focus
		}
		is PsyHomeFocus.Menu -> if (focus.index in data.menu.indices) return focus
		null -> Unit
	}
	return PsyHomeFocus.Menu(0)
}

/** Loads the home screen; on failure keeps whatever part of the menu could still be loaded. */
suspend fun loadHomeState(repo: PsyHomeRepository): PsyHomeState = try {
	PsyHomeState.Ready(repo.load())
} catch (error: CancellationException) {
	throw error
} catch (error: Exception) {
	Timber.w(error, "Failed to load home screen")
	val menu = try {
		repo.loadMenuOnly()
	} catch (menuError: CancellationException) {
		throw menuError
	} catch (menuError: Exception) {
		emptyList()
	}
	PsyHomeState.Failed(menu)
}

class PsyHomeViewModel(
	private val repo: PsyHomeRepository,
) : ViewModel() {
	private val _state = MutableStateFlow<PsyHomeState>(PsyHomeState.Loading)
	val state: StateFlow<PsyHomeState> = _state.asStateFlow()

	private var job: Job? = null

	/** Last focused element, kept while the fragment sits on the back stack. */
	var focus: PsyHomeFocus? = null

	private val _menuFocusPending = MutableStateFlow(false)

	/** True after Back in a list until the screen has moved the focus to the menu (one-shot). */
	val menuFocusPending: StateFlow<Boolean> = _menuFocusPending.asStateFlow()

	fun menuFocusHandled() {
		_menuFocusPending.value = false
	}

	private val _exitConfirm = MutableStateFlow(false)

	/** True while the "PsyFinity beenden?" question is shown. */
	val exitConfirm: StateFlow<Boolean> = _exitConfirm.asStateFlow()

	/**
	 * Back on the home screen (Frank 29.11.2026): from a list it returns to the menu,
	 * in the menu it asks whether to close the app. It never closes silently.
	 */
	fun onBack() {
		if (focus is PsyHomeFocus.Line) _menuFocusPending.value = true
		else _exitConfirm.value = true
	}

	fun dismissExitConfirm() {
		_exitConfirm.value = false
	}

	fun refresh() {
		job?.cancel()
		job = viewModelScope.launch {
			val next = loadHomeState(repo)
			_state.value = next
			if (next is PsyHomeState.Ready) {
				val menu = runCatching { repo.loadSummaries(next.data.menu) }.getOrNull() ?: return@launch
				val current = _state.value
				if (current is PsyHomeState.Ready) _state.value = current.copy(data = current.data.copy(menu = menu))
			}
		}
	}
}
