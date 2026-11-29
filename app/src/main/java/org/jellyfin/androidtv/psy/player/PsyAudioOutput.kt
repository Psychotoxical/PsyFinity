package org.jellyfin.androidtv.psy.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioDeviceCallback
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MimeTypes
import org.jellyfin.androidtv.util.profile.codec.isPassthroughAudioAvailable

private val passthroughMimes = setOf(
	MimeTypes.AUDIO_AC3, MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC, MimeTypes.AUDIO_AC4,
	MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_DTS_EXPRESS, MimeTypes.AUDIO_DTS_X, MimeTypes.AUDIO_TRUEHD,
)

private fun deviceOf(type: Int): PsyAudioDevice = when (type) {
	AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_HEARING_AID, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_BLE_BROADCAST -> PsyAudioDevice.BLUETOOTH
	AudioDeviceInfo.TYPE_HDMI_EARC -> PsyAudioDevice.HDMI_EARC
	AudioDeviceInfo.TYPE_HDMI_ARC -> PsyAudioDevice.HDMI_ARC
	AudioDeviceInfo.TYPE_HDMI -> PsyAudioDevice.HDMI
	AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> PsyAudioDevice.SPEAKER
	AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> PsyAudioDevice.USB
	else -> PsyAudioDevice.OTHER
}

private val priority = listOf(
	PsyAudioDevice.BLUETOOTH, PsyAudioDevice.HDMI_EARC, PsyAudioDevice.HDMI_ARC, PsyAudioDevice.HDMI, PsyAudioDevice.USB, PsyAudioDevice.SPEAKER,
)

/** The output media audio goes to right now. */
fun currentAudioDevice(context: Context): PsyAudioDevice {
	val audioManager = context.getSystemService(AudioManager::class.java) ?: return PsyAudioDevice.OTHER
	if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
		val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build()
		audioManager.getAudioDevicesForAttributes(attributes).firstOrNull()?.let { return deviceOf(it.type) }
	}
	val present = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { deviceOf(it.type) }.toSet()
	return priority.firstOrNull { it in present } ?: PsyAudioDevice.OTHER
}

/** True when [mime] (the format the player feeds to the audio output) goes out as a bitstream on the current output. */
fun isPassedThrough(context: Context, mime: String?): Boolean =
	passthroughOn(currentAudioDevice(context), mime != null && mime in passthroughMimes && isPassthroughAudioAvailable(context, mime))

/**
 * Watches the audio output while a video plays (Bluetooth ↔ HDMI/eARC). When the running audio was passed
 * through and the new output cannot take it as a bitstream, [onLostPassthrough] asks for a new stream at the
 * current position; otherwise ExoPlayer adapts by itself.
 */
class PsyAudioDeviceWatcher(
	private val context: Context,
	private val currentMime: () -> String?,
	private val onLostPassthrough: () -> Unit,
) {
	private val audioManager = context.getSystemService(AudioManager::class.java)
	private val handler = Handler(Looper.getMainLooper())
	private var lastDevice: PsyAudioDevice? = null
	private var lastPassthrough = false
	private var running = false

	// What actually goes out right now (device and its capability for the playing format), sampled every few
	// seconds: after a switch the old device can no longer be asked.
	private val sample = object : Runnable {
		override fun run() {
			if (!running) return
			lastPassthrough = isPassedThrough(context, currentMime())
			handler.postDelayed(this, 5_000)
		}
	}

	private val evaluate = Runnable {
		if (!running) return@Runnable
		val device = currentAudioDevice(context)
		val before = lastDevice
		lastDevice = device
		if (before == null || before == device) return@Runnable
		val passthroughNow = isPassedThrough(context, currentMime())
		val lost = needsNewStream(lastPassthrough, passthroughNow)
		lastPassthrough = passthroughNow
		if (lost) onLostPassthrough()
	}

	private val callback = object : AudioDeviceCallback() {
		override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = schedule()
		override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = schedule()
	}

	// Routing settles a moment after the device list changes; several changes in a row count once.
	private fun schedule() {
		handler.removeCallbacks(evaluate)
		handler.postDelayed(evaluate, 700)
	}

	fun start() {
		if (running || audioManager == null) return
		running = true
		lastDevice = currentAudioDevice(context)
		handler.post(sample)
		audioManager.registerAudioDeviceCallback(callback, handler)
	}

	fun stop() {
		if (!running) return
		running = false
		handler.removeCallbacks(evaluate)
		handler.removeCallbacks(sample)
		audioManager?.unregisterAudioDeviceCallback(callback)
	}
}
