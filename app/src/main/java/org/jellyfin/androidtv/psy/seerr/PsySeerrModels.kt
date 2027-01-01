package org.jellyfin.androidtv.psy.seerr

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * Seerr (formerly Jellyseerr/Overseerr): wish list for movies and series next to Jellyfin.
 * Status numbers and permission bits as in Seerr's server/constants/media.ts and server/lib/permissions.ts.
 */

internal val seerrJson = Json { ignoreUnknownKeys = true; explicitNulls = false }

@Serializable
data class SeerrSeasonStatus(val seasonNumber: Int, val status: Int = 1, val status4k: Int = 1)

@Serializable
data class SeerrMediaInfo(
	val id: Int? = null,
	val status: Int = 1,
	val jellyfinMediaId: String? = null,
	val seasons: List<SeerrSeasonStatus> = emptyList(),
	/** Filled in movie and series details: the wishes of the title. */
	val requests: List<SeerrRequest> = emptyList(),
)

@Serializable
data class SeerrUser(
	val id: Int,
	val displayName: String? = null,
	val username: String? = null,
	val jellyfinUsername: String? = null,
	val email: String? = null,
	val permissions: Int = 0,
) {
	val name: String get() = listOf(displayName, jellyfinUsername, username, email).firstOrNull { !it.isNullOrBlank() }.orEmpty()
}

/** One search, trending or discover hit: a movie or a series. */
@Serializable
data class SeerrResult(
	val id: Int,
	val mediaType: String = "",
	val title: String? = null,
	val name: String? = null,
	val releaseDate: String? = null,
	val firstAirDate: String? = null,
	val overview: String? = null,
	val posterPath: String? = null,
	val backdropPath: String? = null,
	val voteAverage: Double? = null,
	val mediaInfo: SeerrMediaInfo? = null,
) {
	val isTv: Boolean get() = mediaType == "tv"
	val displayTitle: String get() = (if (isTv) name else title) ?: title ?: name.orEmpty()
	val year: String? get() = (if (isTv) firstAirDate else releaseDate)?.take(4)?.takeIf { it.length == 4 }
}

@Serializable
private data class SeerrSearchPage(val page: Int = 1, val totalPages: Int = 1, val results: List<SeerrResult> = emptyList())

data class PsySeerrPage(val page: Int, val totalPages: Int, val results: List<PsySeerrHit>)

/** A hit as the list shows it. */
data class PsySeerrHit(
	val tmdbId: Int,
	val isTv: Boolean,
	val title: String,
	val year: String?,
	val overview: String?,
	val posterPath: String?,
	val rating: Double?,
	val mediaInfo: SeerrMediaInfo?,
)

fun parseSearch(text: String): PsySeerrPage {
	val page = seerrJson.decodeFromString<SeerrSearchPage>(text)
	return PsySeerrPage(page.page, page.totalPages, page.results.filter { it.mediaType == "movie" || it.mediaType == "tv" }.map(::hitOf))
}

fun hitOf(result: SeerrResult) = PsySeerrHit(
	tmdbId = result.id,
	isTv = result.isTv,
	title = result.displayTitle,
	year = result.year,
	overview = result.overview?.takeIf(String::isNotBlank),
	posterPath = result.posterPath,
	rating = result.voteAverage?.takeIf { it > 0 },
	mediaInfo = result.mediaInfo,
)

@Serializable
data class SeerrRequestSeason(val seasonNumber: Int, val status: Int = 1)

@Serializable
data class SeerrRequest(
	val id: Int,
	val status: Int,
	val type: String? = null,
	val is4k: Boolean = false,
	val media: SeerrMediaInfo? = null,
	val requestedBy: SeerrUser? = null,
	val createdAt: String? = null,
	val seasons: List<SeerrRequestSeason> = emptyList(),
)

@Serializable
data class SeerrRequestMediaFull(
	val tmdbId: Int? = null,
	val mediaType: String? = null,
	val status: Int = 1,
	val status4k: Int = 1,
	val jellyfinMediaId: String? = null,
	val jellyfinMediaId4k: String? = null,
)

@Serializable
internal data class SeerrRequestRaw(
	val id: Int,
	val status: Int,
	val type: String? = null,
	val is4k: Boolean = false,
	val media: SeerrRequestMediaFull? = null,
	val requestedBy: SeerrUser? = null,
	val createdAt: String? = null,
	val seasons: List<SeerrRequestSeason> = emptyList(),
)

@Serializable
internal data class SeerrRequestPage(val results: List<SeerrRequestRaw> = emptyList())

/** A request as the list shows it; title and poster come from a details call. */
data class PsySeerrWish(
	val requestId: Int,
	val tmdbId: Int,
	val isTv: Boolean,
	val state: PsyWishState,
	val requestedBy: String?,
	val seasons: List<Int>,
	val jellyfinMediaId: String?,
	val is4k: Boolean = false,
)

