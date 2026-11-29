package org.jellyfin.androidtv.psy.home

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.androidtv.data.repository.UserViewsRepository
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.androidtv.psy.library.artistsQuery
import org.jellyfin.sdk.api.client.extensions.artistsApi
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.request.GetItemsRequest
import org.jellyfin.sdk.model.api.request.GetLatestMediaRequest
import org.jellyfin.sdk.model.api.request.GetNextUpRequest
import org.jellyfin.sdk.model.api.request.GetResumeItemsRequest
import java.time.Instant
import java.time.LocalDateTime

/** Loads everything the Psy home screen shows. */
class PsyHomeRepository(
	private val api: ApiClient,
	private val userViewsRepository: UserViewsRepository,
	private val userPreferences: UserPreferences,
) {
	suspend fun loadMenuOnly(): List<PsyMenuEntry> = buildMenu(userViewsRepository.views.first())

	suspend fun load(texts: PsyHomeTexts = PsyHomeTexts.forLocale()): PsyHomeData = withContext(Dispatchers.IO) {
		coroutineScope {
			val menu = loadMenuOnly()
			val resume = async { loadResume() }
			val nextUp = async { loadNextUp() }
			val latest = async { loadLatest(menu) }
			val now = Instant.now()
			PsyHomeData(
				menu = menu,
				continueWatching = continueLines(resume.await(), nextUp.await(), now, texts = texts),
				latest = latestLines(latest.await(), now, texts = texts),
			)
		}
	}

	/** Counter lines under the menu entries, e.g. "192 · 37 ungesehen". Failures leave the entry without summary. */
	suspend fun loadSummaries(menu: List<PsyMenuEntry>, texts: PsyHomeTexts = PsyHomeTexts.forLocale()): List<PsyMenuEntry> =
		withContext(Dispatchers.IO) {
			menu.map { entry ->
				val summary = try {
					when (entry.kind) {
						PsyMenuKind.MOVIES -> {
							val total = count(entry.view, BaseItemKind.MOVIE, null)
							val unwatched = count(entry.view, BaseItemKind.MOVIE, false)
							texts.movieSummary(total, unwatched)
						}
						PsyMenuKind.SHOWS -> texts.showSummary(count(entry.view, BaseItemKind.SERIES, null))
						PsyMenuKind.MUSIC -> texts.musicSummary(
							api.artistsApi.getAlbumArtists(artistsQuery(entry.view.id, 0, 0)).content.totalRecordCount,
							count(entry.view, BaseItemKind.MUSIC_ALBUM, null),
						)
						PsyMenuKind.OTHER -> texts.fileSummary(count(entry.view, null, null))
					}
				} catch (error: CancellationException) {
					throw error
				} catch (error: Exception) {
					null
				}
				entry.copy(summary = summary)
			}
		}

	/** Counts items below [view]; without [kind] it counts playable files (videos, movies, music videos). */
	private suspend fun count(view: BaseItemDto, kind: BaseItemKind?, played: Boolean?): Int =
		api.itemsApi.getItems(
			GetItemsRequest(
				parentId = view.id,
				recursive = true,
				includeItemTypes = if (kind != null) setOf(kind) else fileKinds,
				isPlayed = played,
				limit = 0,
				enableTotalRecordCount = true,
			)
		).content.totalRecordCount

	private suspend fun loadResume(): List<BaseItemDto> = api.itemsApi.getResumeItems(
		GetResumeItemsRequest(
			limit = PSY_HOME_LIST_LIMIT,
			fields = ItemRepository.browseFields,
			imageTypeLimit = 1,
			enableTotalRecordCount = false,
			mediaTypes = setOf(MediaType.VIDEO),
			excludeItemTypes = setOf(BaseItemKind.AUDIO_BOOK),
		)
	).content.items

	private suspend fun loadNextUp(): List<BaseItemDto> {
		val maxDays = userPreferences[UserPreferences.homeNextUpMaxDays]
		val cutoff = maxDays.takeIf { it > 0 }?.let { LocalDateTime.now().minusDays(it.toLong()) }
		return api.tvShowsApi.getNextUp(
			GetNextUpRequest(
				limit = PSY_HOME_LIST_LIMIT,
				imageTypeLimit = 1,
				enableResumable = false,
				fields = ItemRepository.browseFields,
				nextUpDateCutoff = cutoff,
			)
		).content.items
	}

	private suspend fun loadLatest(menu: List<PsyMenuEntry>): List<BaseItemDto> = menu
		.filter { it.kind == PsyMenuKind.MOVIES || it.kind == PsyMenuKind.SHOWS }
		.flatMap { entry ->
			api.userLibraryApi.getLatestMedia(
				GetLatestMediaRequest(
					parentId = entry.view.id,
					fields = ItemRepository.browseFields + ItemFields.DATE_LAST_MEDIA_ADDED,
					imageTypeLimit = 1,
					groupItems = true,
					limit = PSY_HOME_LIST_LIMIT,
				)
			).content
		}
		.let(::latestOrder)

	private companion object {
		val fileKinds = setOf(BaseItemKind.VIDEO, BaseItemKind.MOVIE, BaseItemKind.MUSIC_VIDEO)
	}
}
