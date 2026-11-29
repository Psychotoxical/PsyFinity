package org.jellyfin.androidtv.psy.library

import org.jellyfin.androidtv.psy.components.PsyLanguage
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.VideoRangeType
import java.util.Locale

/** One chip in the media flag row; [highlighted] marks 4K, HDR and lossless audio. */
data class PsyMediaFlag(val text: String, val highlighted: Boolean)

private const val TICKS_PER_MINUTE = 600_000_000L
private const val MAX_LANGUAGES = 3

private fun streamsOf(item: BaseItemDto): List<MediaStream> =
	item.mediaSources?.firstOrNull()?.mediaStreams ?: item.mediaStreams.orEmpty()

/** Flags in the order runtime · resolution · HDR · video codec · audio · languages; missing data is left out. */
fun mediaFlags(item: BaseItemDto, kind: PsyLineKind): List<PsyMediaFlag> {
	val streams = streamsOf(item)
	val video = streams.firstOrNull { it.type == MediaStreamType.VIDEO }
	val audios = streams.filter { it.type == MediaStreamType.AUDIO }
	val mainAudio = audios.firstOrNull { it.isDefault } ?: audios.firstOrNull()
	if (kind == PsyLineKind.TRACK) return listOfNotNull(item.runTimeTicks?.takeIf { it > 0 }?.let { PsyMediaFlag(clock(it), false) }, mainAudio?.let(::musicAudioFlag))
	return listOfNotNull(
		runtimeFlag(item, kind),
		video?.let(::resolutionFlag),
		video?.let(::hdrFlag),
		video?.codec?.let(::videoCodecFlag),
		mainAudio?.let(::audioFlag),
		languagesFlag(audios),
	)
}

private fun runtimeFlag(item: BaseItemDto, kind: PsyLineKind): PsyMediaFlag? {
	val ticks = item.runTimeTicks?.takeIf { it > 0 } ?: return null
	val text = if (kind == PsyLineKind.FILE) clock(ticks) else "${Math.round(ticks.toDouble() / TICKS_PER_MINUTE)} min"
	return PsyMediaFlag(text, false)
}

private fun resolutionFlag(video: MediaStream): PsyMediaFlag? {
	val width = video.width ?: return null
	val height = video.height ?: 0
	return when {
		width >= 3800 -> PsyMediaFlag("2160p", true)
		width >= 1900 -> PsyMediaFlag("1080p", false)
		width >= 1260 -> PsyMediaFlag("720p", false)
		height >= 540 -> PsyMediaFlag(if (video.isInterlaced) "576i" else "576p", false)
		height > 0 -> PsyMediaFlag(if (video.isInterlaced) "480i" else "480p", false)
		else -> null
	}
}

private fun hdrFlag(video: MediaStream): PsyMediaFlag? = when (video.videoRangeType) {
	VideoRangeType.DOVI, VideoRangeType.DOVI_WITH_HDR10, VideoRangeType.DOVI_WITH_HLG, VideoRangeType.DOVI_WITH_SDR,
	VideoRangeType.DOVI_WITH_EL, VideoRangeType.DOVI_WITH_HDR10_PLUS, VideoRangeType.DOVI_WITH_ELHDR10_PLUS -> PsyMediaFlag("Dolby Vision", true)
	VideoRangeType.HDR10_PLUS -> PsyMediaFlag("HDR10+", true)
	VideoRangeType.HDR10 -> PsyMediaFlag("HDR10", true)
	VideoRangeType.HLG -> PsyMediaFlag("HLG", true)
	else -> null
}

internal fun videoCodecFlag(codec: String): PsyMediaFlag = PsyMediaFlag(
	when (codec.lowercase()) {
		"hevc", "h265" -> "HEVC"
		"h264", "avc" -> "H.264"
		"av1" -> "AV1"
		"vp9" -> "VP9"
		"mpeg2video", "mpeg2" -> "MPEG-2"
		"vc1" -> "VC-1"
		else -> codec.uppercase()
	},
	false,
)

private fun channelsText(channels: Int?): String? = when (channels) {
	null, 0 -> null
	1 -> "1.0"
	2 -> "2.0"
	6 -> "5.1"
	7 -> "6.1"
	8 -> "7.1"
	else -> "$channels.0"
}

