package org.jellyfin.androidtv.psy.seerr

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * Quality of a wish: the Radarr/Sonarr servers and quality profiles Seerr knows, and its 4K servers.
 * Rules as in Seerr's server/entity/MediaRequest.ts: profiles and servers only count for admins, request managers and
 * users with advanced requests; 4K needs the 4K right and a 4K server. Without servers in Seerr there is nothing to pick.
 */

private const val PERMISSION_ADMIN = 2
private const val PERMISSION_MANAGE_REQUESTS = 16
private const val PERMISSION_REQUEST_4K = 1024
private const val PERMISSION_REQUEST_4K_MOVIE = 2048
private const val PERMISSION_REQUEST_4K_TV = 4096
private const val PERMISSION_REQUEST_ADVANCED = 8192

fun canRequestAdvanced(permissions: Int): Boolean =
	permissions and (PERMISSION_ADMIN or PERMISSION_MANAGE_REQUESTS or PERMISSION_REQUEST_ADVANCED) != 0

fun canRequest4k(permissions: Int, isTv: Boolean): Boolean =
	permissions and (PERMISSION_ADMIN or PERMISSION_REQUEST_4K or if (isTv) PERMISSION_REQUEST_4K_TV else PERMISSION_REQUEST_4K_MOVIE) != 0

/** A Radarr or Sonarr server as Seerr lists it (/service/radarr, /service/sonarr). */
@Serializable
data class SeerrService(
	val id: Int,
	val name: String = "",
	val is4k: Boolean = false,
	val isDefault: Boolean = false,
	val activeDirectory: String? = null,
	val activeProfileId: Int? = null,
)

@Serializable
data class SeerrProfile(val id: Int, val name: String = "")

@Serializable
data class SeerrServiceDetails(val server: SeerrService, val profiles: List<SeerrProfile> = emptyList())

@Serializable
data class SeerrPublicSettings(val initialized: Boolean = false, val movie4kEnabled: Boolean = false, val series4kEnabled: Boolean = false)

fun parseServiceDetails(text: String): SeerrServiceDetails = seerrJson.decodeFromString(text)

fun parsePublicSettings(text: String): SeerrPublicSettings = seerrJson.decodeFromString(text)

/** The server a wish of this kind goes to: Seerr's default one, else the first. */
fun pickServer(servers: List<SeerrService>, is4k: Boolean): SeerrService? =
	servers.filter { it.is4k == is4k }.let { matching -> matching.firstOrNull { it.isDefault } ?: matching.firstOrNull() }

/** What the wish asks for; empty fields leave the choice to Seerr. */
data class PsyWishQuality(
	val is4k: Boolean = false,
	val serverId: Int? = null,
	val profileId: Int? = null,
	val rootFolder: String? = null,
)

/** One choice in the wish dialog: normal or 4K, with the profiles of its server (empty: nothing to pick). */
data class PsyQualityVariant(val is4k: Boolean, val server: SeerrService?, val profiles: List<SeerrProfile>)

/** The wish for the picked variant: with profiles to pick, also server, profile and folder; else only 4K or not. */
fun qualityFor(variant: PsyQualityVariant, profileId: Int?): PsyWishQuality =
	if (variant.profiles.isEmpty() || variant.server == null) PsyWishQuality(is4k = variant.is4k)
	else PsyWishQuality(is4k = variant.is4k, serverId = variant.server.id, profileId = profileId ?: defaultProfile(variant), rootFolder = variant.server.activeDirectory)

/** Seerr's default profile of the server, else the first one. */
fun defaultProfile(variant: PsyQualityVariant): Int? =
	variant.profiles.firstOrNull { it.id == variant.server?.activeProfileId }?.id ?: variant.profiles.firstOrNull()?.id

/** The body of POST /api/v1/request. */
fun requestBody(mediaType: String, tmdbId: Int, seasons: List<Int>?, quality: PsyWishQuality): String = buildJsonObject {
	put("mediaType", mediaType)
	put("mediaId", tmdbId)
	if (seasons != null) put("seasons", JsonArray(seasons.map(::JsonPrimitive)))
	if (quality.is4k) put("is4k", true)
	quality.serverId?.let { put("serverId", it) }
	quality.profileId?.let { put("profileId", it) }
	quality.rootFolder?.let { put("rootFolder", it) }
}.toString()
