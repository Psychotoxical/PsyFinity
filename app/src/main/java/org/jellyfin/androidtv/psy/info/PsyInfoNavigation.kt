package org.jellyfin.androidtv.psy.info

import org.jellyfin.androidtv.psy.library.PsyLibraryLevel
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

/** Where "Informationen" / OK leads for an item: series and seasons have no info page, the list shows it. */
sealed interface PsyInfoTarget {
	data class Info(val item: UUID) : PsyInfoTarget
	data class List(val level: PsyLibraryLevel, val label: String, val parentName: String?) : PsyInfoTarget
}

fun infoTarget(item: BaseItemDto): PsyInfoTarget = when (item.type) {
	BaseItemKind.SERIES -> PsyInfoTarget.List(PsyLibraryLevel.Seasons(item.id), "Serien", item.name)
	BaseItemKind.SEASON -> item.seriesId?.let { PsyInfoTarget.List(PsyLibraryLevel.Episodes(it, item.id), item.name.orEmpty(), item.seriesName) }
		?: PsyInfoTarget.Info(item.id)
	BaseItemKind.BOX_SET -> PsyInfoTarget.List(PsyLibraryLevel.Collection(item.id), "Filme", item.name)
	BaseItemKind.PERSON -> PsyInfoTarget.List(PsyLibraryLevel.Person(item.id), "Schauspieler", item.name)
	else -> PsyInfoTarget.Info(item.id)
}
