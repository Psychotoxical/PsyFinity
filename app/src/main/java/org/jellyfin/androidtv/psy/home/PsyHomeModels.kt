package org.jellyfin.androidtv.psy.home

import org.jellyfin.androidtv.psy.components.PsyLanguage
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

enum class PsyMenuKind { MOVIES, SHOWS, MUSIC, OTHER }

data class PsyMenuEntry(
	val view: BaseItemDto,
	val kind: PsyMenuKind,
	val label: String,
	val summary: String? = null,
)

data class PsyHomeLine(
	val item: BaseItemDto,
	val title: String,
	val detail: String,
	val imageItemId: UUID,
	val progress: Float?,
)

data class PsyHomeData(
	val menu: List<PsyMenuEntry>,
	val continueWatching: List<PsyHomeLine>,
	val latest: List<PsyHomeLine>,
)

/** UI texts of the home screen. German and English only for now. */
data class PsyHomeTexts(
	val movie: String,
	val musicVideo: String,
	val video: String,
	val remaining: (minutes: Long) -> String,
	val newEpisodes: (count: Int) -> String,
	val today: String,
	val yesterday: String,
	val daysAgo: (days: Long) -> String,
	val datePattern: String,
	val movieSummary: (total: Int, unwatched: Int) -> String,
	val showSummary: (total: Int) -> String,
	val fileSummary: (total: Int) -> String,
	val musicSummary: (artists: Int, albums: Int) -> String,
) {
	companion object {
		val German = PsyHomeTexts(
			movie = "Film",
			musicVideo = "Musikvideo",
			video = "Video",
			remaining = { "noch $it min" },
			newEpisodes = { if (it == 1) "1 neue Folge" else "$it neue Folgen" },
			today = "heute",
			yesterday = "gestern",
			daysAgo = { "vor $it Tagen" },
			datePattern = "dd.MM.yyyy",
			movieSummary = { total, unwatched -> if (unwatched > 0) "$total · $unwatched ungesehen" else "$total · alle gesehen" },
			showSummary = { if (it == 1) "1 Serie" else "$it Serien" },
			fileSummary = { if (it == 1) "1 Datei" else "$it Dateien" },
			musicSummary = { artists, albums -> "${if (artists == 1) "1 Interpret" else "$artists Interpreten"} · ${if (albums == 1) "1 Album" else "$albums Alben"}" },
		)
		val English = PsyHomeTexts(
			movie = "Movie",
			musicVideo = "Music video",
			video = "Video",
			remaining = { "$it min left" },
			newEpisodes = { if (it == 1) "1 new episode" else "$it new episodes" },
			today = "today",
			yesterday = "yesterday",
			daysAgo = { "$it days ago" },
			datePattern = "yyyy-MM-dd",
			movieSummary = { total, unwatched -> if (unwatched > 0) "$total · $unwatched unwatched" else "$total · all watched" },
			showSummary = { if (it == 1) "1 show" else "$it shows" },
			fileSummary = { if (it == 1) "1 file" else "$it files" },
			musicSummary = { artists, albums -> "${if (artists == 1) "1 artist" else "$artists artists"} · ${if (albums == 1) "1 album" else "$albums albums"}" },
		)

		/** German, English, or English run through the texts of a further language. */
		fun forLocale(): PsyHomeTexts = when (PsyLanguage.code) {
			"de" -> German
			"en" -> English
			else -> English.translated { tr(it, it) }
		}

		private fun PsyHomeTexts.translated(t: (String) -> String) = PsyHomeTexts(
			movie = t(movie),
			musicVideo = t(musicVideo),
			video = t(video),
			remaining = { t(remaining(it)) },
			newEpisodes = { t(newEpisodes(it)) },
			today = t(today),
			yesterday = t(yesterday),
			daysAgo = { t(daysAgo(it)) },
			datePattern = datePattern,
			movieSummary = { total, unwatched -> t(movieSummary(total, unwatched)) },
			showSummary = { t(showSummary(it)) },
			fileSummary = { t(fileSummary(it)) },
			musicSummary = { artists, albums -> t(musicSummary(artists, albums)) },
		)
	}
}

const val PSY_HOME_LIST_LIMIT = 12
private const val TICKS_PER_MINUTE = 600_000_000L
private const val SEPARATOR = " · "

private val hiddenCollectionTypes = setOf(
	CollectionType.LIVETV,
	CollectionType.PHOTOS,
	CollectionType.BOOKS,
	CollectionType.PLAYLISTS,
	// Collections appear inside the movie list, grouped like Estuary movie sets.
	CollectionType.BOXSETS,
)

fun menuKindOf(type: CollectionType?): PsyMenuKind = when (type) {
	CollectionType.MOVIES -> PsyMenuKind.MOVIES
	CollectionType.TVSHOWS -> PsyMenuKind.SHOWS
	CollectionType.MUSIC -> PsyMenuKind.MUSIC
	else -> PsyMenuKind.OTHER
}

