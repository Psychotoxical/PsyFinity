package org.jellyfin.androidtv.psy.seerr

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.psy.components.PsyLanguage
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.quickConnectApi
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val TIMEOUT_MS = 15_000
private const val REQUEST_PAGE = 100
private const val QUICK_CONNECT_POLL_MS = 1_000L
private const val QUICK_CONNECT_TRIES = 20
private const val SESSION_FILE = "psy_seerr"
private const val KEY_COOKIE = "cookie"
private const val KEY_SERVER = "server"
private const val KEY_ACCOUNT = "account"
private const val KEY_USER = "user"
private const val KEY_PERMISSIONS = "permissions"
private const val KEY_USER_ID = "user_id"

class PsySeerrException(val code: Int, message: String) : IOException(message)

@Serializable
private data class SeerrQuickConnect(val code: String, val secret: String)

@Serializable
private data class SeerrQuickConnectState(val authenticated: Boolean = false)

/**
 * Talks to Seerr as the signed-in Jellyfin user. The login runs over Jellyfin Quick Connect: Seerr hands out a code,
 * PsyFinity confirms it with its own Jellyfin session, so nobody types a password. The session cookie (30 days at Seerr)
 * stays in its own file, which is not backed up; when Seerr no longer accepts it, the login simply runs again.
 */
