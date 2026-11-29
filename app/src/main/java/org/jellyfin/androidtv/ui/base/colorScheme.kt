package org.jellyfin.androidtv.ui.base

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import org.jellyfin.androidtv.psy.theme.PsyColors

fun colorScheme(): ColorScheme = ColorScheme(
	background = PsyColors.base,
	onBackground = PsyColors.text,
	button = PsyColors.surface0,
	onButton = PsyColors.text,
	buttonFocused = PsyColors.mauve,
	onButtonFocused = PsyColors.crust,
	buttonDisabled = PsyColors.surface0.copy(alpha = 0.4f),
	onButtonDisabled = PsyColors.disabled,
	buttonActive = PsyColors.surface1,
	onButtonActive = PsyColors.mauve,
	input = PsyColors.surface0,
	onInput = PsyColors.text,
	inputFocused = PsyColors.mauve,
	onInputFocused = PsyColors.crust,
	rangeControlBackground = PsyColors.surface1,
	rangeControlFill = PsyColors.mauve,
	rangeControlKnob = PsyColors.text,
	seekbarBuffer = PsyColors.overlay0,
	recording = PsyColors.red,
	onRecording = PsyColors.crust,
	badge = PsyColors.mauve,
	onBadge = PsyColors.crust,
	listHeader = PsyColors.text,
	listOverline = PsyColors.subtext0,
	listHeadline = PsyColors.text,
	listCaption = PsyColors.subtext0,
	listButton = Color.Transparent,
	listButtonFocused = PsyColors.mauve,
	onListButtonFocused = PsyColors.crust,
	onListButtonFocusedCaption = PsyColors.mantle,
	surface = PsyColors.mantle,
	scrim = PsyColors.crust.copy(alpha = 0.7f),
)

@Immutable
data class ColorScheme(
	val background: Color,
	val onBackground: Color,

	val button: Color,
	val onButton: Color,
	val buttonFocused: Color,
	val onButtonFocused: Color,
	val buttonDisabled: Color,
	val onButtonDisabled: Color,
	val buttonActive: Color,
	val onButtonActive: Color,

	val input: Color,
	val onInput: Color,
	val inputFocused: Color,
	val onInputFocused: Color,

	val rangeControlBackground: Color,
	val rangeControlFill: Color,
	val rangeControlKnob: Color,
	val seekbarBuffer: Color,

	val recording: Color,
	val onRecording: Color,

	val badge: Color,
	val onBadge: Color,

	val listHeader: Color,
	val listOverline: Color,
	val listHeadline: Color,
	val listCaption: Color,
	val listButton: Color,
	val listButtonFocused: Color,
	// Text colors on a focused list line (the line itself is mauve).
	val onListButtonFocused: Color,
	val onListButtonFocusedCaption: Color,

	val surface: Color,
	val scrim: Color,
)

val LocalColorScheme = staticCompositionLocalOf { colorScheme() }
