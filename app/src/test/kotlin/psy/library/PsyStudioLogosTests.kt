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

	test("logos get about the same area: wide wordmarks flatter, square symbols taller") {
		studioLogoSize(aspect = 4f, area = 3600f, maxWidth = 200f, maxHeight = 46f) shouldBe (120f to 30f)
		studioLogoSize(aspect = 1f, area = 3600f, maxWidth = 200f, maxHeight = 46f) shouldBe (46f to 46f)
		studioLogoSize(aspect = 16f, area = 3600f, maxWidth = 200f, maxHeight = 46f) shouldBe (200f to 12.5f)
	}

	test("a logo that is mostly a filled block counts as a block") {
		isBlockLogo(opaqueShare = 0.8f) shouldBe true
		isBlockLogo(opaqueShare = 0.35f) shouldBe false
	}
})
