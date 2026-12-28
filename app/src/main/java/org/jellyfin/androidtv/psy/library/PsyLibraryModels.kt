package org.jellyfin.androidtv.psy.library

import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.request.GetAlbumArtistsRequest
import org.jellyfin.sdk.model.api.request.GetItemsRequest
import org.jellyfin.sdk.model.api.request.GetMusicGenresRequest
import java.util.UUID

/** Which list is shown: one screen serves every level of the library. */
sealed interface PsyLibraryLevel {
	data class Movies(val view: UUID) : PsyLibraryLevel
	data class Collection(val boxSet: UUID) : PsyLibraryLevel
	data class Shows(val view: UUID) : PsyLibraryLevel
	data class Seasons(val series: UUID) : PsyLibraryLevel
	data class Episodes(val series: UUID, val season: UUID) : PsyLibraryLevel
	data class Files(val view: UUID) : PsyLibraryLevel

	/** One folder of a file library as it lies on disk; [folder] == [view] is the library root. */
	data class Folder(val view: UUID, val folder: UUID) : PsyLibraryLevel

	/** Everything in the collection with this person (actor page): movies and series, newest first. */
	data class Person(val person: UUID) : PsyLibraryLevel

	/** Album artists of a music library. */
	data class Artists(val view: UUID) : PsyLibraryLevel

	/** Albums of one artist, newest first. */
	data class ArtistAlbums(val artist: UUID) : PsyLibraryLevel

	/** Tracks of one album by disc and number. */
	data class AlbumTracks(val album: UUID) : PsyLibraryLevel

	/** All albums of a music library. */
	data class Albums(val view: UUID) : PsyLibraryLevel

	/** All tracks of a music library. */
	data class Songs(val view: UUID) : PsyLibraryLevel

	/** Music genres of a library. */
	data class Genres(val view: UUID) : PsyLibraryLevel

	/** Albums of one genre in a library. */
	data class GenreAlbums(val view: UUID, val genre: UUID) : PsyLibraryLevel

	/** Music playlists of the user (they live outside the music library). */
	data class Playlists(val view: UUID) : PsyLibraryLevel

	/** Tracks of one playlist in its own order. */
	data class PlaylistTracks(val playlist: UUID) : PsyLibraryLevel
}

enum class PsyLineKind { MOVIE, COLLECTION, SERIES, SEASON, EPISODE, FILE, ARTIST, ALBUM, TRACK, GENRE, PLAYLIST, FOLDER }

data class PsyLibraryLine(
	val item: BaseItemDto,
	val title: String,
	val trailing: String?,
	val watched: Boolean,
	val progress: Float?,
	val kind: PsyLineKind,
	/** Second line: role of the person on the actor page ("Maren Solberg"), artist in the song list. */
	val role: String? = null,
)

/** Sort options; the label is what the side menu and the top bar show. */
enum class PsyLibrarySort(val sortBy: ItemSortBy, val order: SortOrder, private val de: String, private val en: String) {
	TITLE(ItemSortBy.SORT_NAME, SortOrder.ASCENDING, "Titel", "Title"),
	ADDED(ItemSortBy.DATE_CREATED, SortOrder.DESCENDING, "Hinzugefügt", "Added"),
	SHOW_ADDED(ItemSortBy.DATE_LAST_CONTENT_ADDED, SortOrder.DESCENDING, "Hinzugefügt", "Added"),
	PREMIERE(ItemSortBy.PREMIERE_DATE, SortOrder.DESCENDING, "Erscheinungsdatum", "Release date"),
	RATING(ItemSortBy.COMMUNITY_RATING, SortOrder.DESCENDING, "Bewertung", "Rating"),
	OFFICIAL_RATING(ItemSortBy.OFFICIAL_RATING, SortOrder.ASCENDING, "Altersfreigabe", "Age rating"),
	PLAYED(ItemSortBy.DATE_PLAYED, SortOrder.DESCENDING, "Zuletzt gesehen", "Last watched"),
	RUNTIME(ItemSortBy.RUNTIME, SortOrder.ASCENDING, "Laufzeit", "Runtime");

