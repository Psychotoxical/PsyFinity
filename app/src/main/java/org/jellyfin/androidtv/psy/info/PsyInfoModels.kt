package org.jellyfin.androidtv.psy.info

import org.jellyfin.androidtv.psy.components.PsyLanguage
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.library.audioFlag
import org.jellyfin.androidtv.psy.library.shortLanguage
import org.jellyfin.androidtv.psy.library.videoCodecFlag
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.primaryImage
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PersonKind
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private const val TICKS_PER_SECOND = 10_000_000L
private const val TICKS_PER_MINUTE = 60 * TICKS_PER_SECOND
private val clockFormat = DateTimeFormatter.ofPattern("HH:mm")

/** One line of the data column ("Regie: …"). */
data class PsyInfoRow(val label: String, val value: String)

data class PsyCastMember(val id: UUID, val name: String, val role: String?, val image: JellyfinImage?)

enum class PsyInfoButton { RESUME, PLAY, FROM_START, TRAILER, MEDIA_DETAILS, EXTRAS, SAME_DIRECTOR, COLLECTION, VERSIONS }

private fun names(item: BaseItemDto, kind: PersonKind): List<String> =
	item.people.orEmpty().filter { it.type == kind }.mapNotNull { it.name?.takeIf(String::isNotBlank) }.distinct()

/** The data column of the info page, in the order of the mockup; rows without a value are left out. */
fun infoRows(item: BaseItemDto, now: LocalDateTime): List<PsyInfoRow> = buildList {
	if (item.type == BaseItemKind.EPISODE) item.seriesName?.takeIf(String::isNotBlank)?.let { add(PsyInfoRow(tr("Serie", "Series"), it)) }
	names(item, PersonKind.DIRECTOR).takeIf { it.isNotEmpty() }?.let { add(PsyInfoRow(tr("Regie", "Director"), it.joinToString(", "))) }
	names(item, PersonKind.WRITER).takeIf { it.isNotEmpty() }?.let { add(PsyInfoRow(tr("Drehbuch", "Writer"), it.joinToString(", "))) }
	val rating = listOfNotNull(
		item.communityRating?.let { "★ " + String.format(PsyLanguage.locale, "%.1f", it) },
		item.officialRating?.substringBefore(" / ")?.takeIf(String::isNotBlank),
	)
	if (rating.isNotEmpty()) add(PsyInfoRow(tr("Bewertung", "Rating"), rating.joinToString(" · ")))
	item.genres?.takeIf { it.isNotEmpty() }?.let { add(PsyInfoRow("Genre", it.joinToString(", "))) }
	item.productionLocations?.takeIf { it.isNotEmpty() }?.let { add(PsyInfoRow(tr("Land", "Country"), it.joinToString(", "))) }
	item.studios?.mapNotNull { it.name }?.takeIf { it.isNotEmpty() }?.let { add(PsyInfoRow("Studio", it.joinToString(", "))) }
	val runtime = item.runTimeTicks?.takeIf { it > 0 }
	if (runtime != null) {
		val remaining = runtime - (item.userData?.playbackPositionTicks ?: 0).coerceIn(0, runtime)
		val end = now.plusSeconds(remaining / TICKS_PER_SECOND)
		add(PsyInfoRow(tr("Laufzeit", "Runtime"), tr("${Math.round(runtime.toDouble() / TICKS_PER_MINUTE)} min · endet um ${end.format(clockFormat)}", "${Math.round(runtime.toDouble() / TICKS_PER_MINUTE)} min · ends at ${end.format(clockFormat)}")))
	}
}

/** Title line: the name, for an episode "S01E02 · Name". */
fun infoTitle(item: BaseItemDto): String {
	val name = item.name.orEmpty()
	if (item.type != BaseItemKind.EPISODE) return name
	val season = item.parentIndexNumber ?: return name
	val episode = item.indexNumber ?: return name
	return "S%02dE%02d · %s".format(season, episode, name)
}

