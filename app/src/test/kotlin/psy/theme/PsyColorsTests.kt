package org.jellyfin.androidtv.psy.theme

import androidx.compose.ui.graphics.Color
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.ui.base.colorScheme

class PsyColorsTests : FunSpec({
	test("mocha values match psytags theme") {
		PsyColors.base shouldBe Color(0xFF1E1E2E)
		PsyColors.mantle shouldBe Color(0xFF181825)
		PsyColors.crust shouldBe Color(0xFF11111B)
		PsyColors.text shouldBe Color(0xFFCDD6F4)
		PsyColors.subtext0 shouldBe Color(0xFFA6ADC8)
		PsyColors.mauve shouldBe Color(0xFFCBA6F7)
	}

	test("color scheme uses mauve focus with dark text") {
		val scheme = colorScheme()
		scheme.buttonFocused shouldBe PsyColors.mauve
		scheme.onButtonFocused shouldBe PsyColors.crust
		scheme.background shouldBe PsyColors.base
		scheme.onBackground shouldBe PsyColors.text
		scheme.listButtonFocused shouldBe PsyColors.mauve
		scheme.rangeControlFill shouldBe PsyColors.mauve
		// Text on a focused (mauve) list line must be dark to stay readable.
		scheme.onListButtonFocused shouldBe PsyColors.crust
		scheme.onListButtonFocusedCaption shouldBe PsyColors.mantle
	}
})
