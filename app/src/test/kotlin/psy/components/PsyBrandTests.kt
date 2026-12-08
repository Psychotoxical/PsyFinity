package org.jellyfin.androidtv.psy.components

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsyBrandTests : FunSpec({
	afterTest { PsyLanguage.set("de") }

	test("the motto is spelled exactly as the brand fixes it") {
		PSYFINITY_MOTTO shouldBe "Unleash Your Movies"
	}

	test("the motto stays English in every app language") {
		PsyLanguage.set("de")
		PSYFINITY_MOTTO shouldBe "Unleash Your Movies"
		PsyLanguage.set("fr")
		PSYFINITY_MOTTO shouldBe "Unleash Your Movies"
	}
})
