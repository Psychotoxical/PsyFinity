package org.jellyfin.androidtv.integration

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.time.LocalDateTime
import java.util.UUID

class WatchNextTests : FunSpec({
	fun item(id: UUID, played: LocalDateTime?) =
		BaseItemDto(id = id, type = BaseItemKind.MOVIE, userData = mockk { every { lastPlayedDate } returns played })

	val id = UUID.randomUUID()
	val monday = LocalDateTime.of(2027, 1, 4, 20, 0)

	test("an item taken out of watch next stays out, also after the next updates") {
		val movie = item(id, monday)
		val other = item(UUID.randomUUID(), monday)
		val hidden = emptySet<String>().keepHidden(setOf(id.toString()), listOf(movie, other))
		hidden shouldBe setOf(movie.watchNextKey)
		hidden.keepHidden(emptySet(), listOf(movie, other)) shouldBe hidden
		// Gone from the list of the server for a while
		hidden.keepHidden(emptySet(), listOf(other)) shouldBe hidden
	}

	test("watching it again brings it back") {
		val hidden = setOf(item(id, monday).watchNextKey)
		hidden.keepHidden(emptySet(), listOf(item(id, monday.plusDays(1)))) shouldBe emptySet()
	}
})