/** Line under the title: "Drama · Mystery", for an episode "Serie · Staffel 1". */
fun infoSubtitle(item: BaseItemDto): String? {
	val parts = if (item.type == BaseItemKind.EPISODE) {
		listOfNotNull(item.seriesName, item.seasonName)
	} else {
		// The year already stands in brackets after the title.
		item.genres.orEmpty().take(3)
	}
	return parts.filter(String::isNotBlank).takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

/** Actors and guest stars in the order the server sends them. */
fun cast(item: BaseItemDto, limit: Int = 15): List<PsyCastMember> = item.people.orEmpty()
	.filter { it.type == PersonKind.ACTOR || it.type == PersonKind.GUEST_STAR }
	.take(limit)
	.map { PsyCastMember(it.id, it.name.orEmpty(), it.role?.takeIf(String::isNotBlank), it.primaryImage) }

/** Episodes usually carry no actors (Jellyfin keeps them on the series): then the series cast is added. */
fun withSeriesCast(item: BaseItemDto, series: BaseItemDto?): BaseItemDto {
	if (series == null || cast(item).isNotEmpty()) return item
	val actors = series.people.orEmpty().filter { it.type == PersonKind.ACTOR || it.type == PersonKind.GUEST_STAR }
	return item.copy(people = item.people.orEmpty() + actors)
}

fun director(item: BaseItemDto): UUID? = item.people.orEmpty().firstOrNull { it.type == PersonKind.DIRECTOR }?.id

private fun streamsOf(item: BaseItemDto): List<MediaStream> =
	item.mediaSources?.firstOrNull()?.mediaStreams ?: item.mediaStreams.orEmpty()

/** Buttons of the info page; a button without content is left out. */
fun infoButtons(item: BaseItemDto, hasTrailer: Boolean, hasCollection: Boolean = false): List<PsyInfoButton> = buildList {
	if ((item.userData?.playbackPositionTicks ?: 0) > 0) {
		add(PsyInfoButton.RESUME)
		add(PsyInfoButton.FROM_START)
	} else {
		add(PsyInfoButton.PLAY)
	}
	if (hasTrailer) add(PsyInfoButton.TRAILER)
	if (streamsOf(item).isNotEmpty()) add(PsyInfoButton.MEDIA_DETAILS)
	if ((item.specialFeatureCount ?: 0) > 0) add(PsyInfoButton.EXTRAS)
	if (director(item) != null) add(PsyInfoButton.SAME_DIRECTOR)
	if (hasCollection) add(PsyInfoButton.COLLECTION)
	// Several files of the same movie (e.g. 4K and 1080p): choose which one plays.
	if ((item.mediaSources?.size ?: 0) > 1) add(PsyInfoButton.VERSIONS)
}

private fun languageOf(stream: MediaStream): String? =
	stream.language?.takeIf { it.isNotBlank() && it != "und" }?.let(::shortLanguage)

private fun tagsOf(stream: MediaStream): List<String> = listOfNotNull(
	tr("Standard", "Default").takeIf { stream.isDefault },
	tr("Erzwungen", "Forced").takeIf { stream.isForced },
	tr("Hörgeschädigt", "SDH").takeIf { stream.isHearingImpaired },
	stream.title?.takeIf(String::isNotBlank),
)

/** "Mediendetails": one line per video, audio and subtitle stream. */
fun mediaDetailLines(item: BaseItemDto): List<String> = streamsOf(item).mapNotNull { stream ->
	when (stream.type) {
		MediaStreamType.VIDEO -> listOfNotNull(tr("Bild", "Video"), stream.height?.let { "${it}p" }, videoCodecFlag(stream.codec.orEmpty()).text)
		MediaStreamType.AUDIO -> listOfNotNull(tr("Ton", "Audio"), languageOf(stream), audioFlag(stream).text) + tagsOf(stream)
		MediaStreamType.SUBTITLE -> listOfNotNull(tr("Untertitel", "Subtitles"), languageOf(stream), stream.codec?.uppercase()) + tagsOf(stream)
		else -> null
	}?.joinToString(" · ")
}

/** Start of "Fortsetzen" in milliseconds, as upstream: the saved point minus the resume preroll setting. */
fun resumeStartMs(positionTicks: Long, prerollSeconds: Int): Int =
	(positionTicks / 10_000 - prerollSeconds * 1000L).coerceAtLeast(0).toInt()

/**
 * Splits a text into paragraphs and, where a paragraph is longer than [max], into groups of sentences,
 * so every piece is a focus step in the full-text dialog and long plots can be scrolled to the end.
 */
fun textChunks(text: String, max: Int = 300): List<String> = text.split('\n')
	.map(String::trim)
	.filter(String::isNotEmpty)
	.flatMap { paragraph ->
		if (paragraph.length <= max) return@flatMap listOf(paragraph)
		val pieces = mutableListOf<String>()
		var current = StringBuilder()
		for (sentence in paragraph.split(Regex("(?<=[.!?])\\s+"))) {
			if (current.isNotEmpty() && current.length + 1 + sentence.length > max) {
				pieces += current.toString()
				current = StringBuilder()
			}
			// A single sentence longer than max is cut at spaces.
			var rest = sentence
			while (rest.length > max) {
				val cut = rest.lastIndexOf(' ', max).takeIf { it > 0 } ?: max
				if (current.isNotEmpty()) {
					pieces += current.toString()
					current = StringBuilder()
				}
				pieces += rest.substring(0, cut).trim()
				rest = rest.substring(cut).trim()
			}
			if (current.isNotEmpty()) current.append(' ')
			current.append(rest)
		}
		if (current.isNotEmpty()) pieces += current.toString()
		pieces
	}

/** Plot auto scroll (Estuary-like): pause at the top, slow scroll to the end, pause, back to the top. */
const val AUTO_SCROLL_PAUSE_MS = 8_000L
private const val AUTO_SCROLL_DP_PER_SECOND = 8f
private const val AUTO_SCROLL_MIN_MS = 2_500


/** Time for scrolling [distancePx] at a calm constant speed; 0 when the text fits. */
fun autoScrollDurationMs(distancePx: Int, density: Float): Int {
	if (distancePx <= 0) return 0
	val ms = (distancePx / density / AUTO_SCROLL_DP_PER_SECOND * 1000).toInt()
	return ms.coerceAtLeast(AUTO_SCROLL_MIN_MS)
}
