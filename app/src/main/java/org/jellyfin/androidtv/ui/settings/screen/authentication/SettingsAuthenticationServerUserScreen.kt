package org.jellyfin.androidtv.ui.settings.screen.authentication

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import java.util.UUID
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.components.showNote
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.AuthenticationRepository
import org.jellyfin.androidtv.auth.repository.ServerRepository
import org.jellyfin.androidtv.auth.repository.ServerUserRepository
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.auth.repository.destroySessionOf
import org.jellyfin.androidtv.ui.base.Icon
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.ActivityDestinations
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.koin.compose.koinInject

@Composable
fun SettingsAuthenticationServerUserScreen(serverId: UUID, userId: UUID) {
	val router = LocalRouter.current
	val activity = LocalActivity.current
	val sessionRepository = koinInject<SessionRepository>()
	val lifecycleScope = LocalLifecycleOwner.current.lifecycleScope
	val serverRepository = koinInject<ServerRepository>()
	val serverUserRepository = koinInject<ServerUserRepository>()
	val authenticationRepository = koinInject<AuthenticationRepository>()

	LaunchedEffect(serverRepository) { serverRepository.loadStoredServers() }

	val server by remember(serverRepository.storedServers) {
		serverRepository.storedServers.map { it.find { server -> server.id == serverId } }
	}.collectAsState(null)

	val user = remember(server) { server?.let(serverUserRepository::getStoredServerUsers)?.find { user -> user.id == userId } }

	fun leave() {
		if (sessionRepository.destroySessionOf(serverId, userId)) {
			// The signed-in account is gone: back to the login screen
			activity?.startActivity(ActivityDestinations.startup(activity))
			activity?.finishAfterTransition()
		} else {
			router.back()
		}
	}

	val context = LocalContext.current

	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(server?.name?.uppercase().orEmpty()) },
				headingContent = { Text(user?.name.orEmpty()) },
			)
		}

		item {
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_logout), contentDescription = null) },
				headingContent = { Text(stringResource(R.string.lbl_sign_out)) },
				captionContent = { Text(stringResource(R.string.lbl_sign_out_content)) },
				onClick = {
					lifecycleScope.launch {
						if (user != null && !authenticationRepository.logout(user)) showNote(context, tr("Die Änderung ließ sich nicht speichern", "Could not save the change"))
						leave()
					}
				},
				modifier = Modifier.focusKey("sign_out")
			)
		}

		item {
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
				headingContent = { Text(stringResource(R.string.lbl_remove)) },
				captionContent = { Text(stringResource(R.string.lbl_remove_user_content)) },
				onClick = {
					lifecycleScope.launch {
						if (user != null && !serverUserRepository.deleteStoredUser(user)) showNote(context, tr("Die Änderung ließ sich nicht speichern", "Could not save the change"))
						leave()
					}
				},
				modifier = Modifier.focusKey("remove")
			)
		}
	}
}
