package org.jellyfin.androidtv.psy.seerr

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class PsySeerrGoneTests : FunSpec({
	test("a title Seerr calls available but Jellyfin no longer has is gone") {
		libraryState(PsyWishState.AVAILABLE, inLibrary = false) shouldBe PsyWishState.GONE
		libraryState(PsyWishState.PARTLY, inLibrary = false) shouldBe PsyWishState.GONE
		libraryState(PsyWishState.AVAILABLE, inLibrary = true) shouldBe PsyWishState.AVAILABLE
		// Jellyfin not reachable: keep what Seerr says.
		libraryState(PsyWishState.AVAILABLE, inLibrary = null) shouldBe PsyWishState.AVAILABLE
		libraryState(PsyWishState.REQUESTED, inLibrary = false) shouldBe PsyWishState.REQUESTED
	}

	test("a gone title is wished again by managers; others get a note") {
		lineAction(PsyWishState.GONE, approving = false, area = PsyWishArea.SEARCH, manager = true) shouldBe PsyWishAction.REWISH
		lineAction(PsyWishState.GONE, approving = false, area = PsyWishArea.MINE, manager = true) shouldBe PsyWishAction.REWISH
		lineAction(PsyWishState.GONE, approving = false, area = PsyWishArea.SEARCH) shouldBe PsyWishAction.GONE_NOTE
		lineAction(PsyWishState.GONE, approving = false, area = PsyWishArea.MINE) shouldBe PsyWishAction.GONE_NOTE
	}

	test("a wished series can get more seasons: from the search directly, from own wishes after asking") {
		lineAction(PsyWishState.REQUESTED, approving = false, area = PsyWishArea.SEARCH, isTv = true) shouldBe PsyWishAction.WISH
		lineAction(PsyWishState.APPROVED, approving = false, area = PsyWishArea.POPULAR, isTv = true) shouldBe PsyWishAction.WISH
		lineAction(PsyWishState.REQUESTED, approving = false, area = PsyWishArea.MINE, isTv = true) shouldBe PsyWishAction.MORE
		lineAction(PsyWishState.APPROVED, approving = false, area = PsyWishArea.MINE, isTv = true) shouldBe PsyWishAction.MORE
		// Movies stay as they were.
		lineAction(PsyWishState.REQUESTED, approving = false, area = PsyWishArea.SEARCH) shouldBe PsyWishAction.NONE
		lineAction(PsyWishState.REQUESTED, approving = false, area = PsyWishArea.MINE) shouldBe PsyWishAction.WITHDRAW
	}

	test("a waiting wish can be taken back by everybody, an approved one only by managers") {
		canWithdraw(PsyWishState.REQUESTED, manager = false) shouldBe true
		canWithdraw(PsyWishState.APPROVED, manager = false) shouldBe false
		canWithdraw(PsyWishState.APPROVED, manager = true) shouldBe true
	}

	test("seasons asked for in a wish count as wished, declined and finished wishes do not") {
		val tv = SeerrTvDetails(
			id = 1,
			seasons = (1..4).map { SeerrSeason(seasonNumber = it) },
			mediaInfo = SeerrMediaInfo(
				status = 2,
				requests = listOf(
					SeerrRequest(id = 1, status = 1, seasons = listOf(SeerrRequestSeason(1))),
					SeerrRequest(id = 2, status = 2, seasons = listOf(SeerrRequestSeason(2))),
					SeerrRequest(id = 3, status = 3, seasons = listOf(SeerrRequestSeason(3))),
					SeerrRequest(id = 4, status = 1, is4k = true, seasons = listOf(SeerrRequestSeason(4))),
				),
			),
		)
		seasonStates(tv) shouldBe mapOf(
			1 to PsyWishState.REQUESTED,
			2 to PsyWishState.APPROVED,
			3 to PsyWishState.WISHABLE,
			4 to PsyWishState.WISHABLE,
		)
	}

	test("Seerr's TV answer with requests in the media info is read") {
		val tv = parseTvDetails(
			"""{"id":7,"name":"Serie","seasons":[{"seasonNumber":1},{"seasonNumber":2}],
			"mediaInfo":{"id":31,"status":2,"seasons":[],"requests":[{"id":9,"status":1,"is4k":false,"seasons":[{"id":1,"seasonNumber":1,"status":1}]}]}}""",
		)
		tv.mediaInfo?.id shouldBe 31
		seasonStates(tv) shouldBe mapOf(1 to PsyWishState.REQUESTED, 2 to PsyWishState.WISHABLE)
	}
})
