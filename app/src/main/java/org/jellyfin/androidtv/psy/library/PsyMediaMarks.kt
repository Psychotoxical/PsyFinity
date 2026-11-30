package org.jellyfin.androidtv.psy.library

import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.VideoRangeType

/** What a mark in the footer describes; the symbol style picks its icon by this. */
enum class PsyMarkKind { RESOLUTION, HDR, VIDEO, AUDIO, OBJECT_AUDIO, CHANNELS, LANGUAGES }

/**
 * One mark in the footer of lists and the info page. [drawable] names the wordmark `psy_flag_<drawable>`
 * (entwurf/flags); without one the mark shows [text] in both styles.
 */
data class PsyMark(val kind: PsyMarkKind, val text: String, val highlighted: Boolean, val drawable: String?)

private fun streamsOf(item: BaseItemDto): List<MediaStream> =
	item.mediaSources?.firstOrNull()?.mediaStreams ?: item.mediaStreams.orEmpty()

/** Marks in the order resolution · HDR · video codec · audio codec · Atmos/DTS:X · channels · languages. No runtime: the left panel shows it. */
fun mediaMarks(item: BaseItemDto): List<PsyMark> {
	val streams = streamsOf(item)
	val video = streams.firstOrNull { it.type == MediaStreamType.VIDEO }
	val audios = streams.filter { it.type == MediaStreamType.AUDIO }
	val audio = audios.firstOrNull { it.isDefault } ?: audios.firstOrNull()
	return buildList {
		video?.let(::resolutionMark)?.let(::add)
		video?.let(::hdrMark)?.let(::add)
		video?.codec?.let(::videoMark)?.let(::add)
		audio?.let { addAll(audioMarks(it)) }
		audio?.channels?.let(::channelsMark)?.let(::add)
		languagesFlag(audios)?.let { add(PsyMark(PsyMarkKind.LANGUAGES, it.text, false, null)) }
	}
}

private fun resolutionMark(video: MediaStream): PsyMark? {
	val width = video.width ?: return null
	val height = video.height ?: 0
	return when {
		width >= 7600 -> PsyMark(PsyMarkKind.RESOLUTION, "8K", true, "res_8k")
		width >= 3800 -> PsyMark(PsyMarkKind.RESOLUTION, "4K", true, "res_4k")
		width >= 1900 -> PsyMark(PsyMarkKind.RESOLUTION, "1080p", false, "res_1080")
		width >= 1260 -> PsyMark(PsyMarkKind.RESOLUTION, "720p", false, "res_720")
		height > 0 -> PsyMark(PsyMarkKind.RESOLUTION, "SD", false, "res_sd")
		else -> null
	}
}

private fun hdrMark(video: MediaStream): PsyMark? = when (video.videoRangeType) {
	VideoRangeType.DOVI, VideoRangeType.DOVI_WITH_HDR10, VideoRangeType.DOVI_WITH_HLG, VideoRangeType.DOVI_WITH_SDR,
	VideoRangeType.DOVI_WITH_EL, VideoRangeType.DOVI_WITH_HDR10_PLUS, VideoRangeType.DOVI_WITH_ELHDR10_PLUS ->
		PsyMark(PsyMarkKind.HDR, "Dolby Vision", true, "hdr_dolby_vision")
	VideoRangeType.HDR10_PLUS -> PsyMark(PsyMarkKind.HDR, "HDR10+", true, "hdr_hdr10_plus")
	VideoRangeType.HDR10 -> PsyMark(PsyMarkKind.HDR, "HDR10", true, "hdr_hdr10")
	VideoRangeType.HLG -> PsyMark(PsyMarkKind.HDR, "HLG", true, "hdr_hlg")
	else -> null
}

private val videoDrawables = mapOf("HEVC" to "video_hevc", "H.264" to "video_h264", "AV1" to "video_av1", "VP9" to "video_vp9", "MPEG-2" to "video_mpeg2", "VC-1" to "video_vc1")

private fun videoMark(codec: String): PsyMark {
	val name = videoCodecFlag(codec).text
	return PsyMark(PsyMarkKind.VIDEO, name, false, videoDrawables[name])
}

private fun audioMarks(audio: MediaStream): List<PsyMark> {
	val codec = audio.codec.orEmpty().lowercase()
	val profile = audio.profile.orEmpty()
	val atmos = profile.contains("Atmos", ignoreCase = true) || audio.title.orEmpty().contains("Atmos", ignoreCase = true)
	fun mark(text: String, lossless: Boolean, drawable: String?) = PsyMark(PsyMarkKind.AUDIO, text, lossless, drawable)
	val main = when {
		(codec == "dts" || codec == "dca") && (profile.contains("DTS:X", ignoreCase = true) || profile.contains("DTS-X", ignoreCase = true)) ->
			return listOf(PsyMark(PsyMarkKind.OBJECT_AUDIO, "DTS:X", true, "audio_dtsx"))
		codec == "dts" && profile.contains("MA") -> mark("DTS-HD MA", true, "audio_dts_hd_ma")
		codec == "dts" && profile.contains("HRA", ignoreCase = true) -> mark("DTS-HD HRA", false, "audio_dts_hd_hra")
		codec == "dts" || codec == "dca" -> mark("DTS", false, "audio_dts")
		codec == "truehd" -> mark("TrueHD", true, "audio_truehd")
		codec == "eac3" -> mark("E-AC3", false, "audio_eac3")
		codec == "ac3" -> mark("AC3", false, "audio_ac3")
		codec == "flac" -> mark("FLAC", true, "audio_flac")
		codec.startsWith("pcm") -> mark("PCM", true, "audio_pcm")
		codec == "aac" -> mark("AAC", false, "audio_aac")
		codec == "mp3" -> mark("MP3", false, "audio_mp3")
		codec == "mp2" -> mark("MP2", false, "audio_mp2")
		codec == "opus" -> mark("Opus", false, "audio_opus")
		codec == "vorbis" -> mark("Vorbis", false, "audio_vorbis")
		else -> mark(codec.uppercase(), false, null)
	}
	return if (atmos && (codec == "truehd" || codec == "eac3")) listOf(main, PsyMark(PsyMarkKind.OBJECT_AUDIO, "Atmos", true, "audio_atmos")) else listOf(main)
}

private val channelDrawables = mapOf(1 to "channels_1_0", 2 to "channels_2_0", 6 to "channels_5_1", 7 to "channels_6_1", 8 to "channels_7_1")

private fun channelsMark(channels: Int): PsyMark? {
	if (channels <= 0) return null
	val text = when (channels) {
		6 -> "5.1"
		7 -> "6.1"
		8 -> "7.1"
		else -> "$channels.0"
	}
	return PsyMark(PsyMarkKind.CHANNELS, text, false, channelDrawables[channels])
}
