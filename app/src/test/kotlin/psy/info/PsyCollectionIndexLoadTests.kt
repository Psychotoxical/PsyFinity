package org.jellyfin.androidtv.psy.info

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import java.util.UUID

class PsyCollectionIndexLoadTests : FunSpec({
	val movie = UUID.randomUUID()
	fun items(vararg ids: UUID) =
		ids.joinToString(",", "{\"Items\":[", "],\"TotalRecordCount\":1,\"StartIndex\":0}") { """{"Id":"$it","Type":"BoxSet","MediaType":"Unknown"}""" }

	test("the next account gets its own collections") {
		var account = "a"
		var set = UUID.randomUUID()
		var first = true
		val api = FakeApiClient { if (first) items(set).also { first = false } else items(movie).also { first = true } }
		val index = PsyCollectionIndex(api) { account }
		index.collectionOf(movie)?.id shouldBe set
		index.collectionOf(movie)?.id shouldBe set
		api.requests.size shouldBe 2

		account = "b"
		set = UUID.randomUUID()
		index.collectionOf(movie)?.id shouldBe set
	}

	test("a collection that could not be read is tried again") {
		val set = UUID.randomUUID()
		var calls = 0
		val api = FakeApiClient {
			when (++calls) {
				1 -> items(set)
				2 -> throw ApiClientException("server unreachable")
				else -> items(movie)
			}
		}
		val index = PsyCollectionIndex(api) { "a" }
		index.collectionOf(movie) shouldBe null
		index.collectionOf(movie)?.id shouldBe set
	}
})
