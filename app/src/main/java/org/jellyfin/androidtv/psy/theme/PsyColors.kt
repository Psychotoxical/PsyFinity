package org.jellyfin.androidtv.psy.theme

import androidx.compose.ui.graphics.Color

/**
 * Catppuccin Mocha palette shared by all Psy apps, accent fixed to Mauve.
 */
object PsyColors {
	val crust = Color(0xFF11111B)
	val mantle = Color(0xFF181825)
	val base = Color(0xFF1E1E2E)
	val surface0 = Color(0xFF313244)
	val surface1 = Color(0xFF45475A)
	val overlay0 = Color(0xFF6C7086)
	val disabled = Color(0xFF7F849C)
	val text = Color(0xFFCDD6F4)
	val subtext0 = Color(0xFFA6ADC8)
	val mauve = Color(0xFFCBA6F7)
	val mauveHover = Color(0xFFDFC8FB)
	val green = Color(0xFFA6E3A1)
	val red = Color(0xFFF38BA8)
	val yellow = Color(0xFFF9E2AF)
	val blue = Color(0xFF89B4FA)
	val teal = Color(0xFF94E2D5)
	val peach = Color(0xFFFAB387)

	/** Panel background laid over the dimmed fanart. */
	val panel = mantle.copy(alpha = 0.88f)
}
