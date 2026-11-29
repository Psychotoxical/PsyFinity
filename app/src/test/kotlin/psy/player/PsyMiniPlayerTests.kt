package org.jellyfin.androidtv.psy.player

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.playback.core.model.PlayState

class PsyMiniPlayerTests : FunSpec({
	test("the block shows while something plays or is paused") {
		miniPlayerVisible(PlayState.PLAYING, hasEntry = true) shouldBe true
		miniPlayerVisible(PlayState.PAUSED, hasEntry = true) shouldBe true
	}

	test("after stop, an error or without a queue entry the block is gone") {
		miniPlayerVisible(PlayState.STOPPED, hasEntry = true) shouldBe false
		miniPlayerVisible(PlayState.ERROR, hasEntry = true) shouldBe false
		miniPlayerVisible(PlayState.PLAYING, hasEntry = false) shouldBe false
	}
})
