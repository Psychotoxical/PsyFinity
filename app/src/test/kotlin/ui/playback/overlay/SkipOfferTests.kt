package org.jellyfin.androidtv.ui.playback.overlay

import androidx.media3.common.C
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.androidtv.ui.playback.getSubtitleSelectionFlags
import org.jellyfin.sdk.model.api.MediaStream
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Duration.Companion.seconds

class SkipOfferTests : FunSpec({
	test("a segment is offered from its start until shortly before its end") {
		val offer = SkipOffer(60.seconds + 400.microseconds, 120.seconds)
		offer.appliesAt(30.seconds) shouldBe false
		offer.appliesAt(60.seconds) shouldBe true
		offer.appliesAt(100.seconds) shouldBe true
		offer.appliesAt(120.seconds) shouldBe false
	}

	test("external subtitles keep their default and forced marks") {
		fun flags(default: Boolean, forced: Boolean) = getSubtitleSelectionFlags(
			mockk<MediaStream> {
				every { isDefault } returns default
				every { isForced } returns forced
			},
		)
		flags(default = true, forced = true) shouldBe (C.SELECTION_FLAG_DEFAULT or C.SELECTION_FLAG_FORCED)
		flags(default = false, forced = true) shouldBe C.SELECTION_FLAG_FORCED
		flags(default = false, forced = false) shouldBe 0
	}
})
