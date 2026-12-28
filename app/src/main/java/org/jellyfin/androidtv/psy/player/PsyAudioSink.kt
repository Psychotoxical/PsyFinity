package org.jellyfin.androidtv.psy.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioOutputProvider.FormatConfig
import androidx.media3.exoplayer.audio.AudioOutputProvider.FormatSupport
import androidx.media3.exoplayer.audio.AudioOutputProvider.OutputConfig
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioOutputProvider
import androidx.media3.extractor.DtsUtil

/**
 * Upper limit of the DTS-HD output buffer. ExoPlayer asks for one second at the highest DTS-HD rate (2.25 MB),
 * which the audio service rounds up to 4 MB: more than a Fire TV Cube has for a track, so playback fails there.
 * 1 MB still holds about half a second at the highest rate and more at usual film rates.
 */
const val DTS_HD_BUFFER_LIMIT = 1024 * 1024

/** Buffer size to ask for instead of [size]; never below [minimum], the least the output accepts. */
fun passthroughBufferSize(size: Int, minimum: Int, encoding: Int): Int =
	if (encoding == C.ENCODING_DTS_HD) minOf(size, maxOf(DTS_HD_BUFFER_LIMIT, minimum)) else size

/**
 * The format to offer the output for [mime], or null when neither works. Some devices (Fire TV Cube) only
 * announce DTS-HD, yet take plain DTS under that name, since every DTS-HD stream contains a DTS core.
 */
fun passthroughMime(mime: String, supported: (String) -> Boolean): String? = when {
	supported(mime) -> mime
	mime == MimeTypes.AUDIO_DTS && supported(MimeTypes.AUDIO_DTS_HD) -> MimeTypes.AUDIO_DTS_HD
	else -> null
}

/** Sends plain DTS as DTS-HD where the output only knows the latter. */
@OptIn(UnstableApi::class)
private class PsyAudioOutputProvider(private val output: AudioOutputProvider) : ForwardingAudioOutputProvider(output) {
	override fun getFormatSupport(formatConfig: FormatConfig): FormatSupport = output.getFormatSupport(resolve(formatConfig))

	override fun getOutputConfig(formatConfig: FormatConfig): OutputConfig = output.getOutputConfig(resolve(formatConfig))

	private fun resolve(config: FormatConfig): FormatConfig {
		val mime = config.format.sampleMimeType
		if (mime != MimeTypes.AUDIO_DTS) return config
		val target = passthroughMime(mime) { candidate ->
			output.getFormatSupport(config.withMime(candidate)).supportLevel != AudioOutputProvider.FORMAT_UNSUPPORTED
		}
		return if (target == null || target == mime) config else config.withMime(target)
	}

	private fun FormatConfig.withMime(mime: String): FormatConfig =
		if (format.sampleMimeType == mime) this
		else FormatConfig.Builder(format.buildUpon().setSampleMimeType(mime).setCodecs(null).withDtsBitrate(format).build())
			.setAudioAttributes(audioAttributes)
			.setPreferredDevice(preferredDevice)
			.setEnableHighResolutionPcmOutput(enableHighResolutionPcmOutput)
			.setEnablePlaybackParameters(enablePlaybackParameters)
			.setEnableOffload(enableOffload)
			.setEnableTunneling(enableTunneling)
			.setAudioSessionId(audioSessionId)
			.setVirtualDeviceId(virtualDeviceId)
			.setPreferredBufferSize(preferredBufferSize)
			.build()

	/** Without a known rate the buffer would be sized for the much larger DTS-HD and hold several seconds. */
	private fun Format.Builder.withDtsBitrate(format: Format): Format.Builder =
		if (format.bitrate == Format.NO_VALUE) setAverageBitrate(DtsUtil.DTS_MAX_RATE_BYTES_PER_SECOND * 8) else this
}

/** ExoPlayer's renderers with PsyFinity's bitstream output. */
@OptIn(UnstableApi::class)
class PsyRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
	override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink {
		val defaults = DefaultAudioSink.AudioTrackBufferSizeProvider.DEFAULT
		val output = AudioTrackAudioOutputProvider.Builder(context)
			.setAudioTrackBufferSizeProvider { minimum, encoding, mode, frameSize, sampleRate, bitrate, speed ->
				val size = defaults.getBufferSizeInBytes(minimum, encoding, mode, frameSize, sampleRate, bitrate, speed)
				if (mode == DefaultAudioSink.OUTPUT_MODE_PASSTHROUGH) passthroughBufferSize(size, minimum, encoding) else size
			}
			.build()
		return DefaultAudioSink.Builder(context)
			.setEnableFloatOutput(enableFloatOutput)
			.setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
			.setAudioOutputProvider(PsyAudioOutputProvider(output))
			.build()
	}
}