	val label: String get() = tr(de, en)
}

/** [played]: null = all, false = unwatched, true = watched. */
data class PsyLibraryFilter(val played: Boolean? = null, val favoritesOnly: Boolean = false)

data class PsyLibraryPage(val lines: List<PsyLibraryLine>, val total: Int)

const val PSY_LIBRARY_PAGE_SIZE = 100
private const val LOAD_AHEAD = 60
private const val TICKS_PER_SECOND = 10_000_000L

val psyLibraryFields: Set<ItemFields> = ItemRepository.itemFields + setOf(
	ItemFields.OVERVIEW,
	ItemFields.TAGLINES,
	ItemFields.GENRES,
	ItemFields.CHILD_COUNT,
	ItemFields.RECURSIVE_ITEM_COUNT,
	ItemFields.PATH,
)

private val fileKinds = listOf(BaseItemKind.VIDEO, BaseItemKind.MOVIE, BaseItemKind.MUSIC_VIDEO)

fun libraryLine(item: BaseItemDto, level: PsyLibraryLevel): PsyLibraryLine {
	val kind = when {
		level is PsyLibraryLevel.Files -> PsyLineKind.FILE
		level is PsyLibraryLevel.Folder -> if (item.isFolder == true || item.type == BaseItemKind.FOLDER) PsyLineKind.FOLDER else PsyLineKind.FILE
		item.type == BaseItemKind.MUSIC_ARTIST -> PsyLineKind.ARTIST
		item.type == BaseItemKind.MUSIC_ALBUM -> PsyLineKind.ALBUM
		item.type == BaseItemKind.AUDIO -> PsyLineKind.TRACK
		item.type == BaseItemKind.MUSIC_GENRE -> PsyLineKind.GENRE
		item.type == BaseItemKind.PLAYLIST -> PsyLineKind.PLAYLIST
		item.type == BaseItemKind.BOX_SET -> PsyLineKind.COLLECTION
		item.type == BaseItemKind.SERIES -> PsyLineKind.SERIES
		item.type == BaseItemKind.SEASON -> PsyLineKind.SEASON
		item.type == BaseItemKind.EPISODE -> PsyLineKind.EPISODE
		else -> PsyLineKind.MOVIE
	}
	val name = item.name.orEmpty()
	val title = when (kind) {
		PsyLineKind.EPISODE -> item.indexNumber?.let { "$it. $name" } ?: name
		PsyLineKind.FILE -> withoutVideoExtension(name)
		PsyLineKind.TRACK -> if (level is PsyLibraryLevel.Songs || level is PsyLibraryLevel.PlaylistTracks) name else item.indexNumber?.let { "$it. $name" } ?: name
		else -> name
	}
	val trailing = when (kind) {
		PsyLineKind.MOVIE -> item.productionYear?.toString()
		PsyLineKind.COLLECTION -> item.childCount?.takeIf { it > 0 }?.let { if (it == 1) tr("1 Film", "1 movie") else tr("$it Filme", "$it movies") }
		PsyLineKind.SERIES -> if (level is PsyLibraryLevel.Person) tr("Serie", "Series") else watchedOfTotal(item.recursiveItemCount, item.userData?.unplayedItemCount)
		PsyLineKind.SEASON -> watchedOfTotal(item.childCount, item.userData?.unplayedItemCount)
		PsyLineKind.EPISODE -> if (level is PsyLibraryLevel.Person) item.seriesName else item.runTimeTicks?.let { "${Math.round(it.toDouble() / (60 * TICKS_PER_SECOND))} min" }
		PsyLineKind.FILE, PsyLineKind.TRACK -> item.runTimeTicks?.let(::clock)
		PsyLineKind.ARTIST -> item.albumCount?.takeIf { it > 0 }?.let { if (it == 1) "1 Album" else tr("$it Alben", "$it albums") }
		PsyLineKind.ALBUM -> if (level is PsyLibraryLevel.Albums || level is PsyLibraryLevel.GenreAlbums) item.albumArtist else item.productionYear?.toString()
		PsyLineKind.GENRE -> item.albumCount?.takeIf { it > 0 }?.let { if (it == 1) "1 Album" else tr("$it Alben", "$it albums") }
		PsyLineKind.PLAYLIST -> item.childCount?.takeIf { it > 0 }?.let { if (it == 1) tr("1 Titel", "1 track") else tr("$it Titel", "$it tracks") }
		PsyLineKind.FOLDER -> item.childCount?.takeIf { it > 0 }?.let { if (it == 1) tr("1 Eintrag", "1 item") else tr("$it Einträge", "$it items") }
	}
	return PsyLibraryLine(
		item = item,
		title = title,
		trailing = trailing,
		watched = item.userData?.played == true,
		progress = progressOf(item),
		kind = kind,
		role = when (level) {
			is PsyLibraryLevel.Person -> item.people?.firstOrNull { it.id == level.person }?.role?.takeIf(String::isNotBlank)
			is PsyLibraryLevel.Songs, is PsyLibraryLevel.PlaylistTracks -> item.artists?.firstOrNull() ?: item.albumArtist
			else -> null
		},
	)
}

