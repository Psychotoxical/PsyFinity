package org.jellyfin.androidtv.psy.search

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

class PsySearchModelsTests : FunSpec({
	fun item(type: BaseItemKind, name: String) = BaseItemDto(id = UUID.randomUUID(), type = type, name = name)

	test("sections come in fixed order with a header each, empty groups are left out") {
		val movie = item(BaseItemKind.MOVIE, "Film A")
		val person = item(BaseItemKind.PERSON, "Person A")
		val rows = searchSections(mapOf(PsySearchGroup.PEOPLE to listOf(person), PsySearchGroup.MOVIES to listOf(movie), PsySearchGroup.SHOWS to emptyList()))
		rows shouldBe listOf(
			PsySearchRow.Header("Filme", 1),
			PsySearchRow.Hit(movie, PsySearchGroup.MOVIES),
			PsySearchRow.Header("Personen", 1),
			PsySearchRow.Hit(person, PsySearchGroup.PEOPLE),
		)
	}

	test("partial failures: hits are shown, no hits with a failure means not reachable") {
		val movie = item(BaseItemKind.MOVIE, "Film A")
		val ok = Result.success(listOf(movie))
		val none = Result.success(emptyList<BaseItemDto>())
		val failed = Result.failure<List<BaseItemDto>>(IllegalStateException("offline"))
		searchOutcome(mapOf(PsySearchGroup.MOVIES to ok, PsySearchGroup.SHOWS to failed)) shouldBe
			PsySearchOutcome.Hits(searchSections(mapOf(PsySearchGroup.MOVIES to listOf(movie))))
		searchOutcome(mapOf(PsySearchGroup.MOVIES to none, PsySearchGroup.SHOWS to failed)) shouldBe PsySearchOutcome.Failed
		searchOutcome(mapOf(PsySearchGroup.MOVIES to none, PsySearchGroup.SHOWS to none)) shouldBe PsySearchOutcome.Empty
	}

	test("a search starts from two characters, spaces do not count") {
		searchReady("") shouldBe false
		searchReady(" a ") shouldBe false
		searchReady("ab") shouldBe true
	}

	test("only the last of several quick searches runs") {
		val ran = mutableListOf<String>()
		runBlocking {
			val latest = PsyLatest(this, debounceMs = 50)
			latest.submit { ran += "a" }
			latest.submit { ran += "ab" }
			latest.submit {
				delay(10)
				ran += "abc"
			}
		}
		ran shouldBe listOf("abc")
	}

	test("a running search is cancelled by a newer one") {
		val ran = mutableListOf<String>()
		runBlocking {
			val latest = PsyLatest(this, debounceMs = 0)
			latest.submit {
				delay(200)
				ran += "old"
			}
			delay(20)
			latest.submit { ran += "new" }
		}
		ran shouldBe listOf("new")
	}
})
