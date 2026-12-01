package org.jellyfin.androidtv.psy.seerr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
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
)

sealed interface PsyWishesState {
	data object Idle : PsyWishesState
	data object Loading : PsyWishesState
	data class Ready(val lines: List<PsyWishLine>) : PsyWishesState
	data object Empty : PsyWishesState
	data class Failed(val message: String) : PsyWishesState
}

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
		load()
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
		latest.submit {
			if (!quiet) _state.value = PsyWishesState.Loading
			_state.value = try {
				val lines = when (area) {
					PsyWishArea.SEARCH -> client.search(term).results.map(::lineOf)
					PsyWishArea.POPULAR -> client.trending().results.map(::lineOf)
					// Own wishes need no "by …".
					PsyWishArea.MINE -> {
						val wishes = client.requests(all = false, userId = client.userId ?: client.me().id)
						_fresh.value += watch.look(area, wishes)
						wishLines(wishes).map { it.copy(requestedBy = null) }
					}
					PsyWishArea.OPEN -> {
						val wishes = client.requests(all = true, userId = null)
						_fresh.value += watch.look(area, wishes)
						wishLines(wishes)
					}
				}
				if (lines.isEmpty()) PsyWishesState.Empty else PsyWishesState.Ready(checkLibrary(lines))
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
				if (line.state != PsyWishState.AVAILABLE && line.state != PsyWishState.PARTLY) return@async line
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
	private suspend fun wishLines(wishes: List<PsySeerrWish>): List<PsyWishLine> = coroutineScope {
		wishes.map { wish ->
			async {
				runCatching {
					if (wish.isTv) {
						val tv = client.tv(wish.tmdbId)
						PsyWishLine(wish.tmdbId, true, tv.name.orEmpty(), tv.firstAirDate?.take(4), tv.overview, tv.posterPath, tv.voteAverage, wish.state, wish.jellyfinMediaId ?: tv.mediaInfo?.jellyfinMediaId, wish.requestId, wish.requestedBy, wish.seasons, wish.is4k, tv.mediaInfo?.id)
					} else {
						val movie = client.movie(wish.tmdbId)
						PsyWishLine(wish.tmdbId, false, movie.title.orEmpty(), movie.releaseDate?.take(4), movie.overview, movie.posterPath, movie.voteAverage, wish.state, wish.jellyfinMediaId ?: movie.mediaInfo?.jellyfinMediaId, wish.requestId, wish.requestedBy, is4k = wish.is4k, mediaId = movie.mediaInfo?.id)
					}
				}.getOrNull()
			}
		}.awaitAll().filterNotNull()
	}

	/** A gone series is wished from scratch: every season can be picked. */
	suspend fun seasonsOf(line: PsyWishLine): Map<Int, PsyWishState> = seasonStates(client.tv(line.tmdbId)).let { states ->
		if (line.state == PsyWishState.GONE) states.mapValues { PsyWishState.WISHABLE } else states
	}

	suspend fun qualityOf(line: PsyWishLine): List<PsyQualityVariant> = client.qualityVariants(line.isTv)

	fun wish(line: PsyWishLine, seasons: List<Int>, quality: PsyWishQuality = PsyWishQuality()) {
		viewModelScope.launch {
			_note.value = try {
				// Gone from Jellyfin: Seerr forgets the title first, else it would take the wish as already there.
				if (line.state == PsyWishState.GONE) line.mediaId?.let { client.clearMedia(it) }
				if (line.isTv) client.requestTv(line.tmdbId, seasons, quality) else client.requestMovie(line.tmdbId, quality)
				tr("Gewünscht: ${line.title}", "Wished: ${line.title}")
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Seerr request failed")
				tr("Wunsch ging nicht durch: ${line.title}", "Wish did not go through: ${line.title}")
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
