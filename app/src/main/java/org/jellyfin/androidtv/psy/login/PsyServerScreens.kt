package org.jellyfin.androidtv.psy.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.components.PsyListRow
import org.jellyfin.androidtv.psy.components.PsyPanel
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import java.util.UUID

/** One server in the list; [status] is "Verbinde …" or an error while it is being added. */
data class PsyServerEntry(
	val id: UUID,
	val name: String,
	val address: String,
	val version: String?,
	val stored: Boolean,
	val status: String? = null,
)

/** Design 25: stored and found servers on the left, what a server is on the right, "add server" below. */
@Composable
fun PsyServerSelectScreen(
	servers: List<PsyServerEntry>,
	notifications: List<String>,
	onServer: (PsyServerEntry) -> Unit,
	onServerMenu: (PsyServerEntry) -> Unit,
	onAddServer: () -> Unit,
) {
	val firstFocus = remember { FocusRequester() }
	val addFocus = remember { FocusRequester() }
	val storedCount = servers.count { it.stored }
	val foundCount = servers.size - storedCount

	PsyLoginFrame(title = tr("Server wählen", "Choose a server"), subtitle = null, background = false) {
		Row(
			horizontalArrangement = Arrangement.spacedBy(15.dp),
			modifier = Modifier
				.fillMaxSize()
				.padding(start = 30.dp, end = 30.dp, top = 85.dp, bottom = 100.dp),
		) {
			PsyPanel(shape = RoundedCornerShape(6.dp), modifier = Modifier.width(500.dp).fillMaxHeight()) {
				Column(modifier = Modifier.padding(7.dp)) {
					if (servers.isEmpty()) {
						Text(
							text = tr("Noch kein Server gefunden. Suche im Netz läuft …", "No server found yet. Searching the network …"),
							color = PsyColors.subtext0,
							fontSize = 14.sp,
							fontFamily = PsyType.body,
							modifier = Modifier.padding(14.dp),
						)
					}
					LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
						itemsIndexed(servers, key = { _, server -> server.id }) { index, server ->
							PsyListRow(
								headline = server.name,
								supporting = server.status ?: server.address,
								onClick = { onServer(server) },
								onLongClick = if (server.stored) ({ onServerMenu(server) }) else null,
								leading = { focused -> PsyRowIcon(PsyIcons.folder, focused) },
								trailing = { focused ->
									if (server.version != null) Text(server.version, color = if (focused) PsyColors.crust else PsyColors.subtext0, fontSize = 12.sp, fontFamily = PsyType.mono)
								},
								modifier = Modifier
									.fillMaxWidth()
									.padding(vertical = 1.dp)
									.then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
							)
						}
					}
					Text(
						text = tr("Im Netz gefunden: $foundCount · gespeichert: $storedCount", "Found on the network: $foundCount · saved: $storedCount"),
						color = PsyColors.subtext0,
						fontSize = 12.sp,
						fontFamily = PsyType.body,
						modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
					)
				}
			}

			PsyPanel(shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f).fillMaxHeight()) {
				Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp)) {
					PsyHint(
						title = tr("Was ist ein Server?", "What is a server?"),
						text = tr(
							"PsyFinity spielt, was dein Jellyfin-Server bereitstellt. Den Server gibt es kostenlos unter jellyfin.org.",
							"PsyFinity plays what your Jellyfin server provides. The server is free at jellyfin.org.",
						),
					)
					notifications.forEach { PsyStatus(it, error = false) }
				}
			}
		}

		PsyButton(
			text = tr("Server hinzufügen", "Add server"),
			onClick = onAddServer,
			modifier = Modifier
				.align(Alignment.BottomStart)
				.padding(start = 30.dp, bottom = 35.dp)
				.focusRequester(addFocus),
		)
	}

	val hasServers = servers.isNotEmpty()
	LaunchedEffect(hasServers) {
		withFrameNanos { }
		runCatching { if (hasServers) firstFocus.requestFocus() else addFocus.requestFocus() }
	}
}

/** Address typed by hand, same frame as the server list. */
@Composable
fun PsyServerAddScreen(
	initialAddress: String?,
	busy: Boolean,
	status: String?,
	statusIsError: Boolean,
	onConnect: (String) -> Unit,
	onCancel: () -> Unit,
) {
	var address by rememberSaveable { mutableStateOf(initialAddress.orEmpty()) }
	val fieldFocus = remember { FocusRequester() }

	PsyLoginFrame(title = tr("Server hinzufügen", "Add server"), subtitle = null) {
		Row(
			horizontalArrangement = Arrangement.spacedBy(15.dp),
			modifier = Modifier
				.fillMaxSize()
				.padding(start = 30.dp, end = 30.dp, top = 85.dp, bottom = 100.dp),
		) {
			PsyPanel(shape = RoundedCornerShape(6.dp), modifier = Modifier.width(500.dp).fillMaxHeight()) {
				Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp)) {
					PsyPanelHeading(tr("Adresse", "Address"))
					PsyField(
						label = tr("Server-Adresse", "Server address"),
						value = address,
						onValueChange = { address = it },
						enabled = !busy,
						keyboardType = KeyboardType.Uri,
						imeAction = ImeAction.Done,
						onImeAction = { onConnect(address) },
						modifier = Modifier.focusRequester(fieldFocus),
					)
					PsyStatus(status, statusIsError)
				}
			}
			PsyPanel(shape = RoundedCornerShape(6.dp), modifier = Modifier.weight(1f).fillMaxHeight()) {
				PsyHint(
					title = tr("Wie im Browser", "As in the browser"),
					text = tr(
						"Die Adresse, unter der du Jellyfin im Browser öffnest, zum Beispiel 192.168.x.x:8096 oder jellyfin.example.org.",
						"The address you open Jellyfin with in the browser, for example 192.168.x.x:8096 or jellyfin.example.org.",
					),
					modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
				)
			}
		}

		Row(
			horizontalArrangement = Arrangement.spacedBy(10.dp),
			modifier = Modifier
				.align(Alignment.BottomStart)
				.padding(start = 30.dp, bottom = 35.dp),
		) {
			PsyButton(tr("Verbinden", "Connect"), onClick = { onConnect(address) }, primary = true, enabled = !busy)
			PsyButton(tr("Abbrechen", "Cancel"), onClick = onCancel)
		}
	}

	LaunchedEffect(Unit) { if (initialAddress == null) runCatching { fieldFocus.requestFocus() } }
}