fun buildMenu(views: Collection<BaseItemDto>): List<PsyMenuEntry> = views
	.filter { it.collectionType !in hiddenCollectionTypes }
	.map { PsyMenuEntry(view = it, kind = menuKindOf(it.collectionType), label = it.name.orEmpty()) }
	.sortedBy { it.kind.ordinal }

fun relativeDay(date: Instant, now: Instant, zone: ZoneId = ZoneId.systemDefault(), texts: PsyHomeTexts): String {
	val day = date.atZone(zone).toLocalDate()
	val days = ChronoUnit.DAYS.between(day, now.atZone(zone).toLocalDate())
	return when {
		days <= 0 -> texts.today
		days == 1L -> texts.yesterday
		days <= 6 -> texts.daysAgo(days)
		else -> day.format(DateTimeFormatter.ofPattern(texts.datePattern))
	}
}

fun continueLines(
	resume: List<BaseItemDto>,
	nextUp: List<BaseItemDto>,
	now: Instant,
	zone: ZoneId = ZoneId.systemDefault(),
	texts: PsyHomeTexts,
): List<PsyHomeLine> {
	val seen = mutableSetOf<UUID>()
	val played = resume
		.filter { seen.add(it.id) }
		.sortedByDescending { it.userData?.lastPlayedDate }
	val upcoming = nextUp.filter { seen.add(it.id) }
	return (played + upcoming)
		.take(PSY_HOME_LIST_LIMIT)
		.map { line(it, continueDetail(it, texts)) }
}

fun latestLines(
	latest: List<BaseItemDto>,
	now: Instant,
	zone: ZoneId = ZoneId.systemDefault(),
	texts: PsyHomeTexts,
): List<PsyHomeLine> = latest
	.take(PSY_HOME_LIST_LIMIT)
	.map { line(it, latestDetail(it, now, zone, texts)) }

private fun line(item: BaseItemDto, detail: String) = PsyHomeLine(
	item = item,
	title = titleOf(item),
	detail = detail,
	imageItemId = item.id,
	progress = progressOf(item),
)

private fun titleOf(item: BaseItemDto): String = when (item.type) {
	BaseItemKind.EPISODE -> item.seriesName ?: item.name.orEmpty()
	else -> item.name.orEmpty()
}

private fun progressOf(item: BaseItemDto): Float? {
	val runtime = item.runTimeTicks ?: return null
	val position = item.userData?.playbackPositionTicks ?: 0
	if (runtime <= 0 || position <= 0) return null
	return (position.toFloat() / runtime).coerceIn(0f, 1f)
}

private fun remainingMinutes(item: BaseItemDto): Long? {
	val runtime = item.runTimeTicks ?: return null
	val position = item.userData?.playbackPositionTicks ?: 0
	if (position <= 0) return null
	return Math.round((runtime - position).coerceAtLeast(0).toDouble() / TICKS_PER_MINUTE)
}

private fun episodeCode(item: BaseItemDto): String {
	val season = item.parentIndexNumber
	val number = item.indexNumber
	val code = if (season != null && number != null) "S%02dE%02d".format(season, number) else null
	return listOfNotNull(code, item.name).joinToString(" ")
}

private fun continueDetail(item: BaseItemDto, texts: PsyHomeTexts): String {
	val head = when (item.type) {
		BaseItemKind.EPISODE -> episodeCode(item)
		else -> kindLabel(item, texts)
	}
	val rest = remainingMinutes(item)?.let(texts.remaining)
	return listOfNotNull(head, rest).joinToString(SEPARATOR)
}

private fun latestDetail(item: BaseItemDto, now: Instant, zone: ZoneId, texts: PsyHomeTexts): String {
	// The SDK delivers dates in local time; grouped series count with their newest episode.
	val added = addedDate(item)?.atZone(zone)?.toInstant()?.let { relativeDay(it, now, zone, texts) }
	val parts = when (item.type) {
		BaseItemKind.EPISODE -> listOf(episodeCode(item), added)
		BaseItemKind.SERIES, BaseItemKind.SEASON -> listOf(item.childCount?.takeIf { it > 0 }?.let(texts.newEpisodes), added)
		else -> listOf(kindLabel(item, texts), item.productionYear?.toString(), added)
	}
	return parts.filterNotNull().joinToString(SEPARATOR)
}

private fun kindLabel(item: BaseItemDto, texts: PsyHomeTexts): String = when (item.type) {
	BaseItemKind.MUSIC_VIDEO -> texts.musicVideo
	BaseItemKind.VIDEO -> texts.video
	else -> texts.movie
}

/** Newest first; a grouped series counts with the date of its newest episode. */
fun latestOrder(items: List<BaseItemDto>): List<BaseItemDto> = items.sortedByDescending(::addedDate)

private fun addedDate(item: BaseItemDto) = when (item.type) {
	BaseItemKind.SERIES, BaseItemKind.SEASON -> item.dateLastMediaAdded ?: item.dateCreated
	else -> item.dateCreated
}
