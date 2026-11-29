package org.jellyfin.androidtv.psy.info

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import timber.log.Timber
import java.util.UUID

class PsyInfoRepository(private val api: ApiClient, private val collections: PsyCollectionIndex) {
	/** The item in full: people, studios, media sources and streams. */
	suspend fun item(id: UUID): BaseItemDto = withContext(Dispatchers.IO) { api.userLibraryApi.getItem(itemId = id).content }

	suspend fun extras(id: UUID): List<BaseItemDto> = withContext(Dispatchers.IO) { api.userLibraryApi.getSpecialFeatures(itemId = id).content }

	suspend fun localTrailers(id: UUID): List<BaseItemDto> = withContext(Dispatchers.IO) { api.userLibraryApi.getLocalTrailers(itemId = id).content }

	/** The collection (Filmreihe) a movie belongs to, if any. */
	suspend fun collectionOf(id: UUID): BaseItemDto? = collections.collectionOf(id)
}

/** Where the focus sits on the info page, so it can come back after the player or the person page. */
sealed interface PsyInfoFocus {
	/** A button by its kind, not its position: the set of buttons can change while the page is away. */
	data class Button(val kind: PsyInfoButton) : PsyInfoFocus
	data class Cast(val index: Int) : PsyInfoFocus
	data object Plot : PsyInfoFocus
}

private val playButtons = setOf(PsyInfoButton.RESUME, PsyInfoButton.PLAY, PsyInfoButton.FROM_START)

/**
 * The remembered focus if it still exists, otherwise the first button. Resume, play and "from start" stand
 * for each other: after watching to the end "Fortsetzen" becomes "Abspielen".
 */
fun restoreInfoFocus(target: PsyInfoFocus?, buttons: List<PsyInfoButton>, cast: Int): PsyInfoFocus {
	val first = PsyInfoFocus.Button(buttons.firstOrNull() ?: PsyInfoButton.PLAY)
	return when (target) {
		is PsyInfoFocus.Button -> when {
			target.kind in buttons -> target
			target.kind in playButtons -> buttons.firstOrNull { it in playButtons }?.let { PsyInfoFocus.Button(it) } ?: first
			else -> first
		}
		is PsyInfoFocus.Cast -> if (cast > 0) PsyInfoFocus.Cast(target.index.coerceIn(0, cast - 1)) else first
		PsyInfoFocus.Plot -> PsyInfoFocus.Plot
		null -> first
	}
}

sealed interface PsyInfoState {
	data object Loading : PsyInfoState
	data class Ready(val item: BaseItemDto, val collection: BaseItemDto? = null) : PsyInfoState
	data object Failed : PsyInfoState
}

class PsyInfoViewModel(private val repo: PsyInfoRepository) : ViewModel() {
	private val _state = MutableStateFlow<PsyInfoState>(PsyInfoState.Loading)
	val state: StateFlow<PsyInfoState> = _state.asStateFlow()

	private var id: UUID? = null

	/** Live focus; [restoreTarget] is its copy taken on resume, before Android moves the focus. */
	var focus: PsyInfoFocus? = null
	var restoreTarget: PsyInfoFocus? = null
		private set

	private val _resumeTick = MutableStateFlow(0)
	val resumeTick: StateFlow<Int> = _resumeTick.asStateFlow()

	/** "Versionen": show (and later play) another file of the same movie; its media source id is an item id. */
	fun switchVersion(id: UUID) {
		if (id == this.id) return
		this.id = id
		load(silent = true)
	}

	fun start(id: UUID) {
		if (this.id == id && _state.value !is PsyInfoState.Failed) return
		this.id = id
		load(silent = false)
	}

	/** Back from the player or another page: keep the focus and fetch the item again (resume point, played). */
	fun onReturned() {
		restoreTarget = focus
		_resumeTick.value += 1
		if (_state.value is PsyInfoState.Ready) load(silent = true)
	}

	fun restoreHandled() {
		restoreTarget = null
	}

	private var loadJob: kotlinx.coroutines.Job? = null

	private fun load(silent: Boolean) {
		val id = id ?: return
		// Only the newest load counts (resume and a context action may both reload).
		loadJob?.cancel()
		loadJob = viewModelScope.launch {
			if (!silent) _state.value = PsyInfoState.Loading
			_state.value = try {
				val item = repo.item(id)
				val series = item.seriesId?.takeIf { item.type == BaseItemKind.EPISODE && cast(item).isEmpty() }?.let { seriesId ->
					try {
						repo.item(seriesId)
					} catch (error: CancellationException) {
						throw error
					} catch (error: Exception) {
						Timber.w(error, "Failed to load the series cast")
						null
					}
				}
				val collection = if (item.type == BaseItemKind.MOVIE) {
					try {
						repo.collectionOf(item.id)
					} catch (error: CancellationException) {
						throw error
					} catch (error: Exception) {
						Timber.w(error, "Failed to find the collection")
						null
					}
				} else null
				PsyInfoState.Ready(withSeriesCast(item, series), collection)
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Failed to load item details")
				if (silent && _state.value is PsyInfoState.Ready) _state.value else PsyInfoState.Failed
			}
		}
	}

	suspend fun extras(): List<BaseItemDto> = id?.let { repo.extras(it) }.orEmpty()

	suspend fun localTrailers(): List<BaseItemDto> = id?.let { repo.localTrailers(it) }.orEmpty()
}
