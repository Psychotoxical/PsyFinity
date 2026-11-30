package org.jellyfin.androidtv.psy.seerr

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsySeerrTests : FunSpec({
	test("the address works with or without scheme, slash or api path") {
		seerrBaseUrl("192.168.1.5:5055") shouldBe "http://192.168.1.5:5055"
		seerrBaseUrl(" https://seerr.example.org/ ") shouldBe "https://seerr.example.org"
		seerrBaseUrl("http://host:5055/api/v1") shouldBe "http://host:5055"
		seerrBaseUrl("") shouldBe null
	}

	test("a search hit shows what Seerr knows about it") {
		wishState(null) shouldBe PsyWishState.WISHABLE
		wishState(SeerrMediaInfo(status = 1)) shouldBe PsyWishState.WISHABLE
		wishState(SeerrMediaInfo(status = 2)) shouldBe PsyWishState.REQUESTED
		wishState(SeerrMediaInfo(status = 3)) shouldBe PsyWishState.APPROVED
		wishState(SeerrMediaInfo(status = 4)) shouldBe PsyWishState.PARTLY
		wishState(SeerrMediaInfo(status = 5)) shouldBe PsyWishState.AVAILABLE
		wishState(SeerrMediaInfo(status = 7)) shouldBe PsyWishState.WISHABLE
	}

	test("a request shows its own state, a finished one what is on the server") {
		requestState(SeerrRequest(id = 1, status = 1)) shouldBe PsyWishState.REQUESTED
		requestState(SeerrRequest(id = 1, status = 2, media = SeerrMediaInfo(status = 3))) shouldBe PsyWishState.APPROVED
		requestState(SeerrRequest(id = 1, status = 2, media = SeerrMediaInfo(status = 5))) shouldBe PsyWishState.AVAILABLE
		requestState(SeerrRequest(id = 1, status = 3)) shouldBe PsyWishState.DECLINED
		requestState(SeerrRequest(id = 1, status = 4)) shouldBe PsyWishState.FAILED
	}

	test("admins and request managers may approve, others only wish") {
		canManageRequests(2) shouldBe true
		canManageRequests(16 or 32) shouldBe true
		canManageRequests(32) shouldBe false
		canRequest(32) shouldBe true
		canRequest(262144) shouldBe true
		canRequest(2) shouldBe true
		canRequest(0) shouldBe false
	}

	test("seasons on the server are done, the rest can be wished; specials stay out") {
		val tv = SeerrTvDetails(
			id = 1,
			name = "Serie",
			seasons = listOf(SeerrSeason(seasonNumber = 0), SeerrSeason(seasonNumber = 1), SeerrSeason(seasonNumber = 2), SeerrSeason(seasonNumber = 3)),
			mediaInfo = SeerrMediaInfo(status = 4, seasons = listOf(SeerrSeasonStatus(seasonNumber = 1, status = 5), SeerrSeasonStatus(seasonNumber = 2, status = 2))),
		)
		wishableSeasons(tv) shouldBe listOf(3)
		seasonStates(tv) shouldBe mapOf(1 to PsyWishState.AVAILABLE, 2 to PsyWishState.REQUESTED, 3 to PsyWishState.WISHABLE)
	}

	test("posters come from TMDB in a size that fits the right panel") {
		posterUrl("/abc.jpg") shouldBe "https://image.tmdb.org/t/p/w500/abc.jpg"
		posterUrl(null) shouldBe null
	}

	test("the session cookie is read from the login answer") {
		sessionCookie(listOf("connect.sid=s%3Aabc.def; Path=/; Expires=Wed, 30 Dec 2026 10:00:00 GMT; HttpOnly")) shouldBe "connect.sid=s%3Aabc.def"
		sessionCookie(listOf("other=1; Path=/")) shouldBe null
	}

	test("search results without a usable type are left out") {
		val page = parseSearch(
			"""{"page":1,"totalPages":1,"totalResults":3,"results":[
				{"id":1,"mediaType":"movie","title":"Film A","releaseDate":"2024-05-01","posterPath":"/a.jpg"},
				{"id":2,"mediaType":"tv","name":"Serie A","firstAirDate":"2021-01-01","mediaInfo":{"status":5,"jellyfinMediaId":"0123456789abcdef0123456789abcdef"}},
				{"id":3,"mediaType":"person","name":"Person A"}
			]}""",
		)
		page.results.map { it.title } shouldBe listOf("Film A", "Serie A")
		page.results[0].year shouldBe "2024"
		page.results[1].isTv shouldBe true
		page.results[1].mediaInfo?.jellyfinMediaId shouldBe "0123456789abcdef0123456789abcdef"
	}

	test("Jellyfin ids from Seerr come without dashes") {
		jellyfinUuid("0123456789abcdef0123456789abcdef").toString() shouldBe "01234567-89ab-cdef-0123-456789abcdef"
		jellyfinUuid("01234567-89ab-cdef-0123-456789abcdef").toString() shouldBe "01234567-89ab-cdef-0123-456789abcdef"
		jellyfinUuid("nope") shouldBe null
		jellyfinUuid(null) shouldBe null
	}

	test("OK on a line: open what is there, wish what is missing, ask a manager about open wishes") {
		lineAction(PsyWishState.AVAILABLE, approving = false, area = PsyWishArea.SEARCH) shouldBe PsyWishAction.OPEN
		lineAction(PsyWishState.WISHABLE, approving = false, area = PsyWishArea.SEARCH) shouldBe PsyWishAction.WISH
		lineAction(PsyWishState.PARTLY, approving = false, area = PsyWishArea.POPULAR) shouldBe PsyWishAction.WISH
		lineAction(PsyWishState.REQUESTED, approving = true, area = PsyWishArea.OPEN) shouldBe PsyWishAction.DECIDE
		lineAction(PsyWishState.REQUESTED, approving = false, area = PsyWishArea.SEARCH) shouldBe PsyWishAction.NONE
	}

	test("an own wish can be taken back while it waits; an approved one only by a manager, as Seerr allows") {
		lineAction(PsyWishState.REQUESTED, approving = false, area = PsyWishArea.MINE) shouldBe PsyWishAction.WITHDRAW
		lineAction(PsyWishState.APPROVED, approving = false, area = PsyWishArea.MINE) shouldBe PsyWishAction.NONE
		lineAction(PsyWishState.APPROVED, approving = false, area = PsyWishArea.MINE, manager = true) shouldBe PsyWishAction.WITHDRAW
		lineAction(PsyWishState.DECLINED, approving = false, area = PsyWishArea.MINE, manager = true) shouldBe PsyWishAction.WITHDRAW
		lineAction(PsyWishState.AVAILABLE, approving = false, area = PsyWishArea.MINE, manager = true) shouldBe PsyWishAction.OPEN
	}

	test("an own wish that arrived opens like any title of the library, also when only some seasons are there") {
		lineAction(PsyWishState.AVAILABLE, approving = false, area = PsyWishArea.MINE) shouldBe PsyWishAction.OPEN
		lineAction(PsyWishState.PARTLY, approving = false, area = PsyWishArea.MINE) shouldBe PsyWishAction.OPEN
	}

	test("search words keep their spaces as %20, which Seerr accepts") {
		seerrQueryValue("top gun") shouldBe "top%20gun"
		seerrQueryValue("Ä&b+c") shouldBe "%C3%84%26b%2Bc"
	}

	test("a Jellyfin title belongs to a wish when its TMDB id matches") {
		matchesTmdb(mapOf("Tmdb" to "744", "Imdb" to "tt1"), 744) shouldBe true
		matchesTmdb(mapOf("tmdb" to "744"), 744) shouldBe true
		matchesTmdb(mapOf("Tmdb" to "745"), 744) shouldBe false
		matchesTmdb(null, 744) shouldBe false
	}

	test("new open wishes count until the approver looked at them") {
		freshWishes(current = setOf(1, 2), seen = null, newWhenUnseen = true) shouldBe setOf(1, 2)
		freshWishes(current = setOf(1, 2, 3), seen = setOf(1, 2), newWhenUnseen = true) shouldBe setOf(3)
		freshWishes(current = setOf(1), seen = setOf(1, 2), newWhenUnseen = true) shouldBe emptySet()
	}

	test("arrived wishes count from the first check on, older ones do not light up") {
		freshWishes(current = setOf(4, 5), seen = null, newWhenUnseen = false) shouldBe emptySet()
		freshWishes(current = setOf(4, 5, 6), seen = setOf(4, 5), newWhenUnseen = false) shouldBe setOf(6)
	}
})
