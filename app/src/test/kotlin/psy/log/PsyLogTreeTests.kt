package org.jellyfin.androidtv.psy.log

import android.util.Log
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyLogTreeTests : FunSpec({
	test("addresses and keys are taken out of the log") {
		redactLog("Playing https://media.example.org:8920/Videos/1/stream?api_key=abc&static=true now") shouldBe "Playing <address> now"
		redactLog("socket ws://10.0.0.2/socket") shouldBe "socket <address>"
		redactLog("Seerr GET /check?secret=abc123&x=1: 500") shouldBe "Seerr GET /check?secret=<hidden>&x=1: 500"
		redactLog("Videos/1/stream?ApiKey=abc") shouldBe "Videos/1/stream?ApiKey=<hidden>"
	}

	test("network errors do not name the server") {
		redactLog("Unable to resolve host \"media.example.org\": No address associated with hostname") shouldBe
			"Unable to resolve host <address>: No address associated with hostname"
		redactLog("Failed to connect to media.example.org/10.0.0.2:8096") shouldBe "Failed to connect to <address>"
		redactLog("failed to connect to /10.0.0.2 (port 8096) from /10.0.0.3 (port 4000)") shouldBe
			"failed to connect to <address> (port 8096) from /<address> (port 4000)"
		redactLog("Hostname media.example.org not verified") shouldBe "Hostname <address> not verified"
	}

	test("other messages stay as they are") {
		val text = "java.io.IOException: Failed to connect to server\n\tat a.b.C.d(C.kt:12)\nVersion 10.11.2, 1920x1080@23.976"
		redactLog(text) shouldBe text
	}

	test("details are written in development builds only") {
		PsyLogTree(verbose = false).isLoggable(null, Log.DEBUG) shouldBe false
		PsyLogTree(verbose = false).isLoggable(null, Log.INFO) shouldBe true
		PsyLogTree(verbose = true).isLoggable(null, Log.DEBUG) shouldBe true
	}
})