private val videoExtensions = setOf("mkv", "mp4", "m4v", "ts", "m2ts", "avi", "mov", "wmv", "mpg", "mpeg", "webm", "vob", "iso")

/** Jellyfin usually strips the extension already; files added by name may still carry it. */
private fun withoutVideoExtension(name: String): String {
	val ext = name.substringAfterLast('.', "")
	return if (ext.lowercase() in videoExtensions) name.substringBeforeLast('.') else name
}

private fun watchedOfTotal(total: Int?, unplayed: Int?): String? {
	if (total == null || total <= 0) return null
	val watched = (total - (unplayed ?: total)).coerceIn(0, total)
	return "$watched / $total"
}

/** "1:52:40" for runtimes, "58:40" under an hour. */
fun clock(ticks: Long): String {
	val seconds = ticks / TICKS_PER_SECOND
	val h = seconds / 3600
	val m = (seconds % 3600) / 60
	val s = seconds % 60
	return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private fun progressOf(item: BaseItemDto): Float? {
	val runtime = item.runTimeTicks ?: return null
	val position = item.userData?.playbackPositionTicks ?: 0
	if (runtime <= 0 || position <= 0) return null
	return (position.toFloat() / runtime).coerceIn(0f, 1f)
}

/** Request for one page; null for seasons and episodes, which use the TV shows API. */
fun libraryQuery(
	level: PsyLibraryLevel,
	sort: PsyLibrarySort,
	filter: PsyLibraryFilter,
	startIndex: Int,
	order: SortOrder = sort.order,
	limit: Int = PSY_LIBRARY_PAGE_SIZE,
): GetItemsRequest? {
	val (parent, types, collapse, sortBy, order) = when (level) {
		is PsyLibraryLevel.Movies -> Query(level.view, listOf(BaseItemKind.MOVIE), true, withNameTiebreak(sort.sortBy), order)
		is PsyLibraryLevel.Shows -> Query(level.view, listOf(BaseItemKind.SERIES), null, withNameTiebreak(sort.sortBy), order)
		is PsyLibraryLevel.Collection -> Query(level.boxSet, null, null, listOf(ItemSortBy.PRODUCTION_YEAR, ItemSortBy.SORT_NAME), SortOrder.ASCENDING)
		is PsyLibraryLevel.Files -> Query(level.view, fileKinds, null, withNameTiebreak(sort.sortBy), order)
		is PsyLibraryLevel.Person -> return personQuery(level.person, startIndex, limit)
		is PsyLibraryLevel.ArtistAlbums -> return artistAlbumsQuery(level.artist, startIndex, limit)
		is PsyLibraryLevel.AlbumTracks -> Query(level.album, listOf(BaseItemKind.AUDIO), null, listOf(ItemSortBy.PARENT_INDEX_NUMBER, ItemSortBy.INDEX_NUMBER, ItemSortBy.SORT_NAME), SortOrder.ASCENDING)
		is PsyLibraryLevel.Albums -> Query(level.view, listOf(BaseItemKind.MUSIC_ALBUM), null, withNameTiebreak(sort.sortBy), order)
		is PsyLibraryLevel.Songs -> Query(level.view, listOf(BaseItemKind.AUDIO), null, withNameTiebreak(sort.sortBy), order)
		is PsyLibraryLevel.GenreAlbums -> return genreAlbumsQuery(level, startIndex, limit)
		is PsyLibraryLevel.Folder -> return folderQuery(level.folder, startIndex, limit)
		is PsyLibraryLevel.Playlists -> return playlistsQuery(startIndex, limit)
		is PsyLibraryLevel.PlaylistTracks -> return playlistTracksQuery(level.playlist, startIndex, limit)
		is PsyLibraryLevel.Seasons, is PsyLibraryLevel.Episodes, is PsyLibraryLevel.Artists, is PsyLibraryLevel.Genres -> return null
	}
	return GetItemsRequest(
		parentId = parent,
		includeItemTypes = types,
		collapseBoxSetItems = collapse,
		recursive = level !is PsyLibraryLevel.Collection && level !is PsyLibraryLevel.AlbumTracks,
		sortBy = sortBy,
		// One direction per key: the chosen one for the sort, the name tiebreak always A → Z (as upstream).
		sortOrder = listOf(order) + List(sortBy.size - 1) { SortOrder.ASCENDING },
		isPlayed = filter.played,
		isFavorite = if (filter.favoritesOnly) true else null,
		fields = psyLibraryFields,
		startIndex = startIndex,
		limit = limit,
		enableTotalRecordCount = true,
	)
}

/** The whole list of [libraryQuery] with sort names only, to find where each letter starts. */
fun sortNamesQuery(level: PsyLibraryLevel, sort: PsyLibrarySort, filter: PsyLibraryFilter, order: SortOrder): GetItemsRequest? =
	libraryQuery(level, sort, filter, 0, order)?.copy(
		limit = null,
		fields = setOf(ItemFields.SORT_NAME),
		enableImages = false,
		enableUserData = false,
	)

private data class Query(
	val parent: UUID,
	val types: List<BaseItemKind>?,
	val collapse: Boolean?,
	val sortBy: List<ItemSortBy>,
	val order: SortOrder,
)

private fun personQuery(person: UUID, startIndex: Int, limit: Int) = GetItemsRequest(
	personIds = listOf(person),
	// Guest stars and musicians often appear only in episodes or music videos.
	includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES, BaseItemKind.EPISODE, BaseItemKind.MUSIC_VIDEO, BaseItemKind.VIDEO),
	recursive = true,
	sortBy = listOf(ItemSortBy.PREMIERE_DATE, ItemSortBy.SORT_NAME),
	sortOrder = listOf(SortOrder.DESCENDING, SortOrder.ASCENDING),
	fields = psyLibraryFields + ItemFields.PEOPLE,
	startIndex = startIndex,
	limit = limit,
	enableTotalRecordCount = true,
)

