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

	/** One of the icon tiles above the menu: 0 = Aus, 1 = Einstellungen, 2 = Suche. */
	data class Tile(val index: Int) : PsyHomeFocus

	/** The entry "Wünsche" below the libraries (Seerr). */
	data object Wishes : PsyHomeFocus
}

const val PSY_HOME_TILE_COUNT = 3

/** Counters already loaded for the same libraries are kept, so a refresh does not ask the server again. */
fun mergeSummaries(menu: List<PsyMenuEntry>, cached: List<PsyMenuEntry>): List<PsyMenuEntry> {
	val byId = cached.associateBy { it.view.id }
	return menu.map { entry -> entry.copy(summary = byId[entry.view.id]?.summary ?: entry.summary) }
}

fun needsSummaryReload(menu: List<PsyMenuEntry>): Boolean = menu.any { it.summary == null }

private const val SUMMARY_MAX_AGE_MS = 5 * 60_000L

/** Counters older than five minutes are asked again in the background (a library scan changes them). */
fun summariesStale(loadedAtMs: Long?, nowMs: Long): Boolean = loadedAtMs == null || nowMs - loadedAtMs > SUMMARY_MAX_AGE_MS

/** The remembered focus if it still exists in [data], otherwise the first menu entry. */
/**
 * Focus after a (re)load. A line that is gone (e.g. removed from continue watching) hands the focus to the line
 * now at its place in [previous], or the one above when it was the last; an empty list falls back to the menu.
 */
fun restoreFocus(focus: PsyHomeFocus?, data: PsyHomeData, previous: PsyHomeData? = null): PsyHomeFocus {
	when (focus) {
		is PsyHomeFocus.Line -> {
			fun linesOf(d: PsyHomeData) = if (focus.list == PsyHomeList.CONTINUE) d.continueWatching else d.latest
			val lines = linesOf(data)
			if (lines.any { it.item.id == focus.itemId }) return focus
			val oldIndex = previous?.let { linesOf(it).indexOfFirst { line -> line.item.id == focus.itemId } } ?: -1
			if (oldIndex >= 0 && lines.isNotEmpty()) return PsyHomeFocus.Line(focus.list, lines[oldIndex.coerceAtMost(lines.size - 1)].item.id)
		}
		is PsyHomeFocus.Menu -> if (focus.index in data.menu.indices) return focus
		is PsyHomeFocus.Tile -> if (focus.index in 0 until PSY_HOME_TILE_COUNT) return focus
		// The screen falls back to the menu when the entry is not shown.
		PsyHomeFocus.Wishes -> return focus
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

	/**
	 * Focus to put back after the screen comes back from another one. Captured in [onResumed], before the
	 * kept view regains the Android focus and Compose focuses the first tile (which overwrites [focus]).
	 */
	var restoreTarget: PsyHomeFocus? = null
		private set

	private val _resumeTick = MutableStateFlow(0)
	val resumeTick: StateFlow<Int> = _resumeTick.asStateFlow()

	fun onResumed() {
		restoreTarget = focus
		_resumeTick.value += 1
	}

	/** The screen has put the focus back; later list changes follow the live [focus] again. */
	fun restoreHandled() {
		restoreTarget = null
	}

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
	 * Back on the home screen: from a list it returns to the menu,
	 * in the menu it asks whether to close the app. It never closes silently.
	 */
	fun onBack() {
		if (focus is PsyHomeFocus.Line) _menuFocusPending.value = true
		else _exitConfirm.value = true
	}

	fun dismissExitConfirm() {
		_exitConfirm.value = false
	}

	private var cachedMenu: List<PsyMenuEntry> = emptyList()

	/** The lists before the last reload: where a removed line stood. */
	var previousData: PsyHomeData? = null
		private set
	private var summariesLoadedAt: Long? = null

	/** Reloads the lists; the menu counters are asked again when [reloadSummaries], when some are missing or when they are stale. */
	fun refresh(reloadSummaries: Boolean = false) {
		job?.cancel()
		job = viewModelScope.launch {
			var next = loadHomeState(repo)
			if (next is PsyHomeState.Ready && !reloadSummaries) {
				next = next.copy(data = next.data.copy(menu = mergeSummaries(next.data.menu, cachedMenu)))
			}
			previousData = (_state.value as? PsyHomeState.Ready)?.data
			_state.value = next
			if (next is PsyHomeState.Ready && (reloadSummaries || needsSummaryReload(next.data.menu) || summariesStale(summariesLoadedAt, System.currentTimeMillis()))) {
				val menu = try {
					repo.loadSummaries(next.data.menu)
				} catch (error: CancellationException) {
					throw error
				} catch (error: Exception) {
					return@launch
				}
				cachedMenu = menu
				summariesLoadedAt = System.currentTimeMillis()
				val current = _state.value
				if (current is PsyHomeState.Ready) _state.value = current.copy(data = current.data.copy(menu = menu))
			}
		}
	}
}
