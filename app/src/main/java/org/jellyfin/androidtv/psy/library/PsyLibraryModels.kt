package org.jellyfin.androidtv.psy.library

import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.request.GetItemsRequest
import java.util.UUID

/** Which list is shown: one screen serves every level of the library. */
sealed interface PsyLibraryLevel {
	data class Movies(val view: UUID) : PsyLibraryLevel
	data class Collection(val boxSet: UUID) : PsyLibraryLevel
	data class Shows(val view: UUID) : PsyLibraryLevel
	data class Seasons(val series: UUID) : PsyLibraryLevel
	data class Episodes(val series: UUID, val season: UUID) : PsyLibraryLevel
	data class Files(val view: UUID) : PsyLibraryLevel

	/** Everything in the collection with this person (actor page): movies and series, newest first. */
	data class Person(val person: UUID) : PsyLibraryLevel
}

enum class PsyLineKind { MOVIE, COLLECTION, SERIES, SEASON, EPISODE, FILE }

data class PsyLibraryLine(
	val item: BaseItemDto,
	val title: String,
	val trailing: String?,
	val watched: Boolean,
	val progress: Float?,
	val kind: PsyLineKind,
	/** Role of the person on the actor page ("Maren Solberg"). */
	val role: String? = null,
)

/** Sort options; the label is what the side menu and the top bar show. */
enum class PsyLibrarySort(val sortBy: ItemSortBy, val order: SortOrder, val label: String) {
	TITLE(ItemSortBy.SORT_NAME, SortOrder.ASCENDING, "Titel"),
	ADDED(ItemSortBy.DATE_CREATED, SortOrder.DESCENDING, "Hinzugefügt"),
	SHOW_ADDED(ItemSortBy.DATE_LAST_CONTENT_ADDED, SortOrder.DESCENDING, "Hinzugefügt"),
	PREMIERE(ItemSortBy.PREMIERE_DATE, SortOrder.DESCENDING, "Erscheinungsdatum"),
	RATING(ItemSortBy.COMMUNITY_RATING, SortOrder.DESCENDING, "Bewertung"),
	OFFICIAL_RATING(ItemSortBy.OFFICIAL_RATING, SortOrder.ASCENDING, "Altersfreigabe"),
	PLAYED(ItemSortBy.DATE_PLAYED, SortOrder.DESCENDING, "Zuletzt gesehen"),
	RUNTIME(ItemSortBy.RUNTIME, SortOrder.ASCENDING, "Laufzeit"),
}

/** [played]: null = all, false = unwatched, true = watched. */
data class PsyLibraryFilter(val played: Boolean? = null, val favoritesOnly: Boolean = false)

data class PsyLibraryPage(val lines: List<PsyLibraryLine>, val total: Int)

const val PSY_LIBRARY_PAGE_SIZE = 100
private const val LOAD_AHEAD = 20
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
		else -> name
	}
	val trailing = when (kind) {
		PsyLineKind.MOVIE -> item.productionYear?.toString()
		PsyLineKind.COLLECTION -> item.childCount?.takeIf { it > 0 }?.let { if (it == 1) "1 Film" else "$it Filme" }
		PsyLineKind.SERIES -> if (level is PsyLibraryLevel.Person) "Serie" else watchedOfTotal(item.recursiveItemCount, item.userData?.unplayedItemCount)
		PsyLineKind.SEASON -> watchedOfTotal(item.childCount, item.userData?.unplayedItemCount)
		PsyLineKind.EPISODE -> if (level is PsyLibraryLevel.Person) item.seriesName else item.runTimeTicks?.let { "${Math.round(it.toDouble() / (60 * TICKS_PER_SECOND))} min" }
		PsyLineKind.FILE -> item.runTimeTicks?.let(::clock)
	}
	return PsyLibraryLine(
		item = item,
		title = title,
		trailing = trailing,
		watched = item.userData?.played == true,
		progress = progressOf(item),
		kind = kind,
		role = (level as? PsyLibraryLevel.Person)?.let { p -> item.people?.firstOrNull { it.id == p.person }?.role?.takeIf(String::isNotBlank) },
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
		is PsyLibraryLevel.Seasons, is PsyLibraryLevel.Episodes -> return null
	}
	return GetItemsRequest(
		parentId = parent,
		includeItemTypes = types,
		collapseBoxSetItems = collapse,
		recursive = level !is PsyLibraryLevel.Collection,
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