private fun artistAlbumsQuery(artist: UUID, startIndex: Int, limit: Int) = GetItemsRequest(
	albumArtistIds = listOf(artist),
	includeItemTypes = listOf(BaseItemKind.MUSIC_ALBUM),
	recursive = true,
	sortBy = listOf(ItemSortBy.PRODUCTION_YEAR, ItemSortBy.SORT_NAME),
	sortOrder = listOf(SortOrder.DESCENDING, SortOrder.ASCENDING),
	fields = psyLibraryFields,
	startIndex = startIndex,
	limit = limit,
	enableTotalRecordCount = true,
)

private fun genreAlbumsQuery(level: PsyLibraryLevel.GenreAlbums, startIndex: Int, limit: Int) = GetItemsRequest(
	parentId = level.view,
	genreIds = listOf(level.genre),
	includeItemTypes = listOf(BaseItemKind.MUSIC_ALBUM),
	recursive = true,
	sortBy = listOf(ItemSortBy.SORT_NAME),
	sortOrder = listOf(SortOrder.ASCENDING),
	fields = psyLibraryFields,
	startIndex = startIndex,
	limit = limit,
	enableTotalRecordCount = true,
)

/** The folder's own items (subfolders and files), folders first, then by name. */
private fun folderQuery(folder: UUID, startIndex: Int, limit: Int) = GetItemsRequest(
	parentId = folder,
	recursive = false,
	sortBy = listOf(ItemSortBy.IS_FOLDER, ItemSortBy.SORT_NAME),
	sortOrder = listOf(SortOrder.DESCENDING, SortOrder.ASCENDING),
	fields = psyLibraryFields,
	startIndex = startIndex,
	limit = limit,
	enableTotalRecordCount = true,
)

