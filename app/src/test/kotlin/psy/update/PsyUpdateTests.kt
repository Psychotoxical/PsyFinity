package org.jellyfin.androidtv.psy.update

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
})
