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
 * movie's ancestors), so all collections and their movies are read once and kept while [account] is signed in.
 */
class PsyCollectionIndex(private val api: ApiClient, private val account: () -> String?) {
	private class Loaded(val account: String?, val sets: List<BaseItemDto>, val movies: Map<UUID, List<UUID>>) {
		val index = collectionIndex(sets.mapNotNull { set -> movies[set.id]?.let { set to it } })
	}

	private val mutex = Mutex()
	private var loaded: Loaded? = null

	suspend fun collectionOf(movie: UUID): BaseItemDto? = load().index[movie]

	private suspend fun load(): Loaded = mutex.withLock {
		val account = account()
		val known = loaded?.takeIf { it.account == account }
		// Collections that could not be read are tried again
		if (known != null && known.movies.size == known.sets.size) return@withLock known

		withContext(Dispatchers.IO) {
			val sets = known?.sets ?: api.itemsApi.getItems(
				GetItemsRequest(includeItemTypes = listOf(BaseItemKind.BOX_SET), recursive = true, enableImages = false),
			).content.items.distinctBy { it.id }
			val movies = known?.movies.orEmpty()
			Loaded(account, sets, movies + readMovies(sets.filter { it.id !in movies }))
		}.also { loaded = it }
	}

	private suspend fun readMovies(sets: List<BaseItemDto>): Map<UUID, List<UUID>> = coroutineScope {
		val limit = Semaphore(4)
		sets.map { set ->
			async {
				limit.withPermit {
					try {
						set.id to api.itemsApi.getItems(GetItemsRequest(parentId = set.id, enableImages = false)).content.items.map { it.id }
					} catch (error: CancellationException) {
						throw error
					} catch (error: Exception) {
						Timber.w(error, "Failed to read collection %s", set.id)
						null
					}
				}
			}
		}.awaitAll().filterNotNull().toMap()
	}
}
