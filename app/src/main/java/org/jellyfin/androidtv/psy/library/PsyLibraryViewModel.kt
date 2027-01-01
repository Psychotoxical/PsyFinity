package org.jellyfin.androidtv.psy.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.util.LoadedPage
import org.jellyfin.androidtv.util.MUSIC_QUEUE_LIMIT
import org.jellyfin.androidtv.util.loadPages
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.SortOrder
import timber.log.Timber

sealed interface PsyLibraryState {
	data object Loading : PsyLibraryState
	/** [received] counts the lines the server has sent, including skipped ones; the next page starts there. */
	data class Ready(val lines: List<PsyLibraryLine>, val total: Int, val received: Int = lines.size) : PsyLibraryState
	data object Empty : PsyLibraryState
	data object Failed : PsyLibraryState
}

val PsyLibraryState.Ready.hasMore: Boolean get() = received < total

/** An empty page ends the list, whatever its total says. */
fun PsyLibraryState.Ready.plus(page: PsyLibraryPage) = PsyLibraryState.Ready(
	lines = appendLines(lines, page.lines),
	total = page.total,
	received = if (page.lines.isEmpty()) page.total else received + page.lines.size,
)

suspend fun loadFirstPage(
	repo: PsyLibraryRepository,
	level: PsyLibraryLevel,
	sort: PsyLibrarySort,
	filter: PsyLibraryFilter,
	order: SortOrder = sort.order,
	limit: Int = PSY_LIBRARY_PAGE_SIZE,
): PsyLibraryState = try {
	val page = repo.page(level, sort, filter, 0, order, limit)
	if (page.lines.isEmpty()) PsyLibraryState.Empty else PsyLibraryState.Ready(page.lines, page.total)
} catch (error: CancellationException) {
	throw error
} catch (error: Exception) {
	Timber.w(error, "Failed to load library list")
	PsyLibraryState.Failed
}

private const val DETAILS_DEBOUNCE_MS = 150L
private const val FAST_LOAD_SIZE = 300

/**
 * Where the list scrolls before the focus goes back to line [index]: nowhere when the line is on screen already
 * (a quiet reload after Back must not move the list), otherwise so that the line sits a few rows from the top.
 */
fun restoreScrollTarget(index: Int, visible: IntRange): Int? =
	if (index in visible) null else (index - 5).coerceAtLeast(0)

enum class PsyEmptyAction { RETRY, OPTIONS }

/** What an empty or failed list offers instead of lines; the side menu must stay reachable (a filter can empty the list). */
fun emptyActions(state: PsyLibraryState): List<PsyEmptyAction> = when (state) {
	PsyLibraryState.Empty -> listOf(PsyEmptyAction.OPTIONS)
	PsyLibraryState.Failed -> listOf(PsyEmptyAction.RETRY, PsyEmptyAction.OPTIONS)
	else -> emptyList()
}

/** Coming back from playback or details: reload, so ticks, progress and the played filter are current. */
fun shouldReloadOnReturn(state: PsyLibraryState): Boolean = state !is PsyLibraryState.Loading

