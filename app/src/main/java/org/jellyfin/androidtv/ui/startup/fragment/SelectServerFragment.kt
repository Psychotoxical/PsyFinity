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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import org.jellyfin.androidtv.auth.model.Server
import org.jellyfin.androidtv.auth.model.ServerAdditionState
import org.jellyfin.androidtv.auth.model.UnableToConnectState
import org.jellyfin.androidtv.data.repository.NotificationsRepository
import org.jellyfin.androidtv.psy.components.PsyChoiceMenu
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.login.PsyServerEntry
import org.jellyfin.androidtv.psy.login.PsyServerSelectScreen
import org.jellyfin.androidtv.ui.startup.StartupViewModel
import org.jellyfin.androidtv.util.createBundle
import org.jellyfin.androidtv.util.getSummary
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import java.util.UUID

/** PsyFinity: server list in Compose (design 25); adding and opening servers works as before. */
class SelectServerFragment : Fragment() {
	private val startupViewModel: StartupViewModel by activityViewModel()
	private val notificationsRepository: NotificationsRepository by inject()

	private val additionStates = mutableStateMapOf<UUID, ServerAdditionState>()
	private var menuServer by mutableStateOf<PsyServerEntry?>(null)

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
		val stored by startupViewModel.storedServers.collectAsState()
		val discovered by startupViewModel.discoveredServers.collectAsState()
		val notifications by notificationsRepository.notifications.collectAsState()

		val storedIds = stored.map { it.id }.toSet()
		val entries = stored.map { it.toEntry(stored = true) } +
			discovered.filter { it.id !in storedIds }.map { it.toEntry(stored = false) }

		Box(modifier = Modifier.fillMaxSize()) {
		PsyServerSelectScreen(
			servers = entries,
			notifications = notifications.filter { it.public }.map { it.message },
			onServer = { entry ->
				if (entry.stored) openServer(entry.id, keepHistory = true)
				else discovered.firstOrNull { it.id == entry.id }?.let(::addDiscovered)
			},
			onServerMenu = { menuServer = it },
			onAddServer = {
				parentFragmentManager.commit {
					addToBackStack(null)
					replace<ServerAddFragment>(R.id.content_view)
				}
			},
		)
		StartupActions(parentFragmentManager, Modifier.align(Alignment.BottomEnd))
		}

		val server = menuServer
		if (server != null) {
			PsyChoiceMenu(
				title = server.name,
				labels = listOf(getString(R.string.lbl_remove)),
				onDismiss = { menuServer = null },
				onChoose = { startupViewModel.deleteServer(server.id) },
			)
		}
	}

	override fun onResume() {
		super.onResume()

		startupViewModel.reloadStoredServers()
		startupViewModel.loadDiscoveryServers()
	}

	private fun Server.toEntry(stored: Boolean) = PsyServerEntry(
		id = id,
		name = name,
		address = address,
		version = version,
		stored = stored,
		status = when (val state = additionStates[id]) {
			is ConnectingState -> getString(R.string.server_connecting, state.address)
			is UnableToConnectState -> tr("Keine Verbindung", "Unable to connect")
			else -> null
		},
	)

	private fun addDiscovered(server: Server) {
		startupViewModel.addServer(server.address).onEach { state ->
			if (state is ConnectedState) {
				additionStates.remove(server.id)
				openServer(state.id, keepHistory = false)
			} else {
				additionStates[server.id] = state

				// Show error as toast
				if (state is UnableToConnectState) {
					Toast.makeText(
						requireContext(),
						getString(
							R.string.server_connection_failed_candidates,
							state.addressCandidates
								.map { "${it.key} ${it.value.getSummary(requireContext())}" }
								.joinToString(prefix = "\n", separator = "\n")
						),
						Toast.LENGTH_LONG,
					).show()
				}
			}
		}.launchIn(lifecycleScope)
	}

	private fun openServer(id: UUID, keepHistory: Boolean) {
		requireActivity().supportFragmentManager.commit {
			replace<StartupToolbarFragment>(R.id.content_view)
			add<ServerFragment>(
				R.id.content_view,
				null,
				createBundle { putString(ServerFragment.ARG_SERVER_ID, id.toString()) }
			)
			if (keepHistory) addToBackStack(null)
		}
	}
}
