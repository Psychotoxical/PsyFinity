package org.jellyfin.androidtv.psy.player

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content

/** "Läuft gerade" in Psy look; Back leaves the page, the music keeps playing. */
class PsyNowPlayingFragment : Fragment() {
	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		PsyNowPlayingScreen()
	}

	override fun onResume() {
		super.onResume()
		view?.takeIf { !it.hasFocus() }?.requestFocus()
	}
}
