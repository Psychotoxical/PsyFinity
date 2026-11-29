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
import androidx.fragment.app.add
import androidx.fragment.app.commit
import androidx.fragment.app.replace
import androidx.fragment.compose.content
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.model.ConnectedState
import org.jellyfin.androidtv.auth.model.ConnectingState
import org.jellyfin.androidtv.auth.model.UnableToConnectState
import org.jellyfin.androidtv.psy.login.PsyServerAddScreen
import org.jellyfin.androidtv.ui.startup.ServerAddViewModel
import org.jellyfin.androidtv.util.createBundle
import org.jellyfin.androidtv.util.getSummary
import org.koin.androidx.viewmodel.ext.android.viewModel

/** PsyFinity: server address by hand in Compose; connecting works as before. */
class ServerAddFragment : Fragment() {
	companion object {
		const val ARG_SERVER_ADDRESS = "server_address"
	}

	private val startupViewModel: ServerAddViewModel by viewModel()

	private val serverAddressArgument get() = arguments?.getString(ARG_SERVER_ADDRESS)?.ifBlank { null }

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
		val state by startupViewModel.state.collectAsState()
		var emptyField by rememberSaveable { mutableStateOf(false) }

		LaunchedEffect(Unit) { serverAddressArgument?.let(startupViewModel::addServer) }

		val status = when (val current = state) {
			is ConnectingState -> getString(R.string.server_connecting, current.address)
			is UnableToConnectState -> getString(
				R.string.server_connection_failed_candidates,
				current.addressCandidates
					.map { "${it.key} - ${it.value.getSummary(requireContext())}" }
					.joinToString(prefix = "\n", separator = "\n")
			)

			else -> if (emptyField) getString(R.string.server_field_empty) else null
		}

		PsyServerAddScreen(
			initialAddress = serverAddressArgument,
			busy = state is ConnectingState,
			status = status,
			statusIsError = state is UnableToConnectState || (state == null && emptyField),
			onConnect = { address ->
				emptyField = address.isBlank()
				if (!emptyField) startupViewModel.addServer(address)
			},
			onCancel = { parentFragmentManager.popBackStack() },
		)
	}

	override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
		super.onViewCreated(view, savedInstanceState)

		startupViewModel.state.onEach { state ->
			if (state is ConnectedState) parentFragmentManager.commit {
				// Open server view
				replace<StartupToolbarFragment>(R.id.content_view)
				add<ServerFragment>(
					R.id.content_view,
					null,
					createBundle {
						putString(ServerFragment.ARG_SERVER_ID, state.id.toString())
					}
				)
			}
		}.launchIn(lifecycleScope)
	}
}
