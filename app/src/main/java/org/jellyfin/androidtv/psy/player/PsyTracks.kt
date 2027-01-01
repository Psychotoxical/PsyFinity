package org.jellyfin.androidtv.psy.player

import org.jellyfin.androidtv.psy.components.PsyLanguage
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.library.audioFlag
import org.jellyfin.androidtv.psy.library.shortLanguage
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import java.util.Locale

/** One line of the audio or subtitle dialog: "Deutsch" · [Standard] · "DTS-HD MA 7.1". */
data class PsyTrackLine(val title: String, val tags: List<String>, val detail: String)

enum class PsyAudioDevice(private val de: String, private val en: String = de) {
	BLUETOOTH("Bluetooth"),
	HDMI("HDMI"),
	HDMI_ARC("ARC"),
	HDMI_EARC("eARC"),
	SPEAKER("Lautsprecher", "Speaker"),
	USB("USB"),
	OTHER("Ausgang", "Output");

	val label: String get() = tr(de, en)
}

private val commentaryWords = listOf("kommentar", "commentary")
private val descriptionWords = listOf("hörfilm", "audio description", "audiodeskription")

private fun languageName(code: String?): String? {
	val short = code?.takeIf { it.isNotBlank() && it != "und" }?.let(::shortLanguage) ?: return null
	@Suppress("DEPRECATION")
	val name = Locale(short.lowercase()).getDisplayLanguage(PsyLanguage.locale)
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
	null, "" -> tr("Untertitel", "Subtitles")
	else -> codec.uppercase()
}

private fun isCommentary(title: String) = commentaryWords.any { it in title }

private fun isDescription(title: String) = descriptionWords.any { it in title } || Regex("\\bad\\b").containsMatchIn(title)

/** What an audio track is for; the app itself only changes between tracks of the same kind. */
enum class PsyTrackKind { MAIN, COMMENTARY, DESCRIPTION }

fun trackKind(title: String?): PsyTrackKind {
	val text = title.orEmpty().lowercase()
	return when {
		isCommentary(text) -> PsyTrackKind.COMMENTARY
		isDescription(text) -> PsyTrackKind.DESCRIPTION
		else -> PsyTrackKind.MAIN
	}
}

fun trackLine(stream: MediaStream): PsyTrackLine {
	val titleText = stream.title.orEmpty().lowercase()
	val tags = buildList {
		if (stream.isDefault) add(tr("Standard", "Default"))
		if (stream.isForced) add(tr("Erzwungen", "Forced"))
		if (stream.isHearingImpaired) add(tr("Hörgeschädigt", "SDH"))
		if (isCommentary(titleText)) add(tr("Kommentar", "Commentary"))
		if (isDescription(titleText)) add(tr("Hörfilm", "Audio description"))
		if ("original" in titleText) add("Original")
	}
	val detail = when (stream.type) {
		MediaStreamType.SUBTITLE -> subtitleCodec(stream.codec)
		else -> audioFlag(stream).text
	}
	return PsyTrackLine(languageName(stream.language) ?: tr("Spur ${stream.index}", "Track ${stream.index}"), tags, detail)
}

/** "Bluetooth · dekodiert", "eARC · durchgereicht". */
fun audioRoute(device: PsyAudioDevice, passthrough: Boolean): String =
	"${device.label} · ${if (passthrough) tr("durchgereicht", "passed through") else tr("dekodiert", "decoded")}"

private val bitstreamDevices = setOf(PsyAudioDevice.HDMI, PsyAudioDevice.HDMI_ARC, PsyAudioDevice.HDMI_EARC, PsyAudioDevice.USB)

/** A bitstream (AC3, DTS, TrueHD …) only passes through HDMI, ARC, eARC or USB; Bluetooth and the speaker always decode. */
fun passthroughOn(device: PsyAudioDevice, formatSupported: Boolean): Boolean = formatSupported && device in bitstreamDevices

/** After the output changed: only audio that was passed through and can no longer be needs a new stream. */
fun needsNewStream(passthroughBefore: Boolean, passthroughNow: Boolean): Boolean = passthroughBefore && !passthroughNow

/** Right column of the audio dialog (design 9): where the sound goes now and what that means. */
data class PsyOutputPanel(val device: String, val state: String, val explanation: String, val hint: String?)

/** Shown under "Über HDMI / eARC" when the sound does not go out over HDMI now. */
private val HDMI_HINT get() = tr("DTS-HD und TrueHD gehen unverändert an den Receiver.", "DTS-HD and TrueHD go to the receiver unchanged.")

fun outputPanel(device: PsyAudioDevice, passthrough: Boolean): PsyOutputPanel {
	val bitstream = device in bitstreamDevices
	val explanation = when {
		device == PsyAudioDevice.BLUETOOTH -> tr("Bluetooth kann keine Mehrkanal-Formate durchreichen. Die App dekodiert und schickt Stereo.", "Bluetooth cannot pass multichannel formats through. The app decodes and sends stereo.")
		device == PsyAudioDevice.SPEAKER -> tr("Der eingebaute Lautsprecher spielt Stereo. Die App dekodiert jede Spur.", "The built-in speaker plays stereo. The app decodes every track.")
		bitstream && passthrough -> tr("Die Spur geht unverändert an den Receiver, er dekodiert sie.", "The track goes to the receiver unchanged, it decodes it.")
		bitstream -> tr("Das Gerät am ${device.label} nimmt dieses Format nicht an. Die App dekodiert und schickt PCM.", "The device on ${device.label} does not take this format. The app decodes and sends PCM.")
		else -> tr("Die App dekodiert die Spur.", "The app decodes the track.")
	}
	return PsyOutputPanel(
		device = device.label,
		state = if (passthrough) tr("durchgereicht", "passed through") else tr("dekodiert", "decoded"),
		explanation = explanation,
		hint = HDMI_HINT.takeIf { !bitstream },
	)
}
