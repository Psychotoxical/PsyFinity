package org.jellyfin.androidtv.psy.library

import org.jellyfin.androidtv.psy.components.tr

/** How a library list is shown: the Estuary list plus the seven other Estuary views (designs 15–21). */
enum class PsyLibraryView(private val de: String, val columns: Int = 1, val row: Boolean = false, private val en: String = de) {
	LIST("Liste", en = "List"),
	WIDE_LIST("WideList"),
	INFO_WALL("InfoWall", columns = 4),
	WALL("Wall", columns = 6),
	POSTER("Poster", row = true),
	SHIFT("Shift", row = true),
	FANART("FanArt"),
	BANNER("Banner", columns = 2);

	val label: String get() = tr(de, en)
}

private val movieViews = listOf(
	PsyLibraryView.LIST, PsyLibraryView.WIDE_LIST, PsyLibraryView.INFO_WALL, PsyLibraryView.WALL,
	PsyLibraryView.POSTER, PsyLibraryView.SHIFT, PsyLibraryView.FANART,
)

/** Views a level offers; banners exist for series only, music, folders and deeper levels keep the list. */
fun viewOptions(level: PsyLibraryLevel): List<PsyLibraryView> = when (level) {
	is PsyLibraryLevel.Movies -> movieViews
	is PsyLibraryLevel.Shows -> movieViews + PsyLibraryView.BANNER
	else -> listOf(PsyLibraryView.LIST)
}

fun nextView(current: PsyLibraryView, level: PsyLibraryLevel): PsyLibraryView {
	val options = viewOptions(level)
	return options[(options.indexOf(current) + 1).mod(options.size)]
}

fun viewFromStored(value: String, level: PsyLibraryLevel): PsyLibraryView =
	viewOptions(level).firstOrNull { it.name == value } ?: PsyLibraryView.LIST

/** Left opens the side menu where nothing lies to the left: always in lists, from the first column of a grid or the first item of a row. */
fun leftOpensOptions(view: PsyLibraryView, index: Int): Boolean = when {
	view.row -> index == 0
	else -> index % view.columns == 0
}
