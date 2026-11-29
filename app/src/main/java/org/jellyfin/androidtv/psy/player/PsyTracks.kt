package org.jellyfin.androidtv.psy.player

import org.jellyfin.androidtv.psy.library.audioFlag
import org.jellyfin.androidtv.psy.library.shortLanguage
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import java.util.Locale

/** One line of the audio or subtitle dialog: "Deutsch" · [Standard] · "DTS-HD MA 7.1". */
data class PsyTrackLine(val title: String, val tags: List<String>, val detail: String)

enum class PsyAudioDevice(val label: String) {
	BLUETOOTH("Bluetooth"),
	HDMI("HDMI"),
	HDMI_ARC("ARC"),
	HDMI_EARC("eARC"),
	SPEAKER("Lautsprecher"),
	USB("USB"),
	OTHER("Ausgang"),
}

private val commentaryWords = listOf("kommentar", "commentary")
private val descriptionWords = listOf("hörfilm", "audio description", "audiodeskription")

private fun languageName(code: String?): String? {
	val short = code?.takeIf { it.isNotBlank() && it != "und" }?.let(::shortLanguage) ?: return null
	@Suppress("DEPRECATION")
	val name = Locale(short.lowercase()).getDisplayLanguage(Locale.GERMAN)
	return name.takeIf { it.isNotBlank() && !it.equals(short, ignoreCase = true) } ?: short
}

private fun subtitleCodec(codec: String?): String = when (codec?.lowercase()) {
	"subrip", "srt" -> "SRT"
	"pgssub", "hdmv_pgs_subtitle" -> "PGS"
	"dvdsub", "dvd_subtitle", "vobsub" -> "VobSub"
	"ass" -> "ASS"
	"ssa" -> "SSA"
	"webvtt", "vtt" -> "VTT"
	"mov_text" -> "TX3G"
	null, "" -> "Untertitel"
	else -> codec.uppercase()
}

fun trackLine(stream: MediaStream): PsyTrackLine {
	val titleText = stream.title.orEmpty().lowercase()
	val tags = buildList {
		if (stream.isDefault) add("Standard")
		if (stream.isForced) add("Erzwungen")
		if (stream.isHearingImpaired) add("Hörgeschädigt")
		if (commentaryWords.any { it in titleText }) add("Kommentar")
		if (descriptionWords.any { it in titleText } || Regex("\\bad\\b").containsMatchIn(titleText)) add("Hörfilm")
		if ("original" in titleText) add("Original")
	}
	val detail = when (stream.type) {
		MediaStreamType.SUBTITLE -> subtitleCodec(stream.codec)
		else -> audioFlag(stream).text
	}
	return PsyTrackLine(languageName(stream.language) ?: "Spur ${stream.index}", tags, detail)
}

/** "Bluetooth · dekodiert", "eARC · durchgereicht". */
fun audioRoute(device: PsyAudioDevice, passthrough: Boolean): String =
	"${device.label} · ${if (passthrough) "durchgereicht" else "dekodiert"}"

private val bitstreamDevices = setOf(PsyAudioDevice.HDMI, PsyAudioDevice.HDMI_ARC, PsyAudioDevice.HDMI_EARC, PsyAudioDevice.USB)

/** A bitstream (AC3, DTS, TrueHD …) only passes through HDMI, ARC, eARC or USB; Bluetooth and the speaker always decode. */
fun passthroughOn(device: PsyAudioDevice, formatSupported: Boolean): Boolean = formatSupported && device in bitstreamDevices

/** After the output changed: only audio that was passed through and can no longer be needs a new stream. */
fun needsNewStream(passthroughBefore: Boolean, passthroughNow: Boolean): Boolean = passthroughBefore && !passthroughNow
