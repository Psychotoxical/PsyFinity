package org.jellyfin.androidtv.psy.info

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.psy.info.PsyInfoButton.FROM_START
import org.jellyfin.androidtv.psy.info.PsyInfoButton.MEDIA_DETAILS
import org.jellyfin.androidtv.psy.info.PsyInfoButton.PLAY
import org.jellyfin.androidtv.psy.info.PsyInfoButton.RESUME
import org.jellyfin.androidtv.psy.info.PsyInfoButton.TRAILER

class PsyInfoFocusTests : FunSpec({
	val started = listOf(RESUME, FROM_START, TRAILER, MEDIA_DETAILS)
	val watched = listOf(PLAY, TRAILER, MEDIA_DETAILS)

	test("first visit starts on the first button") {
		restoreInfoFocus(null, started, cast = 5) shouldBe PsyInfoFocus.Button(RESUME)
	}

	test("the same button comes back, even when buttons before it are gone") {
		// Watched to the end: RESUME and FROM_START became PLAY, Trailer moved from index 2 to 1.
		restoreInfoFocus(PsyInfoFocus.Button(TRAILER), watched, cast = 5) shouldBe PsyInfoFocus.Button(TRAILER)
	}

	test("resume and play stand for each other, a vanished button falls back to the first") {
		restoreInfoFocus(PsyInfoFocus.Button(RESUME), watched, cast = 5) shouldBe PsyInfoFocus.Button(PLAY)
		restoreInfoFocus(PsyInfoFocus.Button(PLAY), started, cast = 5) shouldBe PsyInfoFocus.Button(RESUME)
		restoreInfoFocus(PsyInfoFocus.Button(FROM_START), watched, cast = 5) shouldBe PsyInfoFocus.Button(PLAY)
	}

	test("the actor comes back after the person page") {
		restoreInfoFocus(PsyInfoFocus.Cast(4), started, cast = 10) shouldBe PsyInfoFocus.Cast(4)
	}

	test("without cast the focus goes to the first button") {
		restoreInfoFocus(PsyInfoFocus.Cast(4), started, cast = 0) shouldBe PsyInfoFocus.Button(RESUME)
	}

	test("the plot stays the plot") {
		restoreInfoFocus(PsyInfoFocus.Plot, watched, cast = 0) shouldBe PsyInfoFocus.Plot
	}
})
