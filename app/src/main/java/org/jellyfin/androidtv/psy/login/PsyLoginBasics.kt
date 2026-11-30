package org.jellyfin.androidtv.psy.login

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.psy.components.PsyTopBar
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text

/** Crust with a mauve and a blue glow; slightly see-through so a server splash still shows behind it. */
@Composable
fun PsyLoginBackground(modifier: Modifier = Modifier) {
	Box(
		modifier = modifier
			.fillMaxSize()
			.drawBehind {
				drawRect(PsyColors.crust.copy(alpha = 0.9f))
				drawRect(
					Brush.radialGradient(
						colors = listOf(Color(0xFF422461), Color.Transparent),
						center = Offset(size.width * 0.75f, size.height * 0.25f),
						radius = size.width * 0.55f,
					),
				)
				drawRect(
					Brush.radialGradient(
						colors = listOf(Color(0xFF1C2240), Color.Transparent),
						center = Offset(size.width * 0.15f, size.height * 0.85f),
						radius = size.width * 0.45f,
					),
				)
			},
	)
}

/**
 * Background, top bar with [title] / [subtitle] and the page content. Pages shown over the startup toolbar
 * leave out the background ([background] = false): the toolbar draws it, otherwise it would hide help and settings.
 */
@Composable
fun PsyLoginFrame(
	title: String,
	subtitle: String?,
	background: Boolean = true,
	content: @Composable BoxScope.() -> Unit,
) {
	Box(modifier = Modifier.fillMaxSize()) {
		if (background) PsyLoginBackground()
		PsyTopBar(title = title, subtitle = subtitle)
		content()
	}
}

/** Button of the login pages: mauve when focused, [primary] stands out a little when not. */
@Composable
fun PsyButton(
	text: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	primary: Boolean = false,
	enabled: Boolean = true,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	val background = when {
		focused -> PsyColors.mauve
		primary -> PsyColors.surface1
		else -> PsyColors.surface0.copy(alpha = 0.85f)
	}
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.height(38.dp)
			.clip(RoundedCornerShape(6.dp))
			.background(background)
			.clickable(interactionSource = interactionSource, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
			.padding(horizontal = 17.dp),
	) {
		Text(
			text = text,
			color = when {
				focused -> PsyColors.crust
				enabled -> PsyColors.text
				else -> PsyColors.disabled
			},
			fontSize = 14.sp,
			fontFamily = PsyType.body,
			fontWeight = FontWeight.Medium,
			maxLines = 1,
		)
	}
}

/** Small text button with an icon (help, settings at the bottom of the user selection). */
@Composable
fun PsyQuietButton(text: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	val color = if (focused) PsyColors.crust else PsyColors.subtext0
	Row(
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(5.dp),
		modifier = modifier
			.clip(RoundedCornerShape(5.dp))
			.background(if (focused) PsyColors.mauve else Color.Transparent)
			.clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
			.padding(horizontal = 8.dp, vertical = 5.dp),
	) {
		Image(imageVector = icon, contentDescription = null, colorFilter = ColorFilter.tint(color), modifier = Modifier.size(15.dp))
		Text(text, color = color, fontSize = 12.sp, fontFamily = PsyType.body)
	}
}

/**
 * Labeled input field. The Google TV keyboard opens for every focused text field, so moving through the page
 * with the remote lands on a plain box; OK on it (or a new [editTrigger] value) switches to typing.
 * Up and down leave the field: a single-line text field would keep them for itself.
 */
