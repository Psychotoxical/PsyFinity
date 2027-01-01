package org.jellyfin.androidtv.psy.library

import org.jellyfin.androidtv.psy.components.noAnswer
import org.jellyfin.androidtv.psy.components.showNote
import org.jellyfin.androidtv.psy.components.tr
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.data.repository.ItemMutationRepository
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.playback.MediaManager
import org.jellyfin.androidtv.util.PlaybackHelper
import org.jellyfin.androidtv.util.apiclient.Response
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.androidtv.util.playFirstUnwatchedItem
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.UpdateUserItemDataDto
import timber.log.Timber

enum class PsyContextAction { RESUME, PLAY, FROM_START, NEXT_UP, FIRST_UNWATCHED, SHUFFLE, DETAILS, MARK_PLAYED, MARK_UNPLAYED, FAVORITE_ADD, FAVORITE_REMOVE, REMOVE_FROM_CONTINUE, QUEUE, INSTANT_MIX }

private val containerKinds = setOf(BaseItemKind.SERIES, BaseItemKind.SEASON, BaseItemKind.BOX_SET)
private val musicKinds = setOf(BaseItemKind.MUSIC_ARTIST, BaseItemKind.MUSIC_ALBUM, BaseItemKind.AUDIO, BaseItemKind.PLAYLIST)

/** Entries of the context menu (OK long press) for [item]; [inContinueList] adds "remove from continue watching". */
fun contextActions(item: BaseItemDto, inContinueList: Boolean, isFile: Boolean = false, withDetails: Boolean = true): List<PsyContextAction> = buildList {
	if (item.type == BaseItemKind.MUSIC_GENRE) {
		// The player cannot play a genre itself; the server builds an instant mix from it.
		add(PsyContextAction.INSTANT_MIX)
		add(if (item.userData?.isFavorite == true) PsyContextAction.FAVORITE_REMOVE else PsyContextAction.FAVORITE_ADD)
		return@buildList
	}
	if (item.type in musicKinds) {
		// Music: OK already opens the next list, so no "Informationen"; played marks mean nothing for songs.
		add(PsyContextAction.PLAY)
		if (item.type != BaseItemKind.AUDIO) add(PsyContextAction.SHUFFLE)
		add(PsyContextAction.QUEUE)
		add(PsyContextAction.INSTANT_MIX)
		add(if (item.userData?.isFavorite == true) PsyContextAction.FAVORITE_REMOVE else PsyContextAction.FAVORITE_ADD)
		return@buildList
	}
	val position = item.userData?.playbackPositionTicks ?: 0
	val resumable = position > 0 && item.type !in containerKinds
	if (resumable) {
		add(PsyContextAction.RESUME)
		add(PsyContextAction.FROM_START)
	} else {
		if (item.type == BaseItemKind.SERIES) add(PsyContextAction.NEXT_UP)
		add(PsyContextAction.PLAY)
		// As the upstream play menu for series, seasons and collections (KeyProcessor.createPlayMenu).
		if (item.type == BaseItemKind.SERIES || item.type == BaseItemKind.SEASON) add(PsyContextAction.FIRST_UNWATCHED)
		if (item.type in containerKinds) add(PsyContextAction.SHUFFLE)
	}
	// Files have no info page; on the info page itself "Informationen" would open the same page again.
	if (!isFile && withDetails) add(PsyContextAction.DETAILS)
	add(if (item.userData?.played == true) PsyContextAction.MARK_UNPLAYED else PsyContextAction.MARK_PLAYED)
	add(if (item.userData?.isFavorite == true) PsyContextAction.FAVORITE_REMOVE else PsyContextAction.FAVORITE_ADD)
	if (inContinueList && resumable) add(PsyContextAction.REMOVE_FROM_CONTINUE)
}

fun contextLabel(action: PsyContextAction, positionTicks: Long): String = when (action) {
	PsyContextAction.RESUME -> tr("Fortsetzen ab ${clock(positionTicks)}", "Resume from ${clock(positionTicks)}")
	PsyContextAction.PLAY -> tr("Abspielen", "Play")
	PsyContextAction.FROM_START -> tr("Von vorn abspielen", "Play from start")
	PsyContextAction.NEXT_UP -> tr("Nächste Folge abspielen", "Play next episode")
	PsyContextAction.FIRST_UNWATCHED -> tr("Erste ungesehene Folge", "First unwatched episode")
	PsyContextAction.SHUFFLE -> tr("Zufällig abspielen", "Shuffle")
	PsyContextAction.DETAILS -> tr("Informationen", "Information")
	PsyContextAction.MARK_PLAYED -> tr("Als gesehen markieren", "Mark as watched")
	PsyContextAction.MARK_UNPLAYED -> tr("Als ungesehen markieren", "Mark as unwatched")
	PsyContextAction.FAVORITE_ADD -> tr("Zu Favoriten", "Add to favorites")
	PsyContextAction.FAVORITE_REMOVE -> tr("Aus Favoriten entfernen", "Remove from favorites")
	PsyContextAction.REMOVE_FROM_CONTINUE -> tr("Aus Weiterschauen entfernen", "Remove from continue watching")
	PsyContextAction.QUEUE -> tr("Zur Warteschlange", "Add to queue")
	PsyContextAction.INSTANT_MIX -> "Instant Mix"
}

