package org.jellyfin.androidtv.psy.info

import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.library.PsyLibraryLevel
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

/** Where "Informationen" / OK leads for an item: series and seasons have no info page, the list shows it. */
sealed interface PsyInfoTarget {
	data class Info(val item: UUID) : PsyInfoTarget
	data class List(val level: PsyLibraryLevel, val label: String, val parentName: String?) : PsyInfoTarget

	/** Kinds PsyFinity has no page for yet (playlists, live TV, photos): the upstream details page. */
	data class Upstream(val item: UUID) : PsyInfoTarget
}

private val upstreamKinds = setOf(
	BaseItemKind.PLAYLIST,
	BaseItemKind.PROGRAM, BaseItemKind.TV_CHANNEL, BaseItemKind.TV_PROGRAM, BaseItemKind.LIVE_TV_PROGRAM, BaseItemKind.LIVE_TV_CHANNEL,
	BaseItemKind.PHOTO, BaseItemKind.PHOTO_ALBUM, BaseItemKind.BOOK, BaseItemKind.AUDIO_BOOK,
)

fun infoTarget(item: BaseItemDto): PsyInfoTarget = when (item.type) {
	BaseItemKind.SERIES -> PsyInfoTarget.List(PsyLibraryLevel.Seasons(item.id), tr("Serien", "Shows"), item.name)
	BaseItemKind.SEASON -> item.seriesId?.let { PsyInfoTarget.List(PsyLibraryLevel.Episodes(it, item.id), item.name.orEmpty(), item.seriesName) }
		?: PsyInfoTarget.Info(item.id)
	BaseItemKind.BOX_SET -> PsyInfoTarget.List(PsyLibraryLevel.Collection(item.id), tr("Filme", "Movies"), item.name)
	BaseItemKind.PERSON -> PsyInfoTarget.List(PsyLibraryLevel.Person(item.id), tr("Schauspieler", "Actors"), item.name)
	BaseItemKind.MUSIC_ARTIST -> PsyInfoTarget.List(PsyLibraryLevel.ArtistAlbums(item.id), tr("Musik", "Music"), item.name)
	BaseItemKind.MUSIC_ALBUM -> PsyInfoTarget.List(PsyLibraryLevel.AlbumTracks(item.id), item.albumArtist ?: tr("Musik", "Music"), item.name)
	// A single track has no page of its own: its album, where OK plays it.
	BaseItemKind.AUDIO -> item.albumId?.let { PsyInfoTarget.List(PsyLibraryLevel.AlbumTracks(it), item.albumArtist ?: tr("Musik", "Music"), item.album) }
		?: PsyInfoTarget.Upstream(item.id)
	in upstreamKinds -> PsyInfoTarget.Upstream(item.id)
	else -> PsyInfoTarget.Info(item.id)
}
