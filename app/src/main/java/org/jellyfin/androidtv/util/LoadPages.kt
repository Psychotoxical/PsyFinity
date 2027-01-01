package org.jellyfin.androidtv.util

/** Most tracks a playlist, album, artist or song list puts into the music queue. */
const val MUSIC_QUEUE_LIMIT = 2000

private const val PAGE_SIZE = 500

data class LoadedPage<T>(val items: List<T>, val total: Int)

/** Loads a list page by page from [startIndex] to its end, at most [limit] entries. */
suspend fun <T> loadPages(
	startIndex: Int = 0,
	limit: Int = MUSIC_QUEUE_LIMIT,
	load: suspend (startIndex: Int, limit: Int) -> LoadedPage<T>,
): List<T> = buildList {
	while (size < limit) {
		val page = load(startIndex + size, minOf(PAGE_SIZE, limit - size))
		addAll(page.items)
		if (page.items.isEmpty() || startIndex + size >= page.total) break
	}
}
