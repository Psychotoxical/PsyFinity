package org.jellyfin.androidtv.ui.composable

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.unit.IntSize
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class BlurHashPainterTests : FunSpec({
	test("an incomplete blur hash leaves the background plain") {
		createBlurHashPainter("LKO2", IntSize(32, 32), 1f) shouldBe ColorPainter(Color.Transparent)
		createBlurHashPainter("LKO2?U%2Tw=w", IntSize(32, 32), 1f) shouldBe ColorPainter(Color.Transparent)
	}
})
