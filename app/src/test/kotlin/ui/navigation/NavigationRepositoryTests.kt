package org.jellyfin.androidtv.ui.navigation

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.mockk

class NavigationRepositoryTests : FunSpec({
	val home = mockk<Destination.Fragment>()
	val other = mockk<Destination.Fragment>()

	test("replacing the first page leaves nothing to go back to") {
		val repository = NavigationRepositoryImpl(home)
		repository.reset(home)
		repository.navigate(other, replace = true)
		repository.canGoBack shouldBe false
		repository.goBack() shouldBe false
	}

	test("replacing a later page keeps the way back") {
		val repository = NavigationRepositoryImpl(home)
		repository.navigate(other)
		repository.navigate(home, replace = true)
		repository.goBack() shouldBe true
		repository.canGoBack shouldBe false
	}
})
