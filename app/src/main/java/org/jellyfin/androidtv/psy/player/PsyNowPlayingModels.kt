package org.jellyfin.androidtv.psy.player

import org.jellyfin.androidtv.psy.library.clock
import org.jellyfin.playback.core.model.PlaybackOrder
import org.jellyfin.playback.core.model.RepeatMode
import org.jellyfin.sdk.model.api.BaseItemDto
import kotlin.time.Duration

/** Text below the cover on "Läuft gerade" (mockup 14). */
data class PsyNowPlayingInfo(val title: String, val artist: String?, val album: String?)

/** One line of the queue on the right. */
data class PsyQueueLine(val title: String, val artist: String?, val length: String?)

private fun artistOf(item: BaseItemDto): String? =
	item.artists?.firstOrNull()?.takeIf(String::isNotBlank)
		?: item.albumArtist?.takeIf(String::isNotBlank)
		?: item.albumArtists?.firstOrNull()?.name

fun nowPlayingInfo(item: BaseItemDto): PsyNowPlayingInfo = PsyNowPlayingInfo(
	title = item.name.orEmpty(),
	artist = artistOf(item),
	album = item.album?.takeIf(String::isNotBlank)?.let { album -> listOfNotNull(album, item.productionYear?.toString()).joinToString(" · ") },
)

fun queueLine(item: BaseItemDto): PsyQueueLine = PsyQueueLine(
	title = item.name.orEmpty(),
	artist = artistOf(item),
	length = item.runTimeTicks?.takeIf { it > 0 }?.let(::clock),
)

/** Line below the artist in the fullscreen player: year and first genre ("1994 · Rock"). */
fun fullscreenMeta(item: BaseItemDto): String? =
	listOfNotNull(item.productionYear?.toString(), item.genres?.firstOrNull()?.takeIf(String::isNotBlank))
		.joinToString(" · ").takeIf(String::isNotEmpty)

/** "Band – Song" for the next track in the fullscreen player. */
fun nextText(line: PsyQueueLine): String = listOfNotNull(line.artist, line.title).joinToString(" – ")

fun shuffleOn(order: PlaybackOrder): Boolean = order != PlaybackOrder.DEFAULT

fun repeatOn(mode: RepeatMode): Boolean = mode != RepeatMode.NONE

/** "1:05", "1:02:05". */
fun timeText(duration: Duration): String = clock(duration.inWholeSeconds.coerceAtLeast(0) * 10_000_000L)

/** What the middle panel of "Läuft gerade" shows. */
enum class PsyMiddle { LYRICS, ARTIST_IMAGE, TEXT }

/** Lyrics when wanted and there; the artist image when wanted or as stand-in for missing lyrics; the album text last. */
fun middleContent(showLyrics: Boolean, hasLyrics: Boolean, hasArtistImage: Boolean): PsyMiddle = when {
	hasLyrics && (showLyrics || !hasArtistImage) -> PsyMiddle.LYRICS
	hasArtistImage -> PsyMiddle.ARTIST_IMAGE
	else -> PsyMiddle.TEXT
}

/** The artist whose picture goes with a track: the album artist, else the first track artist. */
fun artistIdOf(item: BaseItemDto): java.util.UUID? =
	item.albumArtists?.firstOrNull()?.id ?: item.artistItems?.firstOrNull()?.id

/** Label above the player bar (Estuary help text): the focused button's name, nothing for the bar itself or outside. */
fun actionLabel(description: CharSequence?, insideBar: Boolean): String =
	if (insideBar) description?.toString()?.trim().orEmpty() else ""