class PsyLibraryViewModel(
	private val repo: PsyLibraryRepository,
) : ViewModel() {
	private val _state = MutableStateFlow<PsyLibraryState>(PsyLibraryState.Loading)
	val state: StateFlow<PsyLibraryState> = _state.asStateFlow()

	private val _focusedDetails = MutableStateFlow<BaseItemDto?>(null)

	/** Full item of the focused line (media streams for the flags), loaded shortly after the focus settles. */
	val focusedDetails: StateFlow<BaseItemDto?> = _focusedDetails.asStateFlow()

	/** Index of the focused line, kept while the screen is on the back stack. */
	var focusedIndex: Int = 0
		private set

	/**
	 * Line to focus after the screen comes back; captured on resume, before Android puts its initial focus
	 * on the first line. Null once the screen has used it, then the live [focusedIndex] counts.
	 */
	private var restoreTarget: Int? = 0

	fun restoreIndex(): Int = restoreTarget ?: focusedIndex

	/** The line still waiting to get the focus back, or null when the live focus counts. */
	fun pendingRestore(): Int? = restoreTarget

	fun restoreHandled() {
		restoreTarget = null
	}

	private val _resumeTick = MutableStateFlow(0)
	val resumeTick: StateFlow<Int> = _resumeTick.asStateFlow()

	/** After a context menu change: reload and keep the focus on the same line. */
	fun reloadKeepingFocus() {
		restoreTarget = focusedIndex
		reload(silent = true)
	}

	fun onResumed() {
		restoreTarget = focusedIndex
		_resumeTick.value += 1
	}

	/** The fragment is shown again (back from details, playback or a deeper level). */
	fun onReturned() {
		onResumed()
		if (level != null && shouldReloadOnReturn(_state.value)) reload(silent = true)
	}

	private val saver = PsySerialSaver(viewModelScope)

	var level: PsyLibraryLevel? = null
		private set

	private val _person = MutableStateFlow<BaseItemDto?>(null)

	/** The person of an actor page (name, birth, biography, photo). */
	val person: StateFlow<BaseItemDto?> = _person.asStateFlow()
	var sort: PsyLibrarySort = PsyLibrarySort.TITLE
		private set
	var filter: PsyLibraryFilter = PsyLibraryFilter()
		private set

	private var loadJob: Job? = null
	private var moreJob: Job? = null
	private var detailsJob: Job? = null

	var order: SortOrder = PsyLibrarySort.TITLE.order
		private set

	private val _view = MutableStateFlow(PsyLibraryView.LIST)

	/** Estuary view of this library, stored with its other options. */
	val view: StateFlow<PsyLibraryView> = _view.asStateFlow()

	/** Side menu "Ansicht": switch and store; the focused line stays. */
	fun setView(view: PsyLibraryView) {
		val level = level ?: return
		_view.value = view
		restoreTarget = focusedIndex
		_resumeTick.value += 1
		saveOptions(level)
	}

	private fun saveOptions(level: PsyLibraryLevel) {
		val options = PsyLibraryRepository.StoredOptions(sort, order, filter, _view.value)
		saver.submit {
			try {
				repo.saveOptions(level, options)
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Failed to save library options")
			}
		}
	}

	/** Loads the stored options of the library, then the first page. Runs once per level. */
	fun start(level: PsyLibraryLevel) {
		if (this.level == level && _state.value !is PsyLibraryState.Failed) return
		this.level = level
		if (level is PsyLibraryLevel.Person) viewModelScope.launch {
			try {
				_person.value = repo.item(level.person)
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Failed to load person")
			}
		}
		loadJob?.cancel()
		loadJob = viewModelScope.launch {
			try {
				val stored = repo.loadOptions(level)
				sort = stored.sort
				order = stored.order
				filter = stored.filter
				_view.value = stored.view
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Failed to load library options")
			}
			_state.value = loadFirstPage(repo, level, sort, filter, order)
		}
	}

	/** Side menu change: store it for the library and reload from the first line. */
	fun setOptions(sort: PsyLibrarySort, order: SortOrder, filter: PsyLibraryFilter) {
		val level = level ?: return
		this.sort = sort
		this.order = order
		this.filter = filter
		focusedIndex = 0
		restoreTarget = 0
		saveOptions(level)
		reload()
	}

	/**
	 * Loads the list again from the first line, far enough to include the line that gets the focus back.
	 * [silent] keeps the old lines on screen until the new ones arrive (no flicker, focus stays in the list).
	 */
	fun reload(silent: Boolean = false) {
		val level = level ?: return
		loadJob?.cancel()
		moreJob?.cancel()
		loadJob = viewModelScope.launch {
			if (!silent) _state.value = PsyLibraryState.Loading
			_state.value = loadFirstPage(repo, level, sort, filter, order, pageLimitFor(restoreIndex()))
			_resumeTick.value += 1
		}
	}

	fun focus(index: Int) {
		focusedIndex = index
		val current = _state.value as? PsyLibraryState.Ready ?: return
		current.lines.getOrNull(index)?.let(::loadDetails)
		if (current.hasMore && shouldLoadMore(index, current.lines.size) && moreJob?.isActive != true) loadMore(current)
	}

	/** Loads a larger part in advance while the list is scrolled fast, so it does not have to wait at every page. */
	fun loadAhead(index: Int) {
		val current = _state.value as? PsyLibraryState.Ready ?: return
		if (current.hasMore && index >= current.lines.size - FAST_LOAD_SIZE && moreJob?.isActive != true) {
			loadMore(current, FAST_LOAD_SIZE)
		}
	}

	private fun loadMore(current: PsyLibraryState.Ready, limit: Int = PSY_LIBRARY_PAGE_SIZE) {
		val level = level ?: return
		moreJob = viewModelScope.launch {
			try {
				val page = repo.page(level, sort, filter, current.received, order, limit)
				val latest = _state.value as? PsyLibraryState.Ready ?: return@launch
				_state.value = latest.plus(page)
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Failed to load more lines")
			}
		}
	}

	/** Loads the tracks after the ones in the list, for the music queue; null when the list is complete. */
	fun remainingTracks(): (suspend () -> List<BaseItemDto>)? {
		val level = level ?: return null
		val current = _state.value as? PsyLibraryState.Ready ?: return null
		if (!current.hasMore) return null
		val (sort, filter, order) = Triple(sort, filter, order)

		return {
			loadPages(startIndex = current.received, limit = MUSIC_QUEUE_LIMIT) { startIndex, limit ->
				val page = repo.page(level, sort, filter, startIndex, order, limit)
				LoadedPage(page.lines, page.total)
			}.filter { it.kind == PsyLineKind.TRACK }.map { it.item }
		}
	}

	/** The letter of every line in the whole list, loaded or not; null when that fails. */
	suspend fun loadLetters(): List<Char>? {
		val level = level ?: return null
		return try {
			repo.sortNames(level, sort, filter, order).map(::letterOf)
		} catch (error: CancellationException) {
			throw error
		} catch (error: Exception) {
			Timber.w(error, "Failed to load the letters")
			null
		}
	}

	/** Loads the list up to line [index] and a page beyond, for a jump past the loaded lines. False when that fails. */
	suspend fun loadUpTo(index: Int): Boolean {
		val level = level ?: return false
		moreJob?.cancelAndJoin()
		val current = _state.value as? PsyLibraryState.Ready ?: return false
		if (index < current.lines.size) return true
		return try {
			val page = repo.page(level, sort, filter, current.received, order, pageLimitFor(index - current.lines.size))
			val latest = _state.value as? PsyLibraryState.Ready ?: return false
			val extended = latest.plus(page)
			_state.value = extended
			index < extended.lines.size
		} catch (error: CancellationException) {
			throw error
		} catch (error: Exception) {
			Timber.w(error, "Failed to load up to line %d", index)
			false
		}
	}

	private fun loadDetails(line: PsyLibraryLine) {
		detailsJob?.cancel()
		_focusedDetails.value = null
		detailsJob = viewModelScope.launch {
			delay(DETAILS_DEBOUNCE_MS)
			try {
				_focusedDetails.value = repo.details(line.item)
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Failed to load details")
			}
		}
	}
}