fun audioFlag(audio: MediaStream): PsyMediaFlag {
	val codec = audio.codec.orEmpty().lowercase()
	val profile = audio.profile.orEmpty()
	val atmos = profile.contains("Atmos", ignoreCase = true) || audio.title.orEmpty().contains("Atmos", ignoreCase = true)
	val (name, lossless) = when {
		codec == "dts" && profile.contains("MA", ignoreCase = false) -> "DTS-HD MA" to true
		codec == "dts" && profile.contains("HRA", ignoreCase = true) -> "DTS-HD HRA" to false
		codec == "dts" || codec == "dca" -> "DTS" to false
		codec == "truehd" -> (if (atmos) "TrueHD Atmos" else "TrueHD") to true
		codec == "eac3" -> (if (atmos) "EAC3 Atmos" else "EAC3") to false
		codec == "ac3" -> "AC3" to false
		codec == "flac" -> "FLAC" to true
		codec.startsWith("pcm") -> "PCM" to true
		codec == "mp2" -> "MP2" to false
		codec == "mp3" -> "MP3" to false
		codec == "aac" -> "AAC" to false
		codec == "opus" -> "Opus" to false
		else -> codec.uppercase() to false
	}
	return PsyMediaFlag(listOfNotNull(name, channelsText(audio.channels)).joinToString(" "), lossless)
}

private val losslessMusicCodecs = mapOf("flac" to "FLAC", "alac" to "ALAC", "wav" to "WAV", "ape" to "APE", "wavpack" to "WavPack", "dsd" to "DSD")

/** Music: lossless as "FLAC 24/96" (bit depth / kHz, highlighted), lossy as "MP3 320 kbit/s". */
fun musicAudioFlag(audio: MediaStream): PsyMediaFlag {
	val codec = audio.codec.orEmpty().lowercase()
	val lossless = losslessMusicCodecs[codec] ?: if (codec.startsWith("pcm")) "PCM" else null
	if (lossless != null) {
		val rate = audio.sampleRate?.takeIf { it > 0 }?.let {
			val khz = it / 1000.0
			if (khz % 1.0 == 0.0) khz.toInt().toString() else String.format(Locale.US, "%.1f", khz)
		}
		val depth = audio.bitDepth?.takeIf { it > 0 }
		val detail = if (depth != null && rate != null) " $depth/$rate" else ""
		return PsyMediaFlag(lossless + detail, true)
	}
	val name = when (codec) {
		"mp3" -> "MP3"
		"aac" -> "AAC"
		"vorbis" -> "Vorbis"
		"opus" -> "Opus"
		"wmav2", "wma" -> "WMA"
		else -> codec.uppercase()
	}
	val kbit = audio.bitRate?.takeIf { it > 0 }?.let { " ${Math.round(it / 1000.0)} kbit/s" } ?: ""
	return PsyMediaFlag(name + kbit, false)
}

/** "DE · EN" from the audio languages (ISO 639-2 like "ger" → "DE"), at most three, no duplicates. */
fun languagesFlag(audios: List<MediaStream>): PsyMediaFlag? {
	val codes = audios
		.mapNotNull { it.language?.takeIf { lang -> lang.isNotBlank() && lang != "und" } }
		.map(::shortLanguage)
		.distinct()
		.take(MAX_LANGUAGES)
	return codes.takeIf { it.isNotEmpty() }?.let { PsyMediaFlag(it.joinToString(" · "), false) }
}

private val iso2Overrides = mapOf("ger" to "DE", "deu" to "DE", "fre" to "FR", "fra" to "FR", "dut" to "NL", "nld" to "NL", "chi" to "ZH", "zho" to "ZH", "cze" to "CS", "ces" to "CS")

internal fun shortLanguage(code: String): String {
	val lower = code.lowercase()
	iso2Overrides[lower]?.let { return it }
	if (lower.length == 2) return lower.uppercase()
	// isO3Language throws MissingResourceException for codes without an ISO 639-2 entry.
	val match = Locale.getISOLanguages().firstOrNull { runCatching { @Suppress("DEPRECATION") Locale(it).isO3Language }.getOrNull() == lower }
	return (match ?: lower).uppercase()
}

/** Text for the left panel of the list. */
data class PsyLeftPanel(
	val title: String,
	val tagline: String?,
	val meta: List<String>,
	val body: String?,
	val origin: String?,
)

fun leftPanel(item: BaseItemDto, level: PsyLibraryLevel, libraryRoot: String?): PsyLeftPanel {
	musicPanel(item)?.let { return it }
	val meta = buildList {
		when (item.type) {
			BaseItemKind.SERIES, BaseItemKind.SEASON -> {
				item.productionYear?.let { add(it.toString()) }
				val total = item.recursiveItemCount ?: item.childCount
				total?.takeIf { it > 0 }?.let { add(if (it == 1) tr("1 Folge", "1 episode") else tr("$it Folgen", "$it episodes")) }
				val unplayed = item.userData?.unplayedItemCount
				if (total != null && unplayed != null && total - unplayed > 0) add(tr("${total - unplayed} gesehen", "${total - unplayed} watched"))
			}
			else -> {
				if (level !is PsyLibraryLevel.Files) item.productionYear?.let { add(it.toString()) }
				item.runTimeTicks?.takeIf { it > 0 }?.let { add("${Math.round(it.toDouble() / TICKS_PER_MINUTE)} min") }
				item.officialRating?.substringBefore(" / ")?.takeIf { it.isNotBlank() }?.let(::add)
				item.communityRating?.let { add("★ " + String.format(PsyLanguage.locale, "%.1f", it)) }
			}
		}
	}
	val origin = if (level is PsyLibraryLevel.Files) originFolder(item.path, libraryRoot)?.let { tr("aus: $it", "from: $it") } else null
	return PsyLeftPanel(
		title = item.name.orEmpty(),
		tagline = item.taglines?.firstOrNull(),
		meta = meta,
		body = item.overview?.takeIf { it.isNotBlank() },
		origin = origin,
	)
}