class PsySeerrClient(
	private val context: Context,
	private val userPreferences: UserPreferences,
	private val jellyfin: ApiClient,
	private val currentAccount: () -> String?,
) {
	private val session get() = context.getSharedPreferences(SESSION_FILE, Context.MODE_PRIVATE)

	val enabled: Boolean get() = userPreferences[UserPreferences.seerrEnabled] && baseUrl != null

	val baseUrl: String? get() = seerrBaseUrl(userPreferences[UserPreferences.seerrUrl])

	/** The signed-in Jellyfin account (server and user); a Seerr session is only valid for the one that opened it. */
	val account: String? get() = currentAccount()

	private val cookie: String?
		get() = session.getString(KEY_COOKIE, null)?.takeIf {
			session.getString(KEY_SERVER, null) == baseUrl && account != null && session.getString(KEY_ACCOUNT, null) == account
		}

	val signedIn: Boolean get() = cookie != null

	fun signOut() = session.edit {
		remove(KEY_COOKIE).remove(KEY_ACCOUNT).remove(KEY_USER).remove(KEY_PERMISSIONS).remove(KEY_USER_ID)
	}

	/** Signs out for good: wishes are switched off, otherwise the next check would sign in again. */
	fun disconnect() {
		signOut()
		userPreferences[UserPreferences.seerrEnabled] = false
	}

	/** Name, id and permissions of the Seerr user from the last sign-in, for the settings and the menu without a network call. */
	val userName: String? get() = session.getString(KEY_USER, null)?.takeIf { signedIn }
	val userId: Int? get() = session.getInt(KEY_USER_ID, -1).takeIf { it >= 0 && signedIn }
	val permissions: Int get() = if (signedIn) session.getInt(KEY_PERMISSIONS, 0) else 0

	/** Approving is offered when the user may manage requests and switched it on. */
	val approving: Boolean get() = userPreferences[UserPreferences.seerrApprove] && canManageRequests(permissions)

	/** Admins and request managers, who may also take back their approved wishes. */
	val manager: Boolean get() = canManageRequests(permissions)

	private fun remember(user: SeerrUser): SeerrUser {
		session.edit { putString(KEY_USER, user.name).putInt(KEY_PERMISSIONS, user.permissions).putInt(KEY_USER_ID, user.id) }
		return user
	}

	/** Seerr's public status: reachable and set up. */
	suspend fun reachable(): Boolean = runCatching { call("GET", "/api/v1/settings/public", auth = false).contains("\"initialized\":true") }.getOrDefault(false)

	/** Signs in over Quick Connect with the current Jellyfin user and returns the Seerr user. */
	suspend fun signIn(): SeerrUser {
		val signingIn = account ?: throw PsySeerrException(0, "No Jellyfin user")
		val start = seerrJson.decodeFromString<SeerrQuickConnect>(call("POST", "/api/v1/auth/jellyfin/quickconnect/initiate", auth = false))
		withContext(Dispatchers.IO) { jellyfin.quickConnectApi.authorizeQuickConnect(code = start.code) }
		repeat(QUICK_CONNECT_TRIES) {
			val state = seerrJson.decodeFromString<SeerrQuickConnectState>(
				call("GET", "/api/v1/auth/jellyfin/quickconnect/check?secret=${encode(start.secret)}", auth = false),
			)
			if (state.authenticated) {
				val body = buildJsonObject { put("secret", start.secret) }.toString()
				val (text, setCookie) = request("POST", "/api/v1/auth/jellyfin/quickconnect/authenticate", body, sendCookie = false)
				val newCookie = sessionCookie(setCookie) ?: throw PsySeerrException(0, "Seerr sent no session")
				if (account != signingIn) throw PsySeerrException(0, "The Jellyfin user changed during the sign-in")
				session.edit { putString(KEY_COOKIE, newCookie).putString(KEY_SERVER, baseUrl).putString(KEY_ACCOUNT, signingIn) }
				return remember(seerrJson.decodeFromString(text))
			}
			delay(QUICK_CONNECT_POLL_MS)
		}
		throw PsySeerrException(0, "Quick Connect was not confirmed")
	}

	suspend fun me(): SeerrUser = remember(seerrJson.decodeFromString(call("GET", "/api/v1/auth/me")))

	private val language get() = PsyLanguage.code

	suspend fun search(query: String, page: Int = 1): PsySeerrPage =
		parseSearch(call("GET", "/api/v1/search?query=${encode(query)}&page=$page&language=$language"))

	suspend fun trending(page: Int = 1): PsySeerrPage = parseSearch(call("GET", "/api/v1/discover/trending?page=$page&language=$language"))

	/** The user's own requests, newest first; with [all] (managers only) everybody's open ones. */
	suspend fun requests(all: Boolean, userId: Int?): List<PsySeerrWish> {
		val filter = if (all) "filter=pending" else "filter=all&requestedBy=${userId ?: 0}"
		val wishes = mutableListOf<PsySeerrWish>()
		var skip = 0
		do {
			val page = seerrJson.decodeFromString<SeerrRequestPage>(call("GET", "/api/v1/request?take=$REQUEST_PAGE&skip=$skip&sort=added&$filter"))
			wishes += page.results.mapNotNull(::wishOf)
			skip += REQUEST_PAGE
		} while (page.results.size == REQUEST_PAGE)
		// A wish added in between moves the others on by one.
		return wishes.distinctBy { it.requestId }
	}

	suspend fun movie(tmdbId: Int): SeerrMovieDetails = seerrJson.decodeFromString(call("GET", "/api/v1/movie/$tmdbId?language=$language"))

	suspend fun tv(tmdbId: Int): SeerrTvDetails = seerrJson.decodeFromString(call("GET", "/api/v1/tv/$tmdbId?language=$language"))

	suspend fun requestMovie(tmdbId: Int, quality: PsyWishQuality = PsyWishQuality()) {
		call("POST", "/api/v1/request", requestBody("movie", tmdbId, seasons = null, quality = quality))
	}

	suspend fun requestTv(tmdbId: Int, seasons: List<Int>, quality: PsyWishQuality = PsyWishQuality()) {
		call("POST", "/api/v1/request", requestBody("tv", tmdbId, seasons = seasons, quality = quality))
	}

	/**
	 * The quality choices for a wish of this kind: normal, and 4K where Seerr has a 4K server and the user may wish it.
	 * Profiles only for users whose choice Seerr takes; empty lists mean Seerr decides.
	 */
	suspend fun qualityVariants(isTv: Boolean): List<PsyQualityVariant> {
		val kind = if (isTv) "sonarr" else "radarr"
		val servers = orEmptyIfRefused { seerrJson.decodeFromString<List<SeerrService>>(call("GET", "/api/v1/service/$kind")) }
		val settings = parsePublicSettings(call("GET", "/api/v1/settings/public", auth = false))
		val with4k = canRequest4k(permissions, isTv) && (if (isTv) settings.series4kEnabled else settings.movie4kEnabled)
		val advanced = canRequestAdvanced(permissions)
		return listOfNotNull(false, true.takeIf { with4k }).map { is4k ->
			val server = pickServer(servers, is4k)
			val profiles = if (advanced && server != null) {
				orEmptyIfRefused { parseServiceDetails(call("GET", "/api/v1/service/$kind/${server.id}")).profiles }
			} else {
				emptyList()
			}
			PsyQualityVariant(is4k, server, profiles)
		}
	}

	/** Seerr answers, but not with the list: then there is nothing to pick. A lost connection is an error. */
	private inline fun <T> orEmptyIfRefused(load: () -> List<T>): List<T> = try {
		load()
	} catch (error: PsySeerrException) {
		if (error.code == 0) throw error
		emptyList()
	}

	suspend fun approve(requestId: Int) {
		call("POST", "/api/v1/request/$requestId/approve")
	}

	suspend fun decline(requestId: Int) {
		call("POST", "/api/v1/request/$requestId/decline")
	}

	/** Takes a wish back; Seerr allows it for the own waiting wishes, managers for any. */
	suspend fun withdraw(requestId: Int) {
		call("DELETE", "/api/v1/request/$requestId")
	}

	/** Seerr's "clear data" (managers only): forgets the title and its wishes, so it can be wished from scratch. */
	suspend fun clearMedia(mediaId: Int) {
		call("DELETE", "/api/v1/media/$mediaId")
	}

	/** One call with the session; when Seerr refuses it (expired, other server), signs in again once. */
	private suspend fun call(method: String, path: String, body: String? = null, auth: Boolean = true): String {
		if (!auth) return request(method, path, body, sendCookie = false).first
		if (cookie == null) signIn()
		return try {
			request(method, path, body, sendCookie = true).first
		} catch (error: PsySeerrException) {
			if (error.code != HttpURLConnection.HTTP_UNAUTHORIZED && error.code != HttpURLConnection.HTTP_FORBIDDEN) throw error
			signOut()
			signIn()
			request(method, path, body, sendCookie = true).first
		}
	}

	private suspend fun request(method: String, path: String, body: String?, sendCookie: Boolean): Pair<String, List<String>> =
		withContext(Dispatchers.IO) {
			val base = baseUrl ?: throw PsySeerrException(0, "No Seerr address")
			val connection = URL(base + path).openConnection() as HttpURLConnection
			try {
				connection.requestMethod = method
				connection.connectTimeout = TIMEOUT_MS
				connection.readTimeout = TIMEOUT_MS
				connection.instanceFollowRedirects = false
				connection.setRequestProperty("Accept", "application/json")
				if (sendCookie) cookie?.let { connection.setRequestProperty("Cookie", it) }
				if (body != null || method == "POST") {
					connection.doOutput = true
					connection.setRequestProperty("Content-Type", "application/json")
					connection.outputStream.use { it.write((body ?: "{}").toByteArray()) }
				}
				val code = connection.responseCode
				val text = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
				if (code !in 200..299) throw PsySeerrException(code, "Seerr $method ${path.substringBefore('?')}: $code")
				text to connection.headerFields.entries.filter { it.key.equals("Set-Cookie", ignoreCase = true) }.flatMap { it.value }
			} finally {
				connection.disconnect()
			}
		}

	private fun encode(value: String) = seerrQueryValue(value)
}
