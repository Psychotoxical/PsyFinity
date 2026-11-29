package org.jellyfin.androidtv.psy.player

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyOutputTests : FunSpec({
	test("bluetooth decodes and points to HDMI for multichannel") {
		val panel = outputPanel(PsyAudioDevice.BLUETOOTH, passthrough = false)
		panel.device shouldBe "Bluetooth"
		panel.state shouldBe "dekodiert"
		panel.explanation shouldBe "Bluetooth kann keine Mehrkanal-Formate durchreichen. Die App dekodiert und schickt Stereo."
		panel.hint shouldBe "DTS-HD und TrueHD gehen unverändert an den Receiver."
	}

	test("eARC with passthrough sends the track unchanged and needs no hint") {
		val panel = outputPanel(PsyAudioDevice.HDMI_EARC, passthrough = true)
		panel.device shouldBe "eARC"
		panel.state shouldBe "durchgereicht"
		panel.explanation shouldBe "Die Spur geht unverändert an den Receiver, er dekodiert sie."
		panel.hint shouldBe null
	}

	test("HDMI without passthrough decodes to PCM") {
		val panel = outputPanel(PsyAudioDevice.HDMI, passthrough = false)
		panel.explanation shouldBe "Das Gerät am HDMI nimmt dieses Format nicht an. Die App dekodiert und schickt PCM."
		panel.hint shouldBe null
	}

	test("the speaker plays stereo") {
		val panel = outputPanel(PsyAudioDevice.SPEAKER, passthrough = false)
		panel.explanation shouldBe "Der eingebaute Lautsprecher spielt Stereo. Die App dekodiert jede Spur."
		panel.hint shouldBe "DTS-HD und TrueHD gehen unverändert an den Receiver."
	}
})
