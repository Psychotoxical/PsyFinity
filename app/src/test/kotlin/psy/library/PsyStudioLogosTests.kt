package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyStudioLogosTests : FunSpec({
	test("names become file keys without case, accents or punctuation") {
		studioKey("Warner Bros. Pictures") shouldBe "warnerbrospictures"
		studioKey("20th Century Fox") shouldBe "20thcenturyfox"
		studioKey("Studiocanal") shouldBe "studiocanal"
		studioKey("Constantin Film Produktion") shouldBe "constantinfilmproduktion"
		studioKey("Gaumont Télévision") shouldBe "gaumonttelevision"
	}

	test("the first studio with a logo wins, common endings are tried away") {
		val logos = setOf("universalpictures", "warnerbros", "studiocanal")
		studioLogoKey(listOf("SLM Production Group", "Universal Pictures"), logos) shouldBe "universalpictures"
		studioLogoKey(listOf("Warner Bros. Pictures"), logos) shouldBe "warnerbros"
		studioLogoKey(listOf("StudioCanal GmbH"), logos) shouldBe "studiocanal"
		studioLogoKey(listOf("Unknown Films"), logos) shouldBe null
		studioLogoKey(emptyList(), logos) shouldBe null
	}
})