internal fun wishOf(raw: SeerrRequestRaw): PsySeerrWish? {
	val media = raw.media ?: return null
	val tmdb = media.tmdbId ?: return null
	// A 4K wish follows the 4K copy of the title.
	val status = if (raw.is4k) media.status4k else media.status
	val jellyfinId = if (raw.is4k) media.jellyfinMediaId4k ?: media.jellyfinMediaId else media.jellyfinMediaId
	val request = SeerrRequest(raw.id, raw.status, raw.type, media = SeerrMediaInfo(status = status, jellyfinMediaId = jellyfinId))
	return PsySeerrWish(
		requestId = raw.id,
		tmdbId = tmdb,
		isTv = (raw.type ?: media.mediaType) == "tv",
		state = requestState(request),
		requestedBy = raw.requestedBy?.name?.takeIf(String::isNotBlank),
		seasons = raw.seasons.map { it.seasonNumber }.sorted(),
		jellyfinMediaId = jellyfinId,
		is4k = raw.is4k,
	)
}

fun parseRequests(text: String): List<PsySeerrWish> = seerrJson.decodeFromString<SeerrRequestPage>(text).results.mapNotNull(::wishOf)

@Serializable
data class SeerrSeason(val seasonNumber: Int, val name: String? = null, val episodeCount: Int? = null)

@Serializable
data class SeerrTvDetails(
	val id: Int,
	val name: String? = null,
	val overview: String? = null,
	val posterPath: String? = null,
	val firstAirDate: String? = null,
	val voteAverage: Double? = null,
	val seasons: List<SeerrSeason> = emptyList(),
	val mediaInfo: SeerrMediaInfo? = null,
)

@Serializable
data class SeerrMovieDetails(
	val id: Int,
	val title: String? = null,
	val overview: String? = null,
	val posterPath: String? = null,
	val releaseDate: String? = null,
	val voteAverage: Double? = null,
	val runtime: Int? = null,
	val mediaInfo: SeerrMediaInfo? = null,
)

/** What the list says about a title (chip in the line). */
enum class PsyWishState { WISHABLE, REQUESTED, APPROVED, PARTLY, AVAILABLE, DECLINED, FAILED, BLOCKED, GONE }

fun wishState(info: SeerrMediaInfo?): PsyWishState = when (info?.status) {
	2 -> PsyWishState.REQUESTED
	3 -> PsyWishState.APPROVED
	4 -> PsyWishState.PARTLY
	5 -> PsyWishState.AVAILABLE
	6 -> PsyWishState.BLOCKED
	else -> PsyWishState.WISHABLE
}

/** Request status 1 pending, 2 approved, 3 declined, 4 failed, 5 completed; an approved one shows how far the media is. */
fun requestState(request: SeerrRequest): PsyWishState = when (request.status) {
	1 -> PsyWishState.REQUESTED
	3 -> PsyWishState.DECLINED
	4 -> PsyWishState.FAILED
	else -> when (wishState(request.media)) {
		PsyWishState.AVAILABLE -> PsyWishState.AVAILABLE
		PsyWishState.PARTLY -> PsyWishState.PARTLY
		else -> PsyWishState.APPROVED
	}
}

private const val PERMISSION_ADMIN = 2
private const val PERMISSION_MANAGE_REQUESTS = 16
private const val PERMISSION_REQUEST = 32
private const val PERMISSION_REQUEST_MOVIE = 262144
private const val PERMISSION_REQUEST_TV = 524288

fun canManageRequests(permissions: Int): Boolean = permissions and (PERMISSION_ADMIN or PERMISSION_MANAGE_REQUESTS) != 0

fun canRequest(permissions: Int): Boolean =
	permissions and (PERMISSION_ADMIN or PERMISSION_REQUEST or PERMISSION_REQUEST_MOVIE or PERMISSION_REQUEST_TV) != 0

/** Status of each regular season (specials left out), from what Seerr knows about the normal or the 4K copies. */
fun seasonStates(tv: SeerrTvDetails, is4k: Boolean = false): Map<Int, PsyWishState> {
	val known = tv.mediaInfo?.seasons.orEmpty().associate { it.seasonNumber to if (is4k) it.status4k else it.status }
	// Seasons of running wishes (not declined, not finished) count as wished, as Seerr counts them; 4K wishes apart.
	val wished = tv.mediaInfo?.requests.orEmpty()
		.filter { it.is4k == is4k && (it.status == 1 || it.status == 2) }
		.flatMap { request -> request.seasons.map { it.seasonNumber to if (request.status == 1) PsyWishState.REQUESTED else PsyWishState.APPROVED } }
		.toMap()
	return tv.seasons.map { it.seasonNumber }.filter { it > 0 }.sorted().associateWith { number ->
		val state = wishState(SeerrMediaInfo(status = known[number] ?: 1))
		if (state == PsyWishState.WISHABLE) wished[number] ?: state else state
	}
}

