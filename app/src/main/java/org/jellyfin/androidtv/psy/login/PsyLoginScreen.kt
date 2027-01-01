package org.jellyfin.androidtv.psy.login

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.psy.components.PsyPanel
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text

enum class PsyLoginMethod { QUICK_CONNECT, PASSWORD }

/** What the login page shows; the fragment fills it from the view model. */
data class PsyLoginState(
	val serverName: String,
	val forcedUsername: String?,
	/** Code formatted as "249 744", null while it is being fetched. */
	val quickConnectCode: String?,
	val quickConnectAvailable: Boolean,
	val status: String?,
	val statusIsError: Boolean,
)

/** Designs 23 and 24: Quick Connect (code) or password, switchable at the bottom. */
@Composable
fun PsyLoginScreen(
	state: PsyLoginState,
	method: PsyLoginMethod,
	onMethod: (PsyLoginMethod) -> Unit,
	onLogin: (username: String, password: String) -> Unit,
	onCancel: () -> Unit,
) {
	val title = state.forcedUsername?.let { tr("Anmelden als $it", "Sign in as $it") } ?: tr("Anmelden", "Sign in")
	val firstFocus = remember(method) { FocusRequester() }
	var username by rememberSaveable { mutableStateOf(state.forcedUsername.orEmpty()) }
	// Not saved with the screen: the password is only needed for this sign-in.
	var password by remember { mutableStateOf("") }
	val passwordFocus = remember { FocusRequester() }
	val signInFocus = remember { FocusRequester() }
	var passwordEdit by remember { mutableIntStateOf(0) }
	val submit = { onLogin(username, password) }

	PsyLoginFrame(title = title, subtitle = state.serverName) {
		Row(
			horizontalArrangement = Arrangement.spacedBy(15.dp),
			modifier = Modifier
				.fillMaxSize()
				.padding(start = 30.dp, end = 30.dp, top = 85.dp, bottom = 100.dp),
		) {
			PsyPanel(shape = RoundedCornerShape(6.dp), modifier = Modifier.width(410.dp).fillMaxHeight()) {
				Column(
					verticalArrangement = Arrangement.spacedBy(16.dp),
					modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
				) {
					when (method) {
						PsyLoginMethod.QUICK_CONNECT -> {
							PsyPanelHeading(tr("Mit Quick Connect", "With Quick Connect"))
							QuickConnectSteps()
						}

						PsyLoginMethod.PASSWORD -> {
							PsyPanelHeading(tr("Mit Passwort", "With password"))
							PsyField(
								label = tr("Benutzername", "Username"),
								value = username,
								onValueChange = { username = it },
								enabled = state.forcedUsername == null,
								imeAction = ImeAction.Next,
								onImeAction = {
									runCatching { passwordFocus.requestFocus() }
									passwordEdit++
								},
								modifier = if (state.forcedUsername == null) Modifier.focusRequester(firstFocus) else Modifier,
							)
							PsyField(
								label = tr("Passwort", "Password"),
								value = password,
								onValueChange = { password = it },
								password = true,
								imeAction = ImeAction.Done,
								onImeAction = submit,
								editTrigger = passwordEdit,
								downTarget = signInFocus,
								modifier = Modifier
									.focusRequester(passwordFocus)
									.then(if (state.forcedUsername != null) Modifier.focusRequester(firstFocus) else Modifier),
							)
						}
					}
					PsyStatus(state.status, state.statusIsError)
				}
			}

			PsyPanel(shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f).fillMaxHeight()) {
				when (method) {
					PsyLoginMethod.QUICK_CONNECT -> QuickConnectCode(state.quickConnectCode, Modifier.align(Alignment.Center))
					PsyLoginMethod.PASSWORD -> PsyHint(
						title = tr("Verbinde mit ${state.serverName}", "Connecting to ${state.serverName}"),
						text = tr(
							"Benutzername und Passwort wie im Jellyfin-Browser. Ohne Passwort: Quick Connect, dann tippst du am Handy nur einen Code ein.",
							"Username and password as in the Jellyfin web app. Without a password: Quick Connect, then you only type a code on your phone.",
						),
						modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
					)
				}
			}
		}

		Row(
			horizontalArrangement = Arrangement.spacedBy(10.dp),
			modifier = Modifier
				.align(Alignment.BottomStart)
				.padding(start = 30.dp, bottom = 35.dp),
		) {
			when (method) {
				PsyLoginMethod.QUICK_CONNECT -> {
					PsyButton(tr("Mit Passwort anmelden", "Sign in with password"), onClick = { onMethod(PsyLoginMethod.PASSWORD) }, modifier = Modifier.focusRequester(firstFocus))
				}

				PsyLoginMethod.PASSWORD -> {
					PsyButton(tr("Anmelden", "Sign in"), onClick = submit, primary = true, modifier = Modifier.focusRequester(signInFocus))
					if (state.quickConnectAvailable) PsyButton("Quick Connect", onClick = { onMethod(PsyLoginMethod.QUICK_CONNECT) })
				}
			}
			PsyButton(tr("Abbrechen", "Cancel"), onClick = onCancel)
		}
	}

	LaunchedEffect(method) { runCatching { firstFocus.requestFocus() } }
}

@Composable
private fun QuickConnectSteps() {
	val steps = listOf(
		tr("Öffne Jellyfin am Handy oder im Browser und melde dich an.", "Open Jellyfin on your phone or in the browser and sign in."),
		tr("Öffne das Profil-Menü und dort „Quick Connect“.", "Open the profile menu and choose \"Quick Connect\"."),
		tr("Gib diesen Code ein:", "Enter this code:"),
	)
	Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
		steps.forEachIndexed { index, step ->
			Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
				Text("${index + 1}", color = PsyColors.mauve, fontSize = 17.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp))
				Text(step, color = PsyColors.text, fontSize = 14.sp, fontFamily = PsyType.body, lineHeight = 20.sp)
			}
		}
	}
}

@Composable
private fun QuickConnectCode(code: String?, modifier: Modifier = Modifier) {
	Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(17.dp), modifier = modifier) {
		Text(
			text = code ?: "··· ···",
			color = if (code != null) PsyColors.mauve else PsyColors.overlay0,
			fontSize = 72.sp,
			fontFamily = PsyType.mono,
			fontWeight = FontWeight.Medium,
			letterSpacing = 6.sp,
		)
		WaitingBar()
		Text(
			text = if (code != null) tr("Wartet auf die Freigabe am Handy …", "Waiting for approval on your phone …") else tr("Code wird geholt …", "Fetching the code …"),
			color = PsyColors.subtext0,
			fontSize = 13.sp,
			fontFamily = PsyType.body,
		)
	}
}

/** Thin bar with a mauve piece sliding back and forth while nothing happens. */
@Composable
private fun WaitingBar() {
	val transition = rememberInfiniteTransition(label = "waiting")
	val position by transition.animateFloat(
		initialValue = 0f,
		targetValue = 1f,
		animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
		label = "position",
	)
	val width = 240.dp
	val piece = 90.dp
	Box(
		modifier = Modifier
			.width(width)
			.height(4.dp)
			.clip(RoundedCornerShape(2.dp))
			.background(PsyColors.surface1),
	) {
		Box(
			modifier = Modifier
				.offset(x = (width - piece) * position)
				.width(piece)
				.fillMaxHeight()
				.clip(RoundedCornerShape(2.dp))
				.background(PsyColors.mauve),
		)
	}
}
