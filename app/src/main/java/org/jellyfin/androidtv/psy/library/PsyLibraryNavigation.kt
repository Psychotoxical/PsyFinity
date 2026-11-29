package org.jellyfin.androidtv.psy.library

import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.home.PsyMenuEntry
import org.jellyfin.androidtv.psy.home.PsyMenuKind
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.CollectionType
import java.util.UUID

/** List level a home menu entry opens. */
fun menuDestinationLevel(entry: PsyMenuEntry): PsyLibraryLevel = when (entry.kind) {
	PsyMenuKind.MOVIES -> PsyLibraryLevel.Movies(entry.view.id)
	PsyMenuKind.SHOWS -> PsyLibraryLevel.Shows(entry.view.id)
	PsyMenuKind.MUSIC -> PsyLibraryLevel.Artists(entry.view.id)
	PsyMenuKind.OTHER -> PsyLibraryLevel.Files(entry.view.id)
}

/** List a library opened from outside (Google TV row, deep link) starts with; null where PsyFinity has none yet. */
fun userViewLevel(view: BaseItemDto): PsyLibraryLevel? = when (view.collectionType) {
	CollectionType.MOVIES -> PsyLibraryLevel.Movies(view.id)
	CollectionType.TVSHOWS -> PsyLibraryLevel.Shows(view.id)
	CollectionType.MUSIC -> PsyLibraryLevel.Artists(view.id)
	CollectionType.LIVETV -> null
	else -> PsyLibraryLevel.Files(view.id)
}

/** Next level when OK is pressed on [line]; null when OK opens details or plays instead. */
fun childLevel(line: PsyLibraryLine, parent: PsyLibraryLevel): PsyLibraryLevel? = when (line.kind) {
	PsyLineKind.COLLECTION -> PsyLibraryLevel.Collection(line.item.id)
	PsyLineKind.ARTIST -> PsyLibraryLevel.ArtistAlbums(line.item.id)
	PsyLineKind.ALBUM -> PsyLibraryLevel.AlbumTracks(line.item.id)
	PsyLineKind.GENRE -> (parent as? PsyLibraryLevel.Genres)?.let { PsyLibraryLevel.GenreAlbums(it.view, line.item.id) }
	PsyLineKind.PLAYLIST -> PsyLibraryLevel.PlaylistTracks(line.item.id)
	PsyLineKind.FOLDER -> (parent as? PsyLibraryLevel.Folder)?.let { PsyLibraryLevel.Folder(it.view, line.item.id) }
	PsyLineKind.SERIES -> PsyLibraryLevel.Seasons(line.item.id)
	PsyLineKind.SEASON -> {
		val series = line.item.seriesId ?: (parent as? PsyLibraryLevel.Seasons)?.series
		series?.let { PsyLibraryLevel.Episodes(it, line.item.id) }
	}
	else -> null
}

/** Compact string for fragment arguments, e.g. "episodes:<series>:<season>". */
fun encodeLevel(level: PsyLibraryLevel): String = when (level) {
	is PsyLibraryLevel.Movies -> "movies:${level.view}"
	is PsyLibraryLevel.Collection -> "collection:${level.boxSet}"
	is PsyLibraryLevel.Shows -> "shows:${level.view}"
	is PsyLibraryLevel.Seasons -> "seasons:${level.series}"
	is PsyLibraryLevel.Episodes -> "episodes:${level.series}:${level.season}"
	is PsyLibraryLevel.Files -> "files:${level.view}"
	is PsyLibraryLevel.Folder -> "folder:${level.view}:${level.folder}"
	is PsyLibraryLevel.Person -> "person:${level.person}"
	is PsyLibraryLevel.Artists -> "artists:${level.view}"
	is PsyLibraryLevel.ArtistAlbums -> "artistalbums:${level.artist}"
	is PsyLibraryLevel.AlbumTracks -> "tracks:${level.album}"
	is PsyLibraryLevel.Albums -> "albums:${level.view}"
	is PsyLibraryLevel.Songs -> "songs:${level.view}"
	is PsyLibraryLevel.Genres -> "genres:${level.view}"
	is PsyLibraryLevel.GenreAlbums -> "genrealbums:${level.view}:${level.genre}"
	is PsyLibraryLevel.Playlists -> "playlists:${level.view}"
	is PsyLibraryLevel.PlaylistTracks -> "playlist:${level.playlist}"
}

