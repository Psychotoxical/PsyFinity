package org.jellyfin.androidtv.psy.info

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

class PsyCollectionIndexTests : FunSpec({
	fun set(name: String) = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.BOX_SET, name = name)

	test("every movie points to its collection, movies outside any collection to none") {
		val a = set("Reihe A")
		val b = set("Reihe B")
		val m1 = UUID.randomUUID()
		val m2 = UUID.randomUUID()
		val m3 = UUID.randomUUID()
		val index = collectionIndex(listOf(a to listOf(m1, m2), b to listOf(m3)))
		index[m1] shouldBe a
		index[m2] shouldBe a
		index[m3] shouldBe b
		index[UUID.randomUUID()] shouldBe null
	}

	test("a movie in two collections keeps the first one") {
		val a = set("Reihe A")
		val b = set("Reihe B")
		val m = UUID.randomUUID()
		collectionIndex(listOf(a to listOf(m), b to listOf(m)))[m] shouldBe a
	}
})
