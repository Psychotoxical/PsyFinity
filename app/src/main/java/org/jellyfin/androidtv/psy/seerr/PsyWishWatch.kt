package org.jellyfin.androidtv.psy.seerr

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber

private const val SEEN_FILE = "psy_seerr_seen"

/** Checking interval of the menu entry "Wünsche". */
const val PSY_WISH_CHECK_MS = 5 * 60 * 1000L

/** What is new on the wishes page: open wishes for approvers, arrived own wishes for everybody (request ids). */
data class PsyWishNews(val open: Set<Int> = emptySet(), val mine: Set<Int> = emptySet()) {
	val any: Boolean get() = open.isNotEmpty() || mine.isNotEmpty()
}

private fun arrived(wishes: List<PsySeerrWish>): Set<Int> =
	wishes.filter { it.state == PsyWishState.AVAILABLE || it.state == PsyWishState.PARTLY }.map { it.requestId }.toSet()

/**
 * Lights the green dot behind "Wünsche": asks Seerr now and then and compares with what the viewer has already seen.
 * What was seen is kept per Seerr server and user, so a wish counts as new only once.
 */
class PsyWishWatch(private val context: Context, private val client: PsySeerrClient) {
	private val prefs get() = context.getSharedPreferences(SEEN_FILE, Context.MODE_PRIVATE)

	private val _news = MutableStateFlow(PsyWishNews())
	val news: StateFlow<PsyWishNews> = _news.asStateFlow()

	private fun key(area: PsyWishArea) = "${area.name}|${client.baseUrl}|${client.userId}"

	private fun seen(area: PsyWishArea): Set<Int>? =
		prefs.getStringSet(key(area), null)?.mapNotNull(String::toIntOrNull)?.toSet()

	private fun remember(area: PsyWishArea, ids: Set<Int>) = prefs.edit { putStringSet(key(area), ids.map(Int::toString).toSet()) }

	private var newsOf: String? = null

	/** Asks Seerr; on errors the last news of this user stay. */
	suspend fun check() {
		if (newsOf != client.account) _news.value = PsyWishNews()
		newsOf = client.account
		if (!client.enabled) {
			_news.value = PsyWishNews()
			return
		}
		try {
			val open = if (client.approving) client.requests(all = true, userId = null).map { it.requestId }.toSet() else emptySet()
			val mine = arrived(client.requests(all = false, userId = client.userId ?: client.me().id))
			// The first check takes the titles already there as seen.
			if (seen(PsyWishArea.MINE) == null) remember(PsyWishArea.MINE, mine)
			_news.value = PsyWishNews(
				open = freshWishes(open, seen(PsyWishArea.OPEN), newWhenUnseen = true),
				mine = freshWishes(mine, seen(PsyWishArea.MINE), newWhenUnseen = false),
			)
		} catch (error: CancellationException) {
			throw error
		} catch (error: Exception) {
			Timber.w(error, "Seerr check failed")
		}
	}

	/** The page showed [area] with [wishes]: returns the request ids new to the viewer and counts them as seen. */
	fun look(area: PsyWishArea, wishes: List<PsySeerrWish>): Set<Int> {
		val ids = when (area) {
			PsyWishArea.OPEN -> wishes.map { it.requestId }.toSet()
			PsyWishArea.MINE -> arrived(wishes)
			else -> return emptySet()
		}
		val fresh = freshWishes(ids, seen(area), newWhenUnseen = area == PsyWishArea.OPEN)
		remember(area, ids)
		_news.value = when (area) {
			PsyWishArea.OPEN -> _news.value.copy(open = emptySet())
			else -> _news.value.copy(mine = emptySet())
		}
		return fresh
	}
}