/** Runs a context menu action. Returns true when lists showing [item] should reload. */
class PsyContextActionRunner(
	private val api: ApiClient,
	private val itemMutationRepository: ItemMutationRepository,
	private val playbackHelper: PlaybackHelper,
	private val navigationRepository: NavigationRepository,
	private val mediaManager: MediaManager,
) {
	// getItemsToPlay only has the old callback interface.
	@Suppress("DEPRECATION")
	private fun queueAll(item: BaseItemDto, context: Context) =
		playbackHelper.getItemsToPlay(context, item, false, false, object : Response<List<BaseItemDto>>() {
			override fun onResponse(response: List<BaseItemDto>) =
				if (response.isEmpty()) showNote(context, tr("Nichts zum Abspielen gefunden", "Nothing to play"))
				else mediaManager.addToAudioQueue(response)

			override fun onError(exception: Exception) {
				Timber.w(exception, "Failed to load the items for the queue")
				showNote(context, noAnswer())
			}
		})

	suspend fun run(action: PsyContextAction, item: BaseItemDto, context: Context): Boolean = when (action) {
		PsyContextAction.RESUME -> {
			// Upstream computes the resume point (minus the preroll setting) itself.
			playbackHelper.retrieveAndPlay(listOf(item.id), false, null, null, context)
			false
		}
		PsyContextAction.PLAY -> {
			if (item.type in containerKinds || item.type in musicKinds) playbackHelper.retrieveAndPlay(item.id, false, context)
			else playbackHelper.retrieveAndPlay(listOf(item.id), false, 0L, null, context)
			false
		}
		PsyContextAction.FROM_START -> {
			playbackHelper.retrieveAndPlay(listOf(item.id), false, 0L, null, context)
			false
		}
		PsyContextAction.NEXT_UP -> {
			// The episode Jellyfin suggests next (resume point included), as "Weiterschauen" on the home screen.
			val next = withContext(Dispatchers.IO) {
				api.tvShowsApi.getNextUp(seriesId = item.id, limit = 1).content.items.firstOrNull()
			}
			if (next != null) playbackHelper.retrieveAndPlay(listOf(next.id), false, null, null, context)
			else playbackHelper.retrieveAndPlay(item.id, false, context)
			false
		}
		PsyContextAction.FIRST_UNWATCHED -> {
			(context as? androidx.fragment.app.FragmentActivity)?.playFirstUnwatchedItem(item.id)
			false
		}
		PsyContextAction.SHUFFLE -> {
			playbackHelper.retrieveAndPlay(item.id, true, context)
			false
		}
		PsyContextAction.DETAILS -> {
			navigationRepository.navigate(Destinations.psyOpen(item))
			false
		}
		PsyContextAction.MARK_PLAYED, PsyContextAction.MARK_UNPLAYED -> {
			itemMutationRepository.setPlayed(item.id, action == PsyContextAction.MARK_PLAYED)
			true
		}
		PsyContextAction.FAVORITE_ADD, PsyContextAction.FAVORITE_REMOVE -> {
			itemMutationRepository.setFavorite(item.id, action == PsyContextAction.FAVORITE_ADD)
			true
		}
		PsyContextAction.QUEUE -> {
			// Albums and artists queue all their tracks, as the upstream "add to queue".
			if (item.type == BaseItemKind.AUDIO) mediaManager.addToAudioQueue(listOf(item))
			else queueAll(item, context)
			false
		}
		PsyContextAction.INSTANT_MIX -> {
			playbackHelper.playInstantMix(context, item)
			false
		}
		PsyContextAction.REMOVE_FROM_CONTINUE -> {
			// Resetting the position is what removes an item from "continue watching" on the server.
			withContext(Dispatchers.IO) {
				api.itemsApi.updateItemUserData(itemId = item.id, data = UpdateUserItemDataDto(playbackPositionTicks = 0))
			}
			true
		}
	}
}
