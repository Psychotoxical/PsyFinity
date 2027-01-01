package org.jellyfin.androidtv.ui.startup.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.model.ApiClientErrorLoginState
import org.jellyfin.androidtv.auth.model.AuthenticatedState
import org.jellyfin.androidtv.auth.model.AuthenticatingState
import org.jellyfin.androidtv.auth.model.LoginState
import org.jellyfin.androidtv.auth.model.PendingQuickConnectState
import org.jellyfin.androidtv.auth.model.RequireSignInState
import org.jellyfin.androidtv.auth.model.ServerUnavailableState
import org.jellyfin.androidtv.auth.model.ServerVersionNotSupported
import org.jellyfin.androidtv.auth.model.UnavailableQuickConnectState
import org.jellyfin.androidtv.auth.repository.ServerRepository
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.psy.login.PsyLoginMethod
import org.jellyfin.androidtv.psy.login.PsyLoginScreen
import org.jellyfin.androidtv.psy.login.PsyLoginState
import org.jellyfin.androidtv.ui.startup.UserLoginViewModel
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.activityViewModel

/** PsyFinity: Quick Connect and password on one Compose page (designs 23 and 24), same view model as before. */
class UserLoginFragment : Fragment() {
	companion object {
		const val ARG_USERNAME = "user_name"
		const val ARG_SERVER_ID = "server_id"
		const val ARG_SKIP_QUICKCONNECT = "skip_quickconnect"
	}

	private val userLoginViewModel: UserLoginViewModel by activityViewModel()
	private val backgroundService: BackgroundService by inject()

	private val usernameArgument get() = arguments?.getString(ARG_USERNAME)?.ifBlank { null }
	private val serverIdArgument get() = arguments?.getString(ARG_SERVER_ID)?.ifBlank { null }
	private val skipQuickConnect get() = arguments?.getBoolean(ARG_SKIP_QUICKCONNECT) ?: false

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)

		userLoginViewModel.forcedUsername = usernameArgument
		userLoginViewModel.setServer(serverIdArgument?.toUUIDOrNull())
	}

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
		var method by rememberSaveable { mutableStateOf(if (skipQuickConnect) PsyLoginMethod.PASSWORD else PsyLoginMethod.QUICK_CONNECT) }
		val server by userLoginViewModel.server.collectAsState()
		val quickConnect by userLoginViewModel.quickConnectState.collectAsState()
		val login by userLoginViewModel.loginState.collectAsState()
		var missingUsername by rememberSaveable { mutableStateOf(false) }

		// Quick Connect asks the server for a code whenever its page is opened.
		LaunchedEffect(method) {
			if (method == PsyLoginMethod.QUICK_CONNECT) {
				userLoginViewModel.clearLoginState()
				userLoginViewModel.initiateQuickconnect()
			} else {
				userLoginViewModel.cancelQuickConnect()
			}
		}
		LaunchedEffect(quickConnect) {
			if (quickConnect == UnavailableQuickConnectState) method = PsyLoginMethod.PASSWORD
		}

		PsyLoginScreen(
			state = PsyLoginState(
				serverName = server?.name ?: "Jellyfin",
				forcedUsername = userLoginViewModel.forcedUsername,
				quickConnectCode = (quickConnect as? PendingQuickConnectState)?.code?.formatCode(),
				quickConnectAvailable = quickConnect != UnavailableQuickConnectState,
				status = statusText(login) ?: if (missingUsername) getString(R.string.login_username_field_empty) else null,
				statusIsError = missingUsername || (login != null && login != AuthenticatingState && login != AuthenticatedState),
			),
			method = method,
			onMethod = { method = it },
			onLogin = { username, password ->
				missingUsername = username.isBlank()
				if (!missingUsername) userLoginViewModel.login(username, password)
			},
			onCancel = { parentFragmentManager.popBackStack() },
		)
	}

	override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
		super.onViewCreated(view, savedInstanceState)

		userLoginViewModel.clearLoginState()

		lifecycleScope.launch {
			viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
				userLoginViewModel.server.onEach { server ->
					if (server != null) backgroundService.setBackground(server)
					else backgroundService.clearBackgrounds()
				}.launchIn(this)
			}
		}
	}

	override fun onDestroyView() {
		super.onDestroyView()

		userLoginViewModel.clearLoginState()
	}

	private fun statusText(state: LoginState?): String? = when (state) {
		is ServerVersionNotSupported -> getString(
			R.string.server_issue_outdated_version,
			state.server.version,
			ServerRepository.recommendedServerVersion.toString()
		)

		AuthenticatingState -> getString(R.string.login_authenticating)
		RequireSignInState -> getString(R.string.login_invalid_credentials)
		ServerUnavailableState,
		is ApiClientErrorLoginState -> getString(R.string.login_server_unavailable)
		// The activity responds to the new session
		AuthenticatedState -> null
		null -> null
	}

	/**
	 * Add space after every 3 characters so "420420" becomes "420 420".
	 */
	private fun String.formatCode() = buildString {
		@Suppress("MagicNumber")
		val interval = 3
		this@formatCode.forEachIndexed { index, character ->
			if (index != 0 && index % interval == 0) append(" ")
			append(character)
		}
	}
}
