package org.jellyfin.androidtv.ui.startup.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.commit
import androidx.fragment.app.replace
import androidx.fragment.compose.content
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.login.PsyLoginBackground
import org.jellyfin.androidtv.psy.login.PsyQuietButton
import org.jellyfin.androidtv.ui.navigation.ProvideRouter
import org.jellyfin.androidtv.ui.settings.Routes
import org.jellyfin.androidtv.ui.settings.composable.SettingsDialog
import org.jellyfin.androidtv.ui.settings.composable.SettingsRouterContent
import org.jellyfin.androidtv.ui.settings.routes

/**
 * PsyFinity: only the background under the user and server selection. Help and settings sit in those pages
 * ([StartupActions]): D-pad focus does not move between two Compose views.
 */
class StartupToolbarFragment : Fragment() {
	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?
	): View = content {
		PsyLoginBackground()
	}
}

/** Help and settings, small at the bottom right (design 22). */
@Composable
fun StartupActions(fragmentManager: FragmentManager, modifier: Modifier = Modifier) {
	var settingsVisible by remember { mutableStateOf(false) }

	Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.padding(end = 26.dp, bottom = 16.dp)) {
		PsyQuietButton(tr("Hilfe", "Help"), PsyIcons.info, onClick = {
			fragmentManager.commit {
				addToBackStack(null)
				replace<ConnectHelpAlertFragment>(R.id.content_view)
			}
		})
		PsyQuietButton(tr("Einstellungen", "Settings"), PsyIcons.settings, onClick = { settingsVisible = true })
	}

	ProvideRouter(routes, Routes.AUTHENTICATION_FROM_LOGIN) {
		SettingsDialog(
			visible = settingsVisible,
			onDismissRequest = { settingsVisible = false }
		) {
			SettingsRouterContent()
		}
	}
}
