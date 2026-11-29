package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.psy.library.PsyContextAction.DETAILS
import org.jellyfin.androidtv.psy.library.PsyContextAction.FAVORITE_ADD
import org.jellyfin.androidtv.psy.library.PsyContextAction.FAVORITE_REMOVE
import org.jellyfin.androidtv.psy.library.PsyContextAction.FIRST_UNWATCHED
import org.jellyfin.androidtv.psy.library.PsyContextAction.FROM_START
import org.jellyfin.androidtv.psy.library.PsyContextAction.MARK_PLAYED
import org.jellyfin.androidtv.psy.library.PsyContextAction.MARK_UNPLAYED
import org.jellyfin.androidtv.psy.library.PsyContextAction.NEXT_UP
import org.jellyfin.androidtv.psy.library.PsyContextAction.PLAY
import org.jellyfin.androidtv.psy.library.PsyContextAction.REMOVE_FROM_CONTINUE
import org.jellyfin.androidtv.psy.library.PsyContextAction.RESUME
import org.jellyfin.androidtv.psy.library.PsyContextAction.SHUFFLE
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.UserItemDataDto
import java.util.UUID

private fun item(type: BaseItemKind, positionTicks: Long = 0, played: Boolean = false, favorite: Boolean = false): BaseItemDto {
	val id = UUID.randomUUID()
	return BaseItemDto(
		id = id, type = type, name = "X",
		userData = UserItemDataDto(playbackPositionTicks = positionTicks, playCount = 0, isFavorite = favorite, played = played, key = "k", itemId = id),
	)
}

class PsyContextActionsTests : FunSpec({
	val minute = 600_000_000L

	test("started movie in continue watching") {
		contextActions(item(BaseItemKind.MOVIE, positionTicks = 46 * minute), inContinueList = true) shouldBe
			listOf(RESUME, FROM_START, DETAILS, MARK_PLAYED, FAVORITE_ADD, REMOVE_FROM_CONTINUE)
	}

	test("unstarted movie in the library") {
		contextActions(item(BaseItemKind.MOVIE), inContinueList = false) shouldBe listOf(PLAY, DETAILS, MARK_PLAYED, FAVORITE_ADD)
	}

	test("watched favourite episode") {
		contextActions(item(BaseItemKind.EPISODE, played = true, favorite = true), inContinueList = false) shouldBe
			listOf(PLAY, DETAILS, MARK_UNPLAYED, FAVORITE_REMOVE)
	}

	test("series offer next up, first unwatched and shuffle; never resume") {
		contextActions(item(BaseItemKind.SERIES, positionTicks = 5 * minute), inContinueList = false) shouldBe
			listOf(NEXT_UP, PLAY, FIRST_UNWATCHED, SHUFFLE, DETAILS, MARK_PLAYED, FAVORITE_ADD)
	}

	test("seasons offer first unwatched and shuffle, collections shuffle") {
		contextActions(item(BaseItemKind.SEASON), inContinueList = false) shouldBe listOf(PLAY, FIRST_UNWATCHED, SHUFFLE, DETAILS, MARK_PLAYED, FAVORITE_ADD)
		contextActions(item(BaseItemKind.BOX_SET), inContinueList = false) shouldBe listOf(PLAY, SHUFFLE, DETAILS, MARK_PLAYED, FAVORITE_ADD)
	}

	test("next up episode without position cannot be removed from continue watching") {
		contextActions(item(BaseItemKind.EPISODE), inContinueList = true) shouldBe listOf(PLAY, DETAILS, MARK_PLAYED, FAVORITE_ADD)
	}

	test("plain files have no details page") {
		contextActions(item(BaseItemKind.VIDEO, positionTicks = minute), inContinueList = false, isFile = true) shouldBe
			listOf(RESUME, FROM_START, MARK_PLAYED, FAVORITE_ADD)
	}

	test("the info page itself offers no Informationen") {
		contextActions(item(BaseItemKind.MOVIE), inContinueList = false, withDetails = false) shouldBe listOf(PLAY, MARK_PLAYED, FAVORITE_ADD)
	}

	test("music: play, shuffle, queue and instant mix, no watched marks") {
		contextActions(item(BaseItemKind.MUSIC_ALBUM), inContinueList = false) shouldBe
			listOf(PsyContextAction.PLAY, SHUFFLE, PsyContextAction.QUEUE, PsyContextAction.INSTANT_MIX, FAVORITE_ADD)
		contextActions(item(BaseItemKind.MUSIC_ARTIST, favorite = true), inContinueList = false) shouldBe
			listOf(PsyContextAction.PLAY, SHUFFLE, PsyContextAction.QUEUE, PsyContextAction.INSTANT_MIX, FAVORITE_REMOVE)
		// A started track still plays from the start: music has no resume point.
		contextActions(item(BaseItemKind.AUDIO, positionTicks = minute), inContinueList = false) shouldBe
			listOf(PsyContextAction.PLAY, PsyContextAction.QUEUE, PsyContextAction.INSTANT_MIX, FAVORITE_ADD)
		contextActions(item(BaseItemKind.PLAYLIST), inContinueList = false) shouldBe
			listOf(PsyContextAction.PLAY, SHUFFLE, PsyContextAction.QUEUE, PsyContextAction.INSTANT_MIX, FAVORITE_ADD)
		// The player cannot play a genre directly; the server builds an instant mix from it.
		contextActions(item(BaseItemKind.MUSIC_GENRE), inContinueList = false) shouldBe listOf(PsyContextAction.INSTANT_MIX, FAVORITE_ADD)
		contextLabel(PsyContextAction.QUEUE, 0) shouldBe "Zur Warteschlange"
		contextLabel(PsyContextAction.INSTANT_MIX, 0) shouldBe "Instant Mix"
	}

	test("labels") {
		contextLabel(RESUME, 46 * minute + 12 * 10_000_000L) shouldBe "Fortsetzen ab 46:12"
		contextLabel(RESUME, 62 * minute + 5 * 10_000_000L) shouldBe "Fortsetzen ab 1:02:05"
		contextLabel(REMOVE_FROM_CONTINUE, 0) shouldBe "Aus Weiterschauen entfernen"
		contextLabel(FROM_START, 0) shouldBe "Von vorn abspielen"
		contextLabel(NEXT_UP, 0) shouldBe "Nächste Folge abspielen"
		contextLabel(FIRST_UNWATCHED, 0) shouldBe "Erste ungesehene Folge"
		contextLabel(SHUFFLE, 0) shouldBe "Zufällig abspielen"
	}
})
