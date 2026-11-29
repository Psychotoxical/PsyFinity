package org.jellyfin.androidtv.psy.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import org.jellyfin.androidtv.R

/**
 * Font roles of the Psy design language: display (headings, clock), body (text), mono (flags, counters).
 * Variable fonts from Google Fonts (OFL, licenses in assets/licenses).
 */
object PsyType {
	val display: FontFamily = variableFamily(R.font.space_grotesk, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
	val body: FontFamily = variableFamily(R.font.inter, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
	val mono: FontFamily = variableFamily(R.font.jetbrains_mono, FontWeight.Normal, FontWeight.Medium)

	private fun variableFamily(resId: Int, vararg weights: FontWeight) = FontFamily(
		weights.map { weight ->
			Font(resId = resId, weight = weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
		}
	)
}
