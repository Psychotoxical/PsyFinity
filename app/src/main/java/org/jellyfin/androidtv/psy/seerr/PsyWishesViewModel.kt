package org.jellyfin.androidtv.psy.seerr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.search.PsyLatest
import org.jellyfin.sdk.api.client.ApiClient
import timber.log.Timber

/** The areas of the wishes page; OPEN only for managers who switched approving on. */
enum class PsyWishArea { SEARCH, POPULAR, MINE, OPEN }

/** One line of the wishes list. */
data class PsyWishLine(
	val tmdbId: Int,
	val isTv: Boolean,
	val title: String,
	val year: String?,
	val overview: String?,
	val posterPath: String?,
	val rating: Double?,
	val state: PsyWishState,
	val jellyfinId: String?,
	/** Set on lines of MINE and OPEN. */
	val requestId: Int? = null,
	val requestedBy: String? = null,
	val seasons: List<Int> = emptyList(),
	val is4k: Boolean = false,
	/** Seerr's own id of the title, for "clear data". */
	val mediaId: Int? = null,
	/** False when Seerr could not say what the wish is about. */
	val hasDetails: Boolean = true,
)

sealed interface PsyWishesState {
	data object Idle : PsyWishesState
	data object Loading : PsyWishesState
	/** [total] counts the wishes whose details are not loaded yet, too. */
	data class Ready(val lines: List<PsyWishLine>, val total: Int = lines.size) : PsyWishesState
	data object Empty : PsyWishesState
	data class Failed(val message: String) : PsyWishesState
}

/** Lines of MINE and OPEN loaded at once (one call each), and how close to the end the focus loads more. */
private const val WISH_PAGE = 40
private const val WISH_PAGE_AHEAD = 10

private fun lineOf(hit: PsySeerrHit) = PsyWishLine(
	tmdbId = hit.tmdbId,
	isTv = hit.isTv,
	title = hit.title,
	year = hit.year,
	overview = hit.overview,
	posterPath = hit.posterPath,
	rating = hit.rating,
	state = wishState(hit.mediaInfo),
	jellyfinId = hit.mediaInfo?.jellyfinMediaId,
	mediaId = hit.mediaInfo?.id,
)