private fun albumArtistOf(item: BaseItemDto): String? =
	item.albumArtist?.takeIf(String::isNotBlank) ?: item.albumArtists?.firstOrNull()?.name ?: item.artists?.firstOrNull()

/** Left panel of an artist (biography), album (artist, year, tracks, length) or track (artist, album, length). */
private fun musicPanel(item: BaseItemDto): PsyLeftPanel? = when (item.type) {
	BaseItemKind.MUSIC_ARTIST -> PsyLeftPanel(
		title = item.name.orEmpty(),
		tagline = item.genres?.take(3)?.takeIf { it.isNotEmpty() }?.joinToString(", "),
		meta = listOfNotNull(item.albumCount?.takeIf { it > 0 }?.let { if (it == 1) "1 Album" else tr("$it Alben", "$it albums") }),
		body = item.overview?.takeIf(String::isNotBlank),
		origin = null,
	)
	BaseItemKind.MUSIC_ALBUM -> PsyLeftPanel(
		title = item.name.orEmpty(),
		tagline = albumArtistOf(item),
		meta = listOfNotNull(
			item.productionYear?.toString(),
			(item.childCount ?: item.songCount)?.takeIf { it > 0 }?.let { if (it == 1) tr("1 Titel", "1 track") else tr("$it Titel", "$it tracks") },
			item.runTimeTicks?.takeIf { it > 0 }?.let { "${Math.round(it.toDouble() / TICKS_PER_MINUTE)} min" },
		),
		body = item.overview?.takeIf(String::isNotBlank),
		origin = null,
	)
	BaseItemKind.AUDIO -> PsyLeftPanel(
		title = item.name.orEmpty(),
		tagline = item.artists?.firstOrNull() ?: albumArtistOf(item),
		meta = listOfNotNull(item.productionYear?.toString(), item.runTimeTicks?.takeIf { it > 0 }?.let(::clock)),
		body = item.overview?.takeIf(String::isNotBlank),
		origin = item.album?.let { tr("aus: $it", "from: $it") },
	)
	else -> null
}

/** Series on the actor page: the series themselves plus the series of single guest episodes, each once. */
fun personSeriesCount(lines: List<PsyLibraryLine>): Int = lines
	.mapNotNull {
		when (it.item.type) {
			BaseItemKind.SERIES -> it.item.name
			BaseItemKind.EPISODE -> it.item.seriesName
			else -> null
		}
	}
	.distinct()
	.size

/** Left panel of the actor page: name, "geboren 1984 in …", what the collection holds, biography. */
fun personPanel(person: BaseItemDto, movies: Int, series: Int): PsyLeftPanel {
	val year = person.premiereDate?.year
	val place = person.productionLocations?.firstOrNull()?.takeIf(String::isNotBlank)
	val born = when {
		year != null && place != null -> tr("geboren $year in $place", "born $year in $place")
		year != null -> tr("geboren $year", "born $year")
		place != null -> tr("geboren in $place", "born in $place")
		else -> null
	}
	val meta = listOfNotNull(
		movies.takeIf { it > 0 }?.let { if (it == 1) tr("1 Film", "1 movie") else tr("$it Filme", "$it movies") },
		series.takeIf { it > 0 }?.let { if (it == 1) tr("1 Serie", "1 show") else tr("$it Serien", "$it shows") },
	)
	return PsyLeftPanel(title = person.name.orEmpty(), tagline = born, meta = meta, body = person.overview?.takeIf(String::isNotBlank), origin = null)
}

/** Left panel text of a collection: its own overview, otherwise its movies with year, one per line. */
fun collectionOverview(overview: String?, movies: List<Pair<String, Int?>>): String? =
	overview?.takeIf { it.isNotBlank() }
		?: movies.takeIf { it.isNotEmpty() }?.joinToString("\n") { (name, year) -> if (year != null) "$name ($year)" else name }

/** Subfolder of [path] below [root]; null if the file sits directly in the library folder. */
private fun originFolder(path: String?, root: String?): String? {
	if (path == null) return null
	val normalized = path.replace('\\', '/')
	val parent = normalized.substringBeforeLast('/', "")
	val rootNorm = root?.replace('\\', '/')?.trimEnd('/')
	if (rootNorm != null && parent == rootNorm) return null
	return parent.substringAfterLast('/').takeIf { it.isNotBlank() }
}