/** The seasons of a series, apart for both qualities: what is there in one can still be wished in the other. */
data class PsySeasonStates(val normal: Map<Int, PsyWishState>, val in4k: Map<Int, PsyWishState>) {
	fun of(is4k: Boolean) = if (is4k) in4k else normal
}

fun parseTvDetails(text: String): SeerrTvDetails = seerrJson.decodeFromString(text)

/** Seasons that can still be wished: neither on the server nor asked for. */
fun wishableSeasons(tv: SeerrTvDetails): List<Int> = seasonStates(tv).filterValues { it == PsyWishState.WISHABLE }.keys.toList()

fun posterUrl(path: String?): String? = path?.takeIf(String::isNotBlank)?.let { "https://image.tmdb.org/t/p/w500$it" }

/** The base address as typed in the settings: scheme added, trailing slash and API path removed. */
fun seerrBaseUrl(input: String): String? {
	var url = input.trim().trimEnd('/')
	if (url.isEmpty()) return null
	if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) url = "http://$url"
	url = url.removeSuffix("/api/v1").trimEnd('/')
	return url
}

/** The session cookie ("connect.sid=…") from the Set-Cookie headers of the login answer. */
fun sessionCookie(setCookie: List<String>): String? =
	setCookie.map { it.substringBefore(';').trim() }.firstOrNull { it.startsWith("connect.sid=") }

/** Seerr keeps Jellyfin ids without dashes. */
fun jellyfinUuid(id: String?): java.util.UUID? {
	val hex = id?.replace("-", "")?.takeIf { it.length == 32 && it.all { c -> c.isDigit() || c.lowercaseChar() in 'a'..'f' } } ?: return null
	return java.util.UUID.fromString("${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20)}")
}

/** MORE: own series wish, asks between more seasons and taking it back. REWISH/GONE_NOTE: title gone from Jellyfin. */
enum class PsyWishAction { OPEN, WISH, DECIDE, WITHDRAW, MORE, REWISH, GONE_NOTE, NONE }

private fun PsyWishState.wished() = this == PsyWishState.REQUESTED || this == PsyWishState.APPROVED

/**
 * What OK does on a line. Titles on the server open their info page (found in Jellyfin by the TMDB id when Seerr has no
 * Jellyfin id). An own wish can be taken back while it waits; managers may take back any of their own, as Seerr allows.
 * A wished series takes more seasons as a new wish. A title gone from Jellyfin can be reset and wished again only by
 * managers (Seerr's "clear data"); the others wait for Seerr's daily availability sync.
 */
fun lineAction(state: PsyWishState, approving: Boolean, area: PsyWishArea, manager: Boolean = false, isTv: Boolean = false): PsyWishAction = when {
	area == PsyWishArea.OPEN && approving && state == PsyWishState.REQUESTED -> PsyWishAction.DECIDE
	state == PsyWishState.GONE -> if (manager) PsyWishAction.REWISH else PsyWishAction.GONE_NOTE
	area == PsyWishArea.MINE -> when {
		state == PsyWishState.AVAILABLE || state == PsyWishState.PARTLY -> PsyWishAction.OPEN
		isTv && state.wished() -> PsyWishAction.MORE
		canWithdraw(state, manager) -> PsyWishAction.WITHDRAW
		else -> PsyWishAction.NONE
	}
	state == PsyWishState.WISHABLE || state == PsyWishState.PARTLY -> PsyWishAction.WISH
	isTv && state.wished() -> PsyWishAction.WISH
	state == PsyWishState.AVAILABLE -> PsyWishAction.OPEN
	else -> PsyWishAction.NONE
}

/** Seerr lets everybody take back a waiting wish of their own, managers any. */
fun canWithdraw(state: PsyWishState, manager: Boolean): Boolean = state == PsyWishState.REQUESTED || manager

/** What Seerr says, checked against Jellyfin: "available" without the title in Jellyfin is gone. Null: not checked. */
fun libraryState(state: PsyWishState, inLibrary: Boolean?): PsyWishState =
	if ((state == PsyWishState.AVAILABLE || state == PsyWishState.PARTLY) && inLibrary == false) PsyWishState.GONE else state

/** Query values with %20 for spaces: Seerr refuses a search with "+" between the words. */
fun seerrQueryValue(value: String): String = java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

/** Whether a Jellyfin title carries this TMDB id (provider keys come as "Tmdb"). */
fun matchesTmdb(providerIds: Map<String, String?>?, tmdbId: Int): Boolean =
	providerIds.orEmpty().any { (key, value) -> key.equals("tmdb", ignoreCase = true) && value?.trim() == tmdbId.toString() }

/**
 * Wishes that are new to the viewer: everything in [current] not [seen] yet. With no record yet, open wishes all count
 * as new ([newWhenUnseen]), arrived ones do not, so the first check does not light up for old titles.
 */
fun freshWishes(current: Set<Int>, seen: Set<Int>?, newWhenUnseen: Boolean): Set<Int> = when {
	seen != null -> current - seen
	newWhenUnseen -> current
	else -> emptySet()
}
