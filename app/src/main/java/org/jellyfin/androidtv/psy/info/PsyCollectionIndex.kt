package org.jellyfin.androidtv.psy.info

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.request.GetItemsRequest
import timber.log.Timber
import java.util.UUID

/** Movie id → its collection; the first collection wins when a movie is in several. */
fun collectionIndex(sets: List<Pair<BaseItemDto, List<UUID>>>): Map<UUID, BaseItemDto> {
	val index = HashMap<UUID, BaseItemDto>()
	for ((set, movies) in sets) for (movie in movies) index.putIfAbsent(movie, set)
	return index
}

/**
 * Which collection (Filmreihe) a movie belongs to. The server has no query for it (box sets are not among a
 * movie's ancestors), so all collections and their movies are read once and kept for the session.
 */
class PsyCollectionIndex(private val api: ApiClient) {
	private val mutex = Mutex()
	private var index: Map<UUID, BaseItemDto>? = null

	suspend fun collectionOf(movie: UUID): BaseItemDto? = load()[movie]

	/** After a library change (rare): read the collections again on next use. */
	fun invalidate() {
		index = null
	}

	private suspend fun load(): Map<UUID, BaseItemDto> = mutex.withLock {
		index ?: build().also { index = it }
	}

	private suspend fun build(): Map<UUID, BaseItemDto> = withContext(Dispatchers.IO) {
		val sets = api.itemsApi.getItems(
			GetItemsRequest(includeItemTypes = listOf(BaseItemKind.BOX_SET), recursive = true, enableImages = false),
		).content.items
		val limit = Semaphore(4)
		val children = coroutineScope {
			sets.map { set ->
				async {
					limit.withPermit {
						try {
							set to api.itemsApi.getItems(GetItemsRequest(parentId = set.id, enableImages = false)).content.items.map { it.id }
						} catch (error: CancellationException) {
							throw error
						} catch (error: Exception) {
							Timber.w(error, "Failed to read collection %s", set.id)
							set to emptyList()
						}
					}
				}
			}.awaitAll()
		}
		collectionIndex(children)
	}
}
