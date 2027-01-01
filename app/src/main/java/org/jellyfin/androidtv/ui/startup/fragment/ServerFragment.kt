package org.jellyfin.androidtv.ui.startup.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.Fragment
import androidx.fragment.app.add
import androidx.fragment.app.commit
import androidx.fragment.app.replace
import androidx.fragment.compose.content
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.components.showNote
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.model.ApiClientErrorLoginState
import org.jellyfin.androidtv.auth.model.AuthenticatedState
import org.jellyfin.androidtv.auth.model.AuthenticatingState
import org.jellyfin.androidtv.auth.model.PrivateUser
import org.jellyfin.androidtv.auth.model.RequireSignInState
import org.jellyfin.androidtv.auth.model.Server
import org.jellyfin.androidtv.auth.model.ServerUnavailableState
import org.jellyfin.androidtv.auth.model.ServerVersionNotSupported
import org.jellyfin.androidtv.auth.model.User
import org.jellyfin.androidtv.auth.repository.AuthenticationRepository
import org.jellyfin.androidtv.auth.repository.ServerRepository
import org.jellyfin.androidtv.auth.repository.ServerUserRepository
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.psy.components.PsyChoiceMenu
import org.jellyfin.androidtv.psy.login.PsyLoginServer
import org.jellyfin.androidtv.psy.login.PsyLoginUser
import org.jellyfin.androidtv.psy.login.PsyUserSelectScreen
import org.jellyfin.androidtv.ui.startup.StartupViewModel
import org.jellyfin.androidtv.util.MarkdownRenderer
import org.jellyfin.androidtv.util.createBundle
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.activityViewModel

class ServerFragment : Fragment() {
	companion object {
		const val ARG_SERVER_ID = "server_id"
	}

	private val startupViewModel: StartupViewModel by activityViewModel()
	private val markdownRenderer: MarkdownRenderer by inject()
	private val authenticationRepository: AuthenticationRepository by inject()
	private val serverUserRepository: ServerUserRepository by inject()
	private val backgroundService: BackgroundService by inject()

	private val serverIdArgument get() = arguments?.getString(ARG_SERVER_ID)?.ifBlank { null }?.toUUIDOrNull()

	// PsyFinity: the screen is Compose (design 22); signing in works as before.
	private var server by mutableStateOf<Server?>(null)
	private var menuUser by mutableStateOf<PrivateUser?>(null)

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
		val initial = serverIdArgument?.let(startupViewModel::getServer)

		if (initial == null) {
			navigateFragment<SelectServerFragment>(keepToolbar = true, keepHistory = false)
			return null
		}
		server = initial

		startupViewModel.loadUsers(initial)

		lifecycleScope.launch {
			lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
				val updated = startupViewModel.updateServer(initial)
				if (updated) startupViewModel.getServer(initial.id)?.let { server = it }
			}
		}

		return content {
			val current = server ?: return@content
			val users by startupViewModel.users.collectAsState()

			Box(modifier = Modifier.fillMaxSize()) {
			PsyUserSelectScreen(
				users = users.map { PsyLoginUser(it.id, it.name, startupViewModel.getUserImage(current, it)) },
				server = PsyLoginServer(current.name, current.address, current.version),
				notification = notificationFor(current),
				disclaimer = current.loginDisclaimer?.let { markdownRenderer.toMarkdownSpanned(it).toString() },
				onUser = { face -> users.firstOrNull { it.id == face.id }?.let { signIn(current, it) } },
				onUserMenu = { face -> menuUser = users.firstOrNull { it.id == face.id } as? PrivateUser },
				onAddUser = {
					navigateFragment<UserLoginFragment>(
						args = createBundle {
							putString(UserLoginFragment.ARG_SERVER_ID, current.id.toString())
							putString(UserLoginFragment.ARG_USERNAME, null)
						}
					)
				},
				onServer = { navigateFragment<SelectServerFragment>(keepToolbar = true) },
			)
			StartupActions(parentFragmentManager, Modifier.align(Alignment.BottomEnd))
			}

			val user = menuUser
			if (user != null) {
				val signedIn = user.accessToken != null
				PsyChoiceMenu(
					title = user.name,
					labels = listOfNotNull(
						if (signedIn) getString(R.string.lbl_sign_out) else null,
						getString(R.string.lbl_remove),
					),
					onDismiss = { menuUser = null },
					onChoose = { index ->
						val saved = if (signedIn && index == 0) authenticationRepository.logout(user)
						else serverUserRepository.deleteStoredUser(user)
						if (!saved) showNote(requireContext(), tr("Die Änderung ließ sich nicht speichern", "Could not save the change"))
						startupViewModel.loadUsers(current)
					},
				)
			}
		}
	}

	private fun notificationFor(server: Server): String? = when {
		!server.versionSupported -> getString(
			R.string.server_unsupported_notification,
			server.version,
			ServerRepository.recommendedServerVersion.toString(),
		)

		!server.setupCompleted -> getString(R.string.server_setup_incomplete)
		else -> null
	}

	private fun signIn(server: Server, user: User) {
		startupViewModel.authenticate(server, user).onEach { state ->
			when (state) {
				// Ignored states
				AuthenticatingState -> Unit
				AuthenticatedState -> Unit
				// Actions
				RequireSignInState -> navigateFragment<UserLoginFragment>(createBundle {
					putString(UserLoginFragment.ARG_SERVER_ID, server.id.toString())
					putString(UserLoginFragment.ARG_USERNAME, user.name)
				})
				// Errors
				ServerUnavailableState,
				is ApiClientErrorLoginState -> Toast.makeText(context, R.string.server_connection_failed, Toast.LENGTH_LONG).show()

				is ServerVersionNotSupported -> Toast.makeText(
					context,
					getString(
						R.string.server_issue_outdated_version,
						state.server.version,
						ServerRepository.recommendedServerVersion.toString()
					),
					Toast.LENGTH_LONG
				).show()
			}
		}.launchIn(lifecycleScope)
	}

	private inline fun <reified F : Fragment> navigateFragment(
		args: Bundle = createBundle(),
		keepToolbar: Boolean = false,
		keepHistory: Boolean = true,
	) {
		requireActivity()
			.supportFragmentManager
			.commit {
				if (keepToolbar) {
					replace<StartupToolbarFragment>(R.id.content_view)
					add<F>(R.id.content_view, null, args)
				} else {
					replace<F>(R.id.content_view, null, args)
				}

				if (keepHistory) addToBackStack(null)
			}
	}

	override fun onResume() {
		super.onResume()

		startupViewModel.reloadStoredServers()
		backgroundService.clearBackgrounds()

		val server = serverIdArgument?.let(startupViewModel::getServer)
		if (server != null) startupViewModel.loadUsers(server)
		else navigateFragment<SelectServerFragment>(keepToolbar = true)
	}
}
