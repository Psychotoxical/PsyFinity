package org.jellyfin.androidtv.psy.seerr

import io.kotest.assertions.nondeterministic.eventually
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class PsyWishesTests : FunSpec({
	beforeTest { Dispatchers.setMain(Dispatchers.Default.limitedParallelism(1)) }
	afterTest { Dispatchers.resetMain() }

	fun request(id: Int) = """{"id":$id,"status":1,"type":"movie","media":{"tmdbId":$id,"status":2},"requestedBy":{"id":2,"displayName":"Other"}}"""

	/** [count] open wishes, newest first; the details of the titles in [unknown] cannot be loaded. */
	fun seerr(count: Int, unknown: Set<Int> = emptySet(), refuse: (String) -> Boolean = { false }) = FakeSeerr { call ->
		val path = call.substringAfter("/api/v1/")
		when {
			refuse(call) -> null
			path.startsWith("request?") -> {
				val skip = Regex("skip=(\\d+)").find(path)?.groupValues?.get(1)?.toInt() ?: 0
				(1..count).drop(skip).take(100).joinToString(",", """{"results":[""", "]}") { request(it) }
			}
			path.startsWith("movie/") -> {
				val id = path.substringAfter("movie/").substringBefore("?").toInt()
				if (id in unknown) null else """{"id":$id,"title":"Movie $id","mediaInfo":{"id":${id + 1000},"status":2}}"""
			}
			path.startsWith("discover/trending") -> """{"results":[]}"""
			else -> ""
		}
	}

	fun viewModel(seerr: FakeSeerr, jellyfin: ApiClient = FakeApiClient()) =
		PsyWishesViewModel(seerr.client(), mockk(relaxed = true) { every { look(any(), any()) } returns emptySet() }, jellyfin)

	suspend fun PsyWishesViewModel.ready(size: Int): PsyWishesState.Ready {
		eventually(5.seconds) { state.value.shouldBeInstanceOf<PsyWishesState.Ready>().lines shouldHaveSize size }
		return state.value as PsyWishesState.Ready
	}

	test("all wishes are counted and their lines load while moving down") {
		seerr(count = 130).use { seerr ->
			val viewModel = viewModel(seerr)
			viewModel.setArea(PsyWishArea.OPEN)
			viewModel.ready(40).total shouldBe 130

			viewModel.onFocused(5)
			viewModel.onFocused(35)
			viewModel.ready(80).lines.map { it.tmdbId } shouldBe (1..80).toList()
			viewModel.onFocused(79)
			viewModel.ready(120)
			viewModel.onFocused(119)
			viewModel.ready(130).lines.last().title shouldBe "Movie 130"
		}
	}

	test("changing the area takes the old lines away at once") {
		seerr(count = 3).use { seerr ->
			val viewModel = viewModel(seerr)
			viewModel.setArea(PsyWishArea.OPEN)
			viewModel.ready(3)
			viewModel.setArea(PsyWishArea.MINE)
			viewModel.state.value shouldBe PsyWishesState.Loading
		}
	}

	test("a wish whose details cannot be loaded stays in the list") {
		seerr(count = 3, unknown = setOf(2)).use { seerr ->
			val viewModel = viewModel(seerr)
			viewModel.setArea(PsyWishArea.OPEN)
			val line = viewModel.ready(3).lines[1]
			line.requestId shouldBe 2
			line.state shouldBe PsyWishState.REQUESTED
			line.title shouldNotBe ""
		}
	}

	val gone = PsyWishLine(7, false, "Movie 7", null, null, null, null, PsyWishState.GONE, null, mediaId = 70)
	val nothing = """{"Items":[],"TotalRecordCount":0,"StartIndex":0}"""
	val found = """{"Items":[{"Id":"${UUID.randomUUID()}","Type":"Movie","ProviderIds":{"Tmdb":"7"},"MediaType":"Video"}],"TotalRecordCount":1,"StartIndex":0}"""

	test("a title that is in Jellyfin after all is not deleted in Seerr") {
		seerr(count = 0).use { seerr ->
			val viewModel = viewModel(seerr, FakeApiClient { found })
			viewModel.wish(gone, emptyList())
			eventually(5.seconds) { viewModel.note.value shouldNotBe null }
			seerr.calls shouldNotContain "DELETE /api/v1/media/70"
			seerr.calls shouldNotContain "POST /api/v1/request"
		}
	}

	test("nothing is deleted in Seerr while Jellyfin does not answer") {
		seerr(count = 0).use { seerr ->
			val viewModel = viewModel(seerr, FakeApiClient { throw ApiClientException("server unreachable") })
			viewModel.wish(gone, emptyList())
			eventually(5.seconds) { viewModel.note.value shouldNotBe null }
			seerr.calls shouldNotContain "DELETE /api/v1/media/70"
		}
	}

	test("a title that is really gone is reset and wished, and a failure in between is told apart") {
		seerr(count = 0).use { seerr ->
			viewModel(seerr, FakeApiClient { nothing }).wish(gone, emptyList())
			eventually(5.seconds) { seerr.calls.filter { "GET" !in it } shouldBe listOf("DELETE /api/v1/media/70", "POST /api/v1/request") }
		}
		seerr(count = 0, refuse = { it.startsWith("POST") }).use { seerr ->
			val viewModel = viewModel(seerr, FakeApiClient { nothing })
			viewModel.wish(gone, emptyList())
			eventually(5.seconds) { viewModel.note.value?.contains("Seerr") shouldBe true }
			seerr.calls shouldContain "DELETE /api/v1/media/70"
		}
	}

	test("the seasons of the 4K copies are told apart from the normal ones") {
		val tv = parseTvDetails(
			"""{"id":7,"name":"Series","seasons":[{"seasonNumber":1},{"seasonNumber":2},{"seasonNumber":3}],
			"mediaInfo":{"id":31,"status":4,"status4k":4,"seasons":[{"seasonNumber":1,"status":5,"status4k":1},{"seasonNumber":3,"status":1,"status4k":5}],
			"requests":[{"id":9,"status":1,"is4k":true,"seasons":[{"id":1,"seasonNumber":2,"status":1}]}]}}""",
		)
		seasonStates(tv) shouldBe mapOf(1 to PsyWishState.AVAILABLE, 2 to PsyWishState.WISHABLE, 3 to PsyWishState.WISHABLE)
		seasonStates(tv, is4k = true) shouldBe mapOf(1 to PsyWishState.WISHABLE, 2 to PsyWishState.REQUESTED, 3 to PsyWishState.AVAILABLE)
	}
})
