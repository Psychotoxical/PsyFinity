package org.jellyfin.androidtv.psy.library

import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder

/** Sort choices offered in the side menu; collections, seasons and episodes have a fixed order. */
fun sortOptions(level: PsyLibraryLevel): List<PsyLibrarySort> = when (level) {
	is PsyLibraryLevel.Movies -> listOf(
		PsyLibrarySort.TITLE, PsyLibrarySort.ADDED, PsyLibrarySort.PREMIERE, PsyLibrarySort.RATING,
		PsyLibrarySort.OFFICIAL_RATING, PsyLibrarySort.PLAYED, PsyLibrarySort.RUNTIME,
	)
	is PsyLibraryLevel.Shows -> listOf(PsyLibrarySort.TITLE, PsyLibrarySort.SHOW_ADDED, PsyLibrarySort.PREMIERE, PsyLibrarySort.RATING)
	is PsyLibraryLevel.Files -> listOf(PsyLibrarySort.TITLE, PsyLibrarySort.ADDED)
	is PsyLibraryLevel.Albums -> listOf(PsyLibrarySort.TITLE, PsyLibrarySort.ADDED, PsyLibrarySort.PREMIERE)
	is PsyLibraryLevel.Songs -> listOf(PsyLibrarySort.TITLE, PsyLibrarySort.ADDED, PsyLibrarySort.PLAYED)
	is PsyLibraryLevel.Collection, is PsyLibraryLevel.Seasons, is PsyLibraryLevel.Episodes, is PsyLibraryLevel.Person,
	is PsyLibraryLevel.Artists, is PsyLibraryLevel.ArtistAlbums, is PsyLibraryLevel.AlbumTracks,
	is PsyLibraryLevel.Genres, is PsyLibraryLevel.GenreAlbums, is PsyLibraryLevel.Playlists, is PsyLibraryLevel.PlaylistTracks,
	is PsyLibraryLevel.Folder -> emptyList()
}

/** All → unwatched → watched → all. */
fun nextPlayedFilter(current: Boolean?): Boolean? = when (current) {
	null -> false
	false -> true
	true -> null
}

fun playedFilterLabel(played: Boolean?): String = when (played) {
	null -> tr("Alle", "All")
	false -> tr("Ungesehen", "Unwatched")
	true -> tr("Gesehen", "Watched")
}

fun reversedOrder(order: SortOrder): SortOrder =
	if (order == SortOrder.ASCENDING) SortOrder.DESCENDING else SortOrder.ASCENDING

fun orderLabel(order: SortOrder): String = if (order == SortOrder.ASCENDING) tr("Aufsteigend", "Ascending") else tr("Absteigend", "Descending")

/** Sort stored in the upstream library preferences, mapped back to the options of [level]. */
fun sortFromStored(sortBy: ItemSortBy, level: PsyLibraryLevel): PsyLibrarySort =
	sortOptions(level).firstOrNull { it.sortBy == sortBy } ?: PsyLibrarySort.TITLE

/** The stored direction belongs to the stored sort; when that sort is not offered here, the fallback's own direction counts. */
fun orderFromStored(storedSortBy: ItemSortBy, storedOrder: SortOrder, sort: PsyLibrarySort): SortOrder =
	if (sort.sortBy == storedSortBy) storedOrder else sort.order

/** Own server-side key for the played filter, since upstream only knows "unwatched only". */
fun playedToStored(played: Boolean?): String = when (played) {
	null -> "all"
	false -> "unwatched"
	true -> "watched"
}

fun playedFromStored(value: String, unwatchedOnly: Boolean): Boolean? = when (value) {
	"all" -> null
	"unwatched" -> false
	"watched" -> true
	else -> if (unwatchedOnly) false else null
}
