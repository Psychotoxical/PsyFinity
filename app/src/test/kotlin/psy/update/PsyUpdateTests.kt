package org.jellyfin.androidtv.psy.update

import java.net.InetSocketAddress
import java.io.IOException
import io.mockk.verify
import io.mockk.mockk
import io.mockk.every
import io.kotest.assertions.throwables.shouldThrow
import com.sun.net.httpserver.HttpServer
import android.content.pm.PackageInstaller
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyUpdateTests : FunSpec({
	test("a higher version on GitHub is an update, the same or a lower one is not") {
		isNewer(latest = "1.0.1", current = "1.0.0") shouldBe true
		isNewer(latest = "v1.1.0", current = "1.0.9") shouldBe true
		isNewer(latest = "2.0.0", current = "1.10.3") shouldBe true
		isNewer(latest = "1.0.0", current = "1.0.0") shouldBe false
		isNewer(latest = "1.0.0", current = "1.2.0") shouldBe false
	}

	test("development builds never ask for an update") {
		isNewer(latest = "1.0.0", current = "0.0.0-dev.1") shouldBe false
		updatesEnabled("0.0.0-dev.1") shouldBe false
		updatesEnabled("1.0.0") shouldBe true
	}

	test("the release text comes with the fixed APK file") {
		val json = """
			{"tag_name": "v1.1.0", "body": "## Added\n\n- Update checker.", "draft": false, "prerelease": false,
			 "assets": [
			   {"name": "PsyFinity-1.1.0.apk", "size": 28000000, "browser_download_url": "https://example.org/PsyFinity-1.1.0.apk"},
			   {"name": "PsyFinity.apk", "size": 28000001, "browser_download_url": "https://example.org/PsyFinity.apk"}
			 ]}
		""".trimIndent()
		parseRelease(json) shouldBe PsyRelease("1.1.0", "## Added\n\n- Update checker.", "https://example.org/PsyFinity.apk", 28000001)
	}

	test("a release without the APK is no update") {
		parseRelease("""{"tag_name": "v1.1.0", "body": "", "assets": []}""") shouldBe null
	}

	test("the release text is shortened to its bullet points for the dialog") {
		releaseSummary("## Added\n\n- Update checker.\n- Wordmarks.\n\n## Download\n\n| a | b |") shouldBe listOf("Update checker.", "Wordmarks.")
	}

	test("a refused check or a release without the APK is an error, not the newest version") {
		var status = 403
		var body = "{}"
		val server = HttpServer.create(InetSocketAddress("localhost", 0), 0).apply {
			createContext("/") { exchange ->
				exchange.sendResponseHeaders(status, body.length.toLong())
				exchange.responseBody.use { it.write(body.toByteArray()) }
			}
			start()
		}
		val url = "http://localhost:${server.address.port}/"
		try {
			shouldThrow<IOException> { fetchRelease(url, "1.0.0") }
			status = 200
			body = """{"tag_name": "v1.1.0", "assets": []}"""
			shouldThrow<IOException> { fetchRelease(url, "1.0.0") }
			body = """{"tag_name": "v1.1.0", "assets": [{"name": "PsyFinity.apk", "browser_download_url": "https://example.org/PsyFinity.apk"}]}"""
			fetchRelease(url, "1.0.0").version shouldBe "1.1.0"
		} finally {
			server.stop(0)
		}
	}

	test("an install session that could not be filled is given up") {
		val installer = mockk<PackageInstaller>(relaxed = true) { every { createSession(any()) } returns 7 }
		installer.handOver(mockk()) { _, _ -> }
		verify(exactly = 0) { installer.abandonSession(any()) }

		shouldThrow<IOException> { installer.handOver(mockk()) { _, _ -> throw IOException("no space left") } }
		verify { installer.abandonSession(7) }
	}
})