fun decodeLevel(value: String): PsyLibraryLevel? = runCatching {
	val parts = value.split(':')
	val id = UUID.fromString(parts[1])
	when (parts[0]) {
		"movies" -> PsyLibraryLevel.Movies(id)
		"collection" -> PsyLibraryLevel.Collection(id)
		"shows" -> PsyLibraryLevel.Shows(id)
		"seasons" -> PsyLibraryLevel.Seasons(id)
		"episodes" -> PsyLibraryLevel.Episodes(id, UUID.fromString(parts[2]))
		"files" -> PsyLibraryLevel.Files(id)
		"folder" -> PsyLibraryLevel.Folder(id, UUID.fromString(parts[2]))
		"person" -> PsyLibraryLevel.Person(id)
		"artists" -> PsyLibraryLevel.Artists(id)
		"artistalbums" -> PsyLibraryLevel.ArtistAlbums(id)
		"tracks" -> PsyLibraryLevel.AlbumTracks(id)
		"albums" -> PsyLibraryLevel.Albums(id)
		"songs" -> PsyLibraryLevel.Songs(id)
		"genres" -> PsyLibraryLevel.Genres(id)
		"genrealbums" -> PsyLibraryLevel.GenreAlbums(id, UUID.fromString(parts[2]))
		"playlists" -> PsyLibraryLevel.Playlists(id)
		"playlist" -> PsyLibraryLevel.PlaylistTracks(id)
		else -> null
	}
}.getOrNull()

/** Next area of a music library in the side menu (Interpreten → Alben → Titel → Genres → Wiedergabelisten); null below the top level. */
fun nextArea(level: PsyLibraryLevel): PsyLibraryLevel? = when (level) {
	is PsyLibraryLevel.Artists -> PsyLibraryLevel.Albums(level.view)
	is PsyLibraryLevel.Albums -> PsyLibraryLevel.Songs(level.view)
	is PsyLibraryLevel.Songs -> PsyLibraryLevel.Genres(level.view)
	is PsyLibraryLevel.Genres -> PsyLibraryLevel.Playlists(level.view)
	is PsyLibraryLevel.Playlists -> PsyLibraryLevel.Artists(level.view)
	is PsyLibraryLevel.Files -> PsyLibraryLevel.Folder(level.view, level.view)
	is PsyLibraryLevel.Folder -> if (level.folder == level.view) PsyLibraryLevel.Files(level.view) else null
	else -> null
}

fun areaLabel(level: PsyLibraryLevel): String? = when (level) {
	is PsyLibraryLevel.Artists -> tr("Interpreten", "Artists")
	is PsyLibraryLevel.Albums -> tr("Alben", "Albums")
	is PsyLibraryLevel.Songs -> tr("Titel", "Songs")
	is PsyLibraryLevel.Genres -> "Genres"
	is PsyLibraryLevel.Playlists -> tr("Wiedergabelisten", "Playlists")
	is PsyLibraryLevel.Files -> tr("Alle Dateien", "All files")
	is PsyLibraryLevel.Folder -> if (level.folder == level.view) tr("Ordner", "Folders") else null
	else -> null
}

/** Library folder of a file list: the shortest parent folder among the files (files directly in it have it as parent). */
fun libraryRoot(paths: List<String>): String? = paths
	.map { it.replace('\\', '/').substringBeforeLast('/', "") }
	.filter { it.isNotEmpty() }
	.minByOrNull { it.length }
