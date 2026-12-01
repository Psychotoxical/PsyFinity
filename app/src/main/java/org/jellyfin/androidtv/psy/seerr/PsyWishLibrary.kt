package org.jellyfin.androidtv.psy.seerr

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.request.GetItemsRequest

/**
 * The Jellyfin title of a wish line: by the Jellyfin id Seerr knows, else (no id, or the id is stale after a rescan)
 * by title and TMDB id. Null: not in the library. Network errors are thrown.
 */
suspend fun findInJellyfin(api: ApiClient, line: PsyWishLine): BaseItemDto? = withContext(Dispatchers.IO) {
	val kind = if (line.isTv) BaseItemKind.SERIES else BaseItemKind.MOVIE
	jellyfinUuid(line.jellyfinId)
		?.let { id -> api.itemsApi.getItems(GetItemsRequest(ids = listOf(id), enableImages = false)).content.items.firstOrNull() }
		?: api.itemsApi.getItems(
			GetItemsRequest(
				searchTerm = line.title,
				includeItemTypes = listOf(kind),
				recursive = true,
				fields = listOf(ItemFields.PROVIDER_IDS),
				enableImages = false,
				limit = 50,
			),
		).content.items.firstOrNull { matchesTmdb(it.providerIds, line.tmdbId) }
}
