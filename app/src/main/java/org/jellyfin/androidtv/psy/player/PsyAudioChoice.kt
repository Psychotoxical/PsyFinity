package org.jellyfin.androidtv.psy.player

import android.content.Context
import androidx.media3.common.MimeTypes
import org.jellyfin.androidtv.util.profile.codec.isPassthroughAudioAvailable
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStreamType

/** One audio track of a film as far as the choice needs it. */
data class PsyAudioCandidate(
	val index: Int,
	val codec: String?,
	val profile: String?,
	val language: String?,
	val kind: PsyTrackKind = PsyTrackKind.MAIN,
)

/** The bitstream format of a Jellyfin audio codec, or null for codecs the app always decodes (AAC, FLAC, Opus …). */
fun bitstreamMime(codec: String?, profile: String?): String? {
	val p = profile.orEmpty().lowercase()
	return when (codec?.lowercase()) {
		"truehd", "mlp" -> MimeTypes.AUDIO_TRUEHD
		"eac3" -> if ("atmos" in p) MimeTypes.AUDIO_E_AC3_JOC else MimeTypes.AUDIO_E_AC3
		"ac3" -> MimeTypes.AUDIO_AC3
		"dts", "dca" -> if ("hd" in p || "dts:x" in p || "dts-x" in p) MimeTypes.AUDIO_DTS_HD else MimeTypes.AUDIO_DTS
		else -> null
	}
}

/** Best first: lossless, then Atmos in Dolby Digital Plus, then the older formats. */
private val ranking = listOf(
	MimeTypes.AUDIO_TRUEHD, MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_E_AC3_JOC, MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_AC3,
)

/**
 * The audio track to play instead of the default, or null to keep the default. Only when the default is a
 * bitstream format the current output cannot take (TrueHD on plain ARC): then the best track of the same
 * language and kind (film sound, commentary, audio description) that does go through. If none does or the language
 * is unknown, the default stays and the app decodes it.
 */
fun preferredAudioIndex(tracks: List<PsyAudioCandidate>, defaultIndex: Int?, passes: (String) -> Boolean): Int? {
	val default = tracks.firstOrNull { it.index == defaultIndex } ?: tracks.firstOrNull() ?: return null
	val defaultMime = bitstreamMime(default.codec, default.profile) ?: return null
	if (passes(defaultMime) || default.language.isNullOrBlank() || default.language == "und") return null
	return tracks
		.filter { it.index != default.index && it.language == default.language && it.kind == default.kind }
		.mapNotNull { track -> bitstreamMime(track.codec, track.profile)?.takeIf(passes)?.let { track to ranking.indexOf(it) } }
		.minByOrNull { it.second }
		?.first?.index
}

fun hasAudioTrack(source: MediaSourceInfo?, index: Int): Boolean =
	source?.mediaStreams.orEmpty().any { it.type == MediaStreamType.AUDIO && it.index == index }

/** The first audio track in [language], or null when there is none or the streams are not known yet. */
fun audioIndexForLanguage(source: MediaSourceInfo?, language: String?): Int? {
	if (language == null) return null
	return source?.mediaStreams?.firstOrNull { it.type == MediaStreamType.AUDIO && it.language == language }?.index
}

/** [preferredAudioIndex] for a media source on the output audio goes to right now; [startIndex] is the track that would play. */
fun preferredAudioIndex(context: Context, source: MediaSourceInfo?, startIndex: Int?): Int? {
	val tracks = source?.mediaStreams.orEmpty()
		.filter { it.type == MediaStreamType.AUDIO }
		.map { PsyAudioCandidate(it.index, it.codec, it.profile, it.language, trackKind(it.title)) }
	val device = currentAudioDevice(context)
	return preferredAudioIndex(tracks, startIndex) { mime ->
		passthroughOn(device, isPassthroughAudioAvailable(context, mime))
	}
}
