package org.jellyfin.androidtv.psy.player

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.RawResponse
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.exception.TimeoutException
import java.util.UUID

private const val FILM = "a3eb27c01b3efd7685f6f2f17e20bc2c"
private const val OTHER_FILM = "b3eb27c01b3efd7685f6f2f17e20bc2c"

private const val ANSWER = """{
	"Preview": false,
	"SomethingNew": 1,
	"People": [
		{ "Id": "61b0d738788a93e5906342b0022382d9", "Name": "First Actor", "Role": "Lead" },
		{ "Id": "6bd6346cf19e79aa2bcb96f33f637860", "Name": "Second Actor", "Role": "" },
		{ "Name": "Third Actor" }
	],
	"Scenes": [
		{ "Start": 0, "End": 29.029, "People": [2] },
		{ "Start": 29.029, "End": 40.04, "People": [0, 1, 7] },
		{ "Start": 50, "End": 60, "People": [0] }
	]
}"""

class PsySceneCastTests : FunSpec({
	fun answering(body: String) = mockk<ApiClient> {
		coEvery { request(any(), any(), any(), any(), any()) } returns RawResponse(body.toByteArray(), 200, emptyMap())
	}

	fun failing(error: Throwable) = mockk<ApiClient> {
		coEvery { request(any(), any(), any(), any(), any()) } throws error
	}

	test("the actors of the running scene are listed in the order of the server") {
		PsySceneTimeline.parse(ANSWER).actorsAt(35_000) shouldBe listOf(
			PsySceneActor(UUID.fromString("61b0d738-788a-93e5-9063-42b0022382d9"), "First Actor", "Lead"),
			PsySceneActor(UUID.fromString("6bd6346c-f19e-79aa-2bcb-96f33f637860"), "Second Actor", null),
		)
	}

	test("a scene starts at its first and ends before its last moment") {
		val timeline = PsySceneTimeline.parse(ANSWER)
		timeline.actorsAt(29_028).map { it.name } shouldBe listOf("Third Actor")
		timeline.actorsAt(29_029).map { it.name } shouldBe listOf("First Actor", "Second Actor")
	}

	test("between scenes and after the last one nobody is listed") {
		val timeline = PsySceneTimeline.parse(ANSWER)
		timeline.actorsAt(45_000).shouldBeEmpty()
		timeline.actorsAt(60_000).shouldBeEmpty()
	}

	test("the timeline is loaded once and belongs to its file only") {
		val api = answering(ANSWER)
		val cast = PsySceneCast()
		repeat(2) { cast.load(api, FILM) }
		cast.timelineOf(FILM).shouldNotBeNull()
		cast.timelineOf(OTHER_FILM).shouldBeNull()
		cast.timelineOf(null).shouldBeNull()
		coVerify(exactly = 1) { api.request(any(), "/XRay/Items/{itemId}", any(), any(), any()) }
	}

	test("a server without the plugin is asked once per file and offers nothing") {
		val api = failing(InvalidStatusException(404))
		val cast = PsySceneCast()
		repeat(2) { cast.load(api, FILM) }
		cast.timelineOf(FILM).shouldBeNull()
		coVerify(exactly = 1) { api.request(any(), any(), any(), any(), any()) }
	}

	test("a film without any recognised scene offers nothing") {
		val cast = PsySceneCast()
		cast.load(answering("""{ "Preview": true, "People": [], "Scenes": [] }"""), FILM)
		cast.timelineOf(FILM).shouldBeNull()
	}

	test("a lost connection or an unreadable answer does not disturb playback and is asked again") {
		val cast = PsySceneCast()
		cast.load(failing(TimeoutException("timeout")), FILM)
		cast.load(answering("<html>"), FILM)
		cast.timelineOf(FILM).shouldBeNull()
		cast.load(answering(ANSWER), FILM)
		cast.timelineOf(FILM).shouldNotBeNull()
	}
})
