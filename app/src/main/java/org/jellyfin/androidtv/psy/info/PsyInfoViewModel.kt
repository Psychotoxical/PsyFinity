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

class PsyInfoRepository(private val api: ApiClient) {
	/** The item in full: people, studios, media sources and streams. */
	suspend fun item(id: UUID): BaseItemDto = withContext(Dispatchers.IO) { api.userLibraryApi.getItem(itemId = id).content }

	suspend fun extras(id: UUID): List<BaseItemDto> = withContext(Dispatchers.IO) { api.userLibraryApi.getSpecialFeatures(itemId = id).content }

	suspend fun localTrailers(id: UUID): List<BaseItemDto> = withContext(Dispatchers.IO) { api.userLibraryApi.getLocalTrailers(itemId = id).content }
}

/** Where the focus sits on the info page, so it can come back after the player or the person page. */
sealed interface PsyInfoFocus {
	data class Button(val index: Int) : PsyInfoFocus
	data class Cast(val index: Int) : PsyInfoFocus
	data object Plot : PsyInfoFocus
}

/** The remembered focus if it still exists, otherwise the first button. */
fun restoreInfoFocus(target: PsyInfoFocus?, buttons: Int, cast: Int): PsyInfoFocus = when (target) {
	is PsyInfoFocus.Button -> PsyInfoFocus.Button(target.index.coerceIn(0, (buttons - 1).coerceAtLeast(0)))
	is PsyInfoFocus.Cast -> if (cast > 0) PsyInfoFocus.Cast(target.index.coerceIn(0, cast - 1)) else PsyInfoFocus.Button(0)
	PsyInfoFocus.Plot -> PsyInfoFocus.Plot
	null -> PsyInfoFocus.Button(0)
}

sealed interface PsyInfoState {
	data object Loading : PsyInfoState
	data class Ready(val item: BaseItemDto) : PsyInfoState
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

	private fun load(silent: Boolean) {
		val id = id ?: return
		viewModelScope.launch {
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
				PsyInfoState.Ready(withSeriesCast(item, series))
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