private fun playlistsQuery(startIndex: Int, limit: Int) = GetItemsRequest(
	includeItemTypes = listOf(BaseItemKind.PLAYLIST),
	mediaTypes = listOf(MediaType.AUDIO),
	recursive = true,
	sortBy = listOf(ItemSortBy.SORT_NAME),
	sortOrder = listOf(SortOrder.ASCENDING),
	fields = psyLibraryFields,
	startIndex = startIndex,
	limit = limit,
	enableTotalRecordCount = true,
)

/** No sort: the server returns a playlist in its own order. */
private fun playlistTracksQuery(playlist: UUID, startIndex: Int, limit: Int) = GetItemsRequest(
	parentId = playlist,
	fields = psyLibraryFields,
	startIndex = startIndex,
	limit = limit,
	enableTotalRecordCount = true,
)

/** Music genres of a library, A → Z (genres API, not items). */
fun genresQuery(view: UUID, startIndex: Int, limit: Int) = GetMusicGenresRequest(
	parentId = view,
	sortBy = listOf(ItemSortBy.SORT_NAME),
	sortOrder = listOf(SortOrder.ASCENDING),
	fields = psyLibraryFields,
	startIndex = startIndex,
	limit = limit,
	enableTotalRecordCount = true,
)

/** Album artists of a music library, A → Z (artists API, not items). */
fun artistsQuery(view: UUID, startIndex: Int, limit: Int) = GetAlbumArtistsRequest(
	parentId = view,
	sortBy = listOf(ItemSortBy.SORT_NAME),
	sortOrder = listOf(SortOrder.ASCENDING),
	fields = psyLibraryFields,
	startIndex = startIndex,
	limit = limit,
	enableTotalRecordCount = true,
)

/** Equal sort values are ordered by name, so offset paging never repeats or skips a line (as upstream does). */
private fun withNameTiebreak(sortBy: ItemSortBy): List<ItemSortBy> =
	if (sortBy == ItemSortBy.SORT_NAME) listOf(sortBy) else listOf(sortBy, ItemSortBy.SORT_NAME)

/** Lines to load on a reload so the line at [index] is part of it: whole pages, at least one. */
fun pageLimitFor(index: Int): Int = (index.coerceAtLeast(0) / PSY_LIBRARY_PAGE_SIZE + 1) * PSY_LIBRARY_PAGE_SIZE

/** Appends a page; lines already loaded (the list shifted on the server) are skipped, keys stay unique. */
fun appendLines(loaded: List<PsyLibraryLine>, page: List<PsyLibraryLine>): List<PsyLibraryLine> {
	val ids = loaded.mapTo(HashSet()) { it.item.id }
	return loaded + page.filter { ids.add(it.item.id) }
}

fun shouldLoadMore(focusedIndex: Int, loaded: Int, total: Int): Boolean =
	loaded < total && focusedIndex >= loaded - LOAD_AHEAD

/** Key of a line in a lazy list: a playlist can hold the same track twice, its entries differ by playlist item id. */
val PsyLibraryLine.listKey: Any get() = item.playlistItemId ?: item.id