@Composable
fun PsyField(
	label: String,
	value: String,
	onValueChange: (String) -> Unit,
	modifier: Modifier = Modifier,
	password: Boolean = false,
	enabled: Boolean = true,
	keyboardType: KeyboardType = KeyboardType.Text,
	imeAction: ImeAction = ImeAction.Done,
	onImeAction: () -> Unit = {},
	editTrigger: Int = 0,
	/** Where Down goes; the nearest control is not always the right one (Sign in, not Quick Connect). */
	downTarget: FocusRequester? = null,
	/** Where Up goes, e.g. the tab of the page shown. */
	upTarget: FocusRequester? = null,
) {
	val boxInteraction = remember { MutableInteractionSource() }
	val fieldInteraction = remember { MutableInteractionSource() }
	val boxFocused by boxInteraction.collectIsFocusedAsState()
	val fieldFocused by fieldInteraction.collectIsFocusedAsState()
	val focused = boxFocused || fieldFocused
	val focusManager = LocalFocusManager.current
	val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
	val fieldFocus = remember { FocusRequester() }
	var editing by remember { mutableStateOf(false) }

	LaunchedEffect(editTrigger) { if (editTrigger > 0 && enabled) editing = true }
	LaunchedEffect(editing) { if (editing) runCatching { fieldFocus.requestFocus() } }
	LaunchedEffect(fieldFocused) { if (!fieldFocused && editing) editing = false }

	Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
		Text(label, color = if (focused) PsyColors.mauve else PsyColors.subtext0, fontSize = 12.sp, fontFamily = PsyType.body)
		Box(
			contentAlignment = Alignment.CenterStart,
			modifier = Modifier
				.fillMaxWidth()
				.height(45.dp)
				.clip(RoundedCornerShape(6.dp))
				.background(PsyColors.base)
				.border(2.dp, if (focused) PsyColors.mauve else PsyColors.surface1, RoundedCornerShape(6.dp))
				.clickable(interactionSource = boxInteraction, indication = null, enabled = enabled) { editing = true }
				.onPreviewKeyEvent { event ->
					when {
						// The keyboard is already closed here: the text field would only drop its focus and Back
						// would need a third press to leave the page.
						event.key == Key.Back && editing -> {
							if (event.type == KeyEventType.KeyUp) {
								editing = false
								backDispatcher?.onBackPressed()
							}
							true
						}

						event.type != KeyEventType.KeyDown -> false
						event.key == Key.DirectionDown -> downTarget?.let { runCatching { it.requestFocus() }.isSuccess } ?: focusManager.moveFocus(FocusDirection.Down)
						event.key == Key.DirectionUp -> upTarget?.let { runCatching { it.requestFocus() }.isSuccess } ?: focusManager.moveFocus(FocusDirection.Up)
						else -> false
					}
				}
				.padding(horizontal = 14.dp),
		) {
			BasicTextField(
				value = value,
				onValueChange = onValueChange,
				enabled = enabled,
				singleLine = true,
				interactionSource = fieldInteraction,
				visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
				textStyle = TextStyle(
					color = if (enabled) PsyColors.text else PsyColors.subtext0,
					fontSize = 16.sp,
					fontFamily = PsyType.body,
					letterSpacing = if (password) 4.sp else 0.sp,
				),
				cursorBrush = SolidColor(if (editing) PsyColors.mauve else Color.Transparent),
				keyboardOptions = KeyboardOptions.Default.copy(
					keyboardType = if (password) KeyboardType.Password else keyboardType,
					imeAction = imeAction,
					autoCorrectEnabled = false,
				),
				keyboardActions = KeyboardActions(onAny = { onImeAction() }),
				modifier = Modifier
					.fillMaxWidth()
					.focusRequester(fieldFocus)
					.focusProperties { canFocus = editing },
			)
		}
	}
}

/** Heading inside a login panel. */
@Composable
fun PsyPanelHeading(text: String, modifier: Modifier = Modifier) {
	Text(text, color = PsyColors.text, fontSize = 23.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, modifier = modifier)
}

/** Explanation text in the right panel. */
@Composable
fun PsyHint(title: String, text: String, modifier: Modifier = Modifier) {
	Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
		Text(title, color = PsyColors.text, fontSize = 17.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium)
		Text(text, color = PsyColors.subtext0, fontSize = 13.sp, fontFamily = PsyType.body, lineHeight = 19.sp)
	}
}

/** Status or error line under a form. */
@Composable
fun PsyStatus(text: String?, error: Boolean, modifier: Modifier = Modifier) {
	if (text.isNullOrBlank()) return
	Text(text, color = if (error) PsyColors.red else PsyColors.subtext0, fontSize = 13.sp, fontFamily = PsyType.body, lineHeight = 18.sp, modifier = modifier)
}
