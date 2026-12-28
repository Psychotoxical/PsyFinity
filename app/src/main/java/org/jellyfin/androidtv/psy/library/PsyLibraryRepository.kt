package org.jellyfin.androidtv.psy.library

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.artistsApi
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.musicGenresApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.androidtv.preference.LibraryPreferences
import org.jellyfin.androidtv.preference.PreferencesRepository
import org.jellyfin.preference.stringPreference
import java.util.UUID

/** Loads the pages of a library list and the details of the focused line. */
class PsyLibraryRepository(
	private val api: ApiClient,
	private val preferencesRepository: PreferencesRepository,
) {
	data class StoredOptions(val sort: PsyLibrarySort, val order: SortOrder, val filter: PsyLibraryFilter, val view: PsyLibraryView = PsyLibraryView.LIST)

	private suspend fun libraryPreferences(view: UUID): LibraryPreferences? {
		val displayId = api.userLibraryApi.getItem(itemId = view).content.displayPreferencesId ?: return null
		return preferencesRepository.loadLibraryPreferences(displayId)
	}

	/** Sort, order and filter stored for the library [level] belongs to (upstream library preferences on the server). */
	suspend fun loadOptions(level: PsyLibraryLevel): StoredOptions = withContext(Dispatchers.IO) {
		val default = StoredOptions(PsyLibrarySort.TITLE, PsyLibrarySort.TITLE.order, PsyLibraryFilter())
		val view = level.viewId() ?: return@withContext default
		val prefs = libraryPreferences(view) ?: return@withContext default
		val sort = sortFromStored(prefs[LibraryPreferences.sortBy], level)
		StoredOptions(
			sort = sort,
			order = orderFromStored(prefs[LibraryPreferences.sortBy], prefs[LibraryPreferences.sortOrder], sort),
			filter = PsyLibraryFilter(
				played = playedFromStored(prefs[playedFilterPreference], prefs[LibraryPreferences.filterUnwatchedOnly]),
				favoritesOnly = prefs[LibraryPreferences.filterFavoritesOnly],
			),
			view = viewFromStored(prefs[viewPreference], level),
		)
	}

	suspend fun saveOptions(level: PsyLibraryLevel, options: StoredOptions) = withContext(Dispatchers.IO) {
		val view = level.viewId() ?: return@withContext
		val prefs = libraryPreferences(view) ?: return@withContext
		prefs[LibraryPreferences.sortBy] = options.sort.sortBy
		prefs[LibraryPreferences.sortOrder] = options.order
		prefs[LibraryPreferences.filterUnwatchedOnly] = options.filter.played == false
		prefs[LibraryPreferences.filterFavoritesOnly] = options.filter.favoritesOnly
		prefs[playedFilterPreference] = playedToStored(options.filter.played)
		prefs[viewPreference] = options.view.name
		prefs.commit()
	}

	suspend fun page(
		level: PsyLibraryLevel,
		sort: PsyLibrarySort,
		filter: PsyLibraryFilter,
		startIndex: Int,
		order: SortOrder = sort.order,
		limit: Int = PSY_LIBRARY_PAGE_SIZE,
	): PsyLibraryPage =
		withContext(Dispatchers.IO) {
			val result = when (level) {
				is PsyLibraryLevel.Seasons -> api.tvShowsApi.getSeasons(
					seriesId = level.series,
					fields = psyLibraryFields,
					enableUserData = true,
				).content
				is PsyLibraryLevel.Episodes -> api.tvShowsApi.getEpisodes(
					seriesId = level.series,
					seasonId = level.season,
					fields = psyLibraryFields,
					enableUserData = true,
				).content
				is PsyLibraryLevel.Artists -> api.artistsApi.getAlbumArtists(artistsQuery(level.view, startIndex, limit)).content
				is PsyLibraryLevel.Genres -> api.musicGenresApi.getMusicGenres(genresQuery(level.view, startIndex, limit)).content
				else -> api.itemsApi.getItems(requireNotNull(libraryQuery(level, sort, filter, startIndex, order, limit))).content
			}
			PsyLibraryPage(
				lines = result.items.map { libraryLine(it, level) },
				total = result.totalRecordCount,
			)
		}

	/** Sort names of the whole list in its order. */
	suspend fun sortNames(level: PsyLibraryLevel, sort: PsyLibrarySort, filter: PsyLibraryFilter, order: SortOrder): List<String?> =
		withContext(Dispatchers.IO) {
			api.itemsApi.getItems(requireNotNull(sortNamesQuery(level, sort, filter, order))).content.items.map { it.sortName ?: it.name }
		}

	suspend fun item(id: UUID): BaseItemDto = withContext(Dispatchers.IO) { api.userLibraryApi.getItem(itemId = id).content }

	/** The focused item in full (getItem includes media sources and streams), for the flags at the bottom. */
	suspend fun details(item: BaseItemDto): BaseItemDto = withContext(Dispatchers.IO) {
		val full = api.userLibraryApi.getItem(itemId = item.id).content
		if (full.type != BaseItemKind.BOX_SET) return@withContext full
		// A collection has no streams; its left panel lists the movies instead.
		val movies = page(PsyLibraryLevel.Collection(item.id), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0).lines
			.map { it.item.name.orEmpty() to it.item.productionYear }
		full.copy(overview = collectionOverview(full.overview, movies))
	}
}

/** Own key next to upstream's library preferences: "all", "unwatched" or "watched". */
private val playedFilterPreference = stringPreference("PsyFilterPlayed", "")

/** Own key: the Estuary view of the library ("WALL", "SHIFT" …). */
private val viewPreference = stringPreference("PsyView", "")

/** Library view whose preferences hold the options; null for levels with a fixed order. */
fun PsyLibraryLevel.viewId(): UUID? = when (this) {
	is PsyLibraryLevel.Movies -> view
	is PsyLibraryLevel.Shows -> view
	is PsyLibraryLevel.Files -> view
	is PsyLibraryLevel.Albums -> view
	is PsyLibraryLevel.Songs -> view
	else -> null
}
