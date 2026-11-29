package org.jellyfin.androidtv.psy.login

import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.components.PsyListRow
import org.jellyfin.androidtv.psy.components.PsyPanel
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.composable.AsyncImage
import java.util.UUID

/** One profile on the user selection. */
data class PsyLoginUser(val id: UUID, val name: String, val imageUrl: String?)

/** The server row under the profiles. */
data class PsyLoginServer(val name: String, val address: String, val version: String?)

/** Design 22: big round profiles, below them the server and "add account", help and settings bottom right. */
@Composable
fun PsyUserSelectScreen(
	users: List<PsyLoginUser>,
	server: PsyLoginServer,
	notification: String?,
	disclaimer: String?,
	onUser: (PsyLoginUser) -> Unit,
	onUserMenu: (PsyLoginUser) -> Unit,
	onAddUser: () -> Unit,
	onServer: () -> Unit,
) {
	val firstUser = remember { FocusRequester() }
	val addUser = remember { FocusRequester() }

	PsyLoginFrame(title = tr("Wer schaut gerade?", "Who's watching?"), subtitle = server.name, background = false) {
		if (notification != null) {
			Text(
				text = notification,
				color = PsyColors.crust,
				fontSize = 13.sp,
				fontFamily = PsyType.body,
				textAlign = TextAlign.Center,
				modifier = Modifier
					.align(Alignment.TopCenter)
					.padding(top = 70.dp)
					.clip(RoundedCornerShape(6.dp))
					.background(PsyColors.yellow)
					.padding(horizontal = 14.dp, vertical = 6.dp),
			)
		}

		if (users.isEmpty()) {
			Text(
				text = tr("Noch kein Konto auf diesem Gerät. Füge eins mit „Konto hinzufügen“ hinzu.", "No account on this device yet. Add one with \"Add account\"."),
				color = PsyColors.subtext0,
				fontSize = 15.sp,
				fontFamily = PsyType.body,
				textAlign = TextAlign.Center,
				modifier = Modifier
					.align(Alignment.TopCenter)
					.padding(top = 180.dp)
					.width(420.dp),
			)
		} else {
			LazyRow(
				horizontalArrangement = Arrangement.spacedBy(45.dp, Alignment.CenterHorizontally),
				contentPadding = PaddingValues(horizontal = 60.dp, vertical = 12.dp),
				modifier = Modifier
					.fillMaxWidth()
					.padding(top = 118.dp),
			) {
				itemsIndexed(users, key = { _, user -> user.id }) { index, user ->
					PsyUserFace(
						user = user,
						onClick = { onUser(user) },
						onLongClick = { onUserMenu(user) },
						modifier = if (index == 0) Modifier.focusRequester(firstUser) else Modifier,
					)
				}
			}
		}

		Column(
			horizontalAlignment = Alignment.CenterHorizontally,
			modifier = Modifier
				.align(Alignment.TopCenter)
				.padding(top = 345.dp)
				.width(400.dp),
		) {
			PsyPanel(shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth()) {
				Column(modifier = Modifier.padding(5.dp)) {
					PsyListRow(
						headline = server.name,
						supporting = server.address,
						onClick = onServer,
						leading = { focused -> PsyRowIcon(PsyIcons.folder, focused) },
						trailing = { focused ->
							if (server.version != null) Text(server.version, color = if (focused) PsyColors.crust else PsyColors.subtext0, fontSize = 12.sp, fontFamily = PsyType.mono)
						},
						modifier = Modifier.fillMaxWidth(),
					)
					PsyListRow(
						headline = tr("Konto hinzufügen", "Add account"),
						onClick = onAddUser,
						leading = { focused -> PsyRowIcon(PsyIcons.user, focused) },
						modifier = Modifier
							.fillMaxWidth()
							.focusRequester(addUser),
					)
				}
			}
			if (!disclaimer.isNullOrBlank()) {
				Text(
					text = disclaimer,
					color = PsyColors.subtext0,
					fontSize = 12.sp,
					fontFamily = PsyType.body,
					textAlign = TextAlign.Center,
					maxLines = 3,
					overflow = TextOverflow.Ellipsis,
					modifier = Modifier.padding(top = 10.dp),
				)
			}
		}
	}

	val hasUsers = users.isNotEmpty()
	LaunchedEffect(hasUsers) {
		withFrameNanos { }
		runCatching { if (hasUsers) firstUser.requestFocus() else addUser.requestFocus() }
	}
}

@Composable
private fun PsyUserFace(
	user: PsyLoginUser,
	onClick: () -> Unit,
	onLongClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	Column(
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(12.dp),
		modifier = modifier
			.width(130.dp)
			.combinedClickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick, onLongClick = onLongClick),
	) {
		Box(
			contentAlignment = Alignment.Center,
			modifier = Modifier
				.scale(if (focused) 1.08f else 1f)
				.size(122.dp)
				.border(3.dp, if (focused) PsyColors.mauve else PsyColors.mauve.copy(alpha = 0f), CircleShape)
				.padding(6.dp)
				.clip(CircleShape)
				.background(PsyColors.surface0),
		) {
			Image(
				imageVector = PsyIcons.user,
				contentDescription = null,
				colorFilter = ColorFilter.tint(PsyColors.overlay0),
				modifier = Modifier.size(52.dp),
			)
			if (user.imageUrl != null) {
				AsyncImage(
					url = user.imageUrl,
					aspectRatio = 1f,
					scaleType = ImageView.ScaleType.CENTER_CROP,
					modifier = Modifier.fillMaxSize(),
				)
			}
		}
		Text(
			text = user.name,
			color = if (focused) PsyColors.mauve else PsyColors.text,
			fontSize = 16.sp,
			fontFamily = PsyType.body,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.height(22.dp),
		)
	}
}

@Composable
internal fun PsyRowIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, focused: Boolean) {
	Image(
		imageVector = icon,
		contentDescription = null,
		colorFilter = ColorFilter.tint(if (focused) PsyColors.crust else PsyColors.mauve),
		modifier = Modifier.size(17.dp),
	)
}
