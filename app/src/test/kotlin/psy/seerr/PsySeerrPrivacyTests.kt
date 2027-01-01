package org.jellyfin.androidtv.psy.seerr

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsySeerrPrivacyTests : FunSpec({
	test("an error names the call but not what was asked for") {
		FakeSeerr { null }.use { seerr ->
			val error = shouldThrow<PsySeerrException> { seerr.client().search("private words") }
			error.code shouldBe 500
			error.message shouldBe "Seerr GET /api/v1/search: 500"
		}
	}
})
