package org.jellyfin.androidtv.psy.library

import org.jellyfin.androidtv.psy.home.PsyMenuEntry
import org.jellyfin.androidtv.psy.home.PsyMenuKind
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.CollectionType
import java.util.UUID

/** List level a home menu entry opens. */
fun menuDestinationLevel(entry: PsyMenuEntry): PsyLibraryLevel = when (entry.kind) {
	PsyMenuKind.MOVIES -> PsyLibraryLevel.Movies(entry.view.id)
	PsyMenuKind.SHOWS -> PsyLibraryLevel.Shows(entry.view.id)
	PsyMenuKind.OTHER -> PsyLibraryLevel.Files(entry.view.id)
}

/** List a library opened from outside (Google TV row, deep link) starts with; null where PsyFinity has none yet. */
fun userViewLevel(view: BaseItemDto): PsyLibraryLevel? = when (view.collectionType) {
	CollectionType.MOVIES -> PsyLibraryLevel.Movies(view.id)
	CollectionType.TVSHOWS -> PsyLibraryLevel.Shows(view.id)
	CollectionType.MUSIC, CollectionType.LIVETV -> null
	else -> PsyLibraryLevel.Files(view.id)
}

/** Next level when OK is pressed on [line]; null when OK opens details or plays instead. */
fun childLevel(line: PsyLibraryLine, parent: PsyLibraryLevel): PsyLibraryLevel? = when (line.kind) {
	PsyLineKind.COLLECTION -> PsyLibraryLevel.Collection(line.item.id)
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
	is PsyLibraryLevel.Person -> "person:${level.person}"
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
		"person" -> PsyLibraryLevel.Person(id)
		else -> null
	}
}.getOrNull()

/** Library folder of a file list: the shortest parent folder among the files (files directly in it have it as parent). */
fun libraryRoot(paths: List<String>): String? = paths
	.map { it.replace('\\', '/').substringBeforeLast('/', "") }
	.filter { it.isNotEmpty() }
	.minByOrNull { it.length }