class PsyWishesViewModel(
	private val client: PsySeerrClient,
	private val watch: PsyWishWatch,
	private val jellyfin: ApiClient,
) : ViewModel() {
	private val _area = MutableStateFlow(PsyWishArea.SEARCH)
	val area: StateFlow<PsyWishArea> = _area.asStateFlow()

	private val _term = MutableStateFlow("")
	val term: StateFlow<String> = _term.asStateFlow()

	private val _state = MutableStateFlow<PsyWishesState>(PsyWishesState.Idle)
	val state: StateFlow<PsyWishesState> = _state.asStateFlow()

	/** Short note in the top bar after a wish or a decision ("Gewünscht: …"). */
	private val _note = MutableStateFlow<String?>(null)
	val note: StateFlow<String?> = _note.asStateFlow()

	var focusedRow: Int = -1

	private val _resumeTick = MutableStateFlow(0)
	val resumeTick: StateFlow<Int> = _resumeTick.asStateFlow()

	val approving: Boolean get() = client.approving
	val manager: Boolean get() = client.manager

	/** New open wishes and arrived own wishes, for the dots on the area tabs. */
	val news: StateFlow<PsyWishNews> = watch.news

	/** Request ids of the lines new to the viewer in the current area (they sparkle). */
	private val _fresh = MutableStateFlow<Set<Int>>(emptySet())
	val fresh: StateFlow<Set<Int>> = _fresh.asStateFlow()

	private val latest = PsyLatest(viewModelScope)

	/** All wishes of MINE or OPEN; the lines are made from them page by page. */
	private var wishes = emptyList<PsySeerrWish>()
	private var moreJob: Job? = null

	fun areas(): List<PsyWishArea> = PsyWishArea.entries.filter { it != PsyWishArea.OPEN || approving }

	fun onReturned() {
		_resumeTick.value += 1
		// Coming back from the info page or the settings: states may have moved on.
		if (_area.value != PsyWishArea.SEARCH || _term.value.trim().length >= 2) load(quiet = true)
	}

	fun setArea(area: PsyWishArea) {
		if (area == _area.value) return
		_area.value = area
		focusedRow = -1
		_fresh.value = emptySet()
		// The lines of the old area must not be pressed with the actions of the new one.
		_state.value = PsyWishesState.Loading
		load()
	}

	fun onFocused(index: Int) {
		focusedRow = index
		val shown = _state.value as? PsyWishesState.Ready ?: return
		if (shown.lines.size >= shown.total || index < shown.lines.size - WISH_PAGE_AHEAD || moreJob?.isActive == true) return
		val area = _area.value
		moreJob = viewModelScope.launch {
			try {
				val more = wishLines(area, wishes.drop(shown.lines.size).take(WISH_PAGE))
				_state.compareAndSet(shown, shown.copy(lines = shown.lines + more))
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "More wishes failed")
			}
		}
	}

	fun setTerm(value: String) {
		if (value == _term.value) return
		_term.value = value
		focusedRow = -1
		if (_area.value == PsyWishArea.SEARCH) load()
	}

	fun load(quiet: Boolean = false) {
		val area = _area.value
		val term = _term.value.trim()
		if (area == PsyWishArea.SEARCH && term.length < 2) {
			latest.cancel()
			_state.value = PsyWishesState.Idle
			return
		}
		moreJob?.cancel()
		val count = if (quiet) maxOf(WISH_PAGE, (_state.value as? PsyWishesState.Ready)?.lines?.size ?: 0) else WISH_PAGE
		latest.submit {
			if (!quiet) _state.value = PsyWishesState.Loading
			_state.value = try {
				val lines = when (area) {
					PsyWishArea.SEARCH -> checkLibrary(client.search(term).results.map(::lineOf))
					PsyWishArea.POPULAR -> checkLibrary(client.trending().results.map(::lineOf))
					PsyWishArea.MINE, PsyWishArea.OPEN -> {
						wishes = if (area == PsyWishArea.OPEN) client.requests(all = true, userId = null)
						else client.requests(all = false, userId = client.userId ?: client.me().id)
						_fresh.value += watch.look(area, wishes)
						wishLines(area, wishes.take(count))
					}
				}
				when {
					lines.isEmpty() -> PsyWishesState.Empty
					area == PsyWishArea.MINE || area == PsyWishArea.OPEN -> PsyWishesState.Ready(lines, wishes.size)
					else -> PsyWishesState.Ready(lines)
				}
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Seerr list failed")
				PsyWishesState.Failed(tr("Seerr ist gerade nicht erreichbar.", "Seerr is not reachable right now."))
			}
		}
	}

	/** Seerr notices titles deleted in Jellyfin only at its daily sync: what it calls available is looked up in Jellyfin. */
	private suspend fun checkLibrary(lines: List<PsyWishLine>): List<PsyWishLine> = coroutineScope {
		lines.map { line ->
			async {
				if (!line.hasDetails || line.state != PsyWishState.AVAILABLE && line.state != PsyWishState.PARTLY) return@async line
				val inLibrary = try {
					findInJellyfin(jellyfin, line) != null
				} catch (error: CancellationException) {
					throw error
				} catch (error: Exception) {
					Timber.w(error, "Library check failed")
					null
				}
				line.copy(state = libraryState(line.state, inLibrary))
			}
		}.awaitAll()
	}

	/** Requests carry only the TMDB id: title, year and poster come from one details call each. */
	private suspend fun wishLines(area: PsyWishArea, wishes: List<PsySeerrWish>): List<PsyWishLine> {
		val loaded = coroutineScope { wishes.map { wish -> async { detailsOf(wish) } }.awaitAll() }
		// Nothing at all and Seerr did not even answer: that is no list.
		val errors = loaded.mapNotNull { it.exceptionOrNull() }
		if (errors.size == loaded.size) errors.firstOrNull { it !is PsySeerrException || it.code == 0 }?.let { throw it }
		val lines = loaded.mapIndexed { index, line -> line.getOrElse { withoutDetails(wishes[index]) } }
		// Own wishes need no "by …".
		return checkLibrary(if (area == PsyWishArea.MINE) lines.map { it.copy(requestedBy = null) } else lines)
	}

	/** The wish stays in the list and can be taken back or decided on, even if Seerr does not know its title. */
	private fun withoutDetails(wish: PsySeerrWish) = PsyWishLine(
		tmdbId = wish.tmdbId,
		isTv = wish.isTv,
		title = if (wish.isTv) tr("Serie ohne Angaben", "Series without details") else tr("Film ohne Angaben", "Movie without details"),
		year = null,
		overview = tr("Die Angaben zu diesem Titel ließen sich nicht laden.", "The details of this title could not be loaded."),
		posterPath = null,
		rating = null,
		state = wish.state,
		jellyfinId = wish.jellyfinMediaId,
		requestId = wish.requestId,
		requestedBy = wish.requestedBy,
		seasons = wish.seasons,
		is4k = wish.is4k,
		hasDetails = false,
	)

	private suspend fun detailsOf(wish: PsySeerrWish): Result<PsyWishLine> = try {
		Result.success(
			if (wish.isTv) {
				val tv = client.tv(wish.tmdbId)
				PsyWishLine(wish.tmdbId, true, tv.name.orEmpty(), tv.firstAirDate?.take(4), tv.overview, tv.posterPath, tv.voteAverage, wish.state, wish.jellyfinMediaId ?: tv.mediaInfo?.jellyfinMediaId, wish.requestId, wish.requestedBy, wish.seasons, wish.is4k, tv.mediaInfo?.id)
			} else {
				val movie = client.movie(wish.tmdbId)
				PsyWishLine(wish.tmdbId, false, movie.title.orEmpty(), movie.releaseDate?.take(4), movie.overview, movie.posterPath, movie.voteAverage, wish.state, wish.jellyfinMediaId ?: movie.mediaInfo?.jellyfinMediaId, wish.requestId, wish.requestedBy, is4k = wish.is4k, mediaId = movie.mediaInfo?.id)
			},
		)
	} catch (error: CancellationException) {
		throw error
	} catch (error: Exception) {
		Timber.w(error, "Details of a wish failed")
		Result.failure(error)
	}

	/** A gone series is wished from scratch: every season can be picked. */
	suspend fun seasonsOf(line: PsyWishLine): PsySeasonStates {
		val tv = client.tv(line.tmdbId)
		fun states(is4k: Boolean) = seasonStates(tv, is4k).let { states ->
			if (line.state == PsyWishState.GONE) states.mapValues { PsyWishState.WISHABLE } else states
		}
		return PsySeasonStates(states(is4k = false), states(is4k = true))
	}

	suspend fun qualityOf(line: PsyWishLine): List<PsyQualityVariant> = client.qualityVariants(line.isTv)

	fun wish(line: PsyWishLine, seasons: List<Int>, quality: PsyWishQuality = PsyWishQuality()) {
		viewModelScope.launch {
			var cleared = false
			_note.value = try {
				// Gone from Jellyfin: Seerr forgets the title first, else it would take the wish as already there.
				// That cannot be undone, so it is looked up once more right before.
				if (line.state == PsyWishState.GONE) {
					if (findInJellyfin(jellyfin, line) != null) {
						_note.value = tr("Doch in der Bibliothek: ${line.title}", "In the library after all: ${line.title}")
						load(quiet = true)
						return@launch
					}
					line.mediaId?.let {
						client.clearMedia(it)
						cleared = true
					}
				}
				if (line.isTv) client.requestTv(line.tmdbId, seasons, quality) else client.requestMovie(line.tmdbId, quality)
				tr("Gewünscht: ${line.title}", "Wished: ${line.title}")
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Seerr request failed")
				if (cleared) tr("In Seerr zurückgesetzt, aber nicht gewünscht: ${line.title}", "Reset in Seerr, but not wished: ${line.title}")
				else tr("Wunsch ging nicht durch: ${line.title}", "Wish did not go through: ${line.title}")
			}
			load(quiet = true)
		}
	}

	fun say(text: String) {
		_note.value = text
	}

	fun withdraw(line: PsyWishLine) {
		val id = line.requestId ?: return
		viewModelScope.launch {
			_note.value = try {
				client.withdraw(id)
				tr("Zurückgezogen: ${line.title}", "Taken back: ${line.title}")
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Seerr withdraw failed")
				tr("Ging nicht durch: ${line.title}", "Did not go through: ${line.title}")
			}
			load(quiet = true)
		}
	}

	fun decide(line: PsyWishLine, approve: Boolean) {
		val id = line.requestId ?: return
		viewModelScope.launch {
			_note.value = try {
				if (approve) client.approve(id) else client.decline(id)
				if (approve) tr("Genehmigt: ${line.title}", "Approved: ${line.title}") else tr("Abgelehnt: ${line.title}", "Declined: ${line.title}")
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Seerr decision failed")
				tr("Ging nicht durch: ${line.title}", "Did not go through: ${line.title}")
			}
			load(quiet = true)
		}
	}
}
