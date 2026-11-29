package org.jellyfin.androidtv.psy.library

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import org.koin.androidx.viewmodel.ext.android.viewModel

/** One level of a library (movies, a collection, shows, seasons, episodes or a file library) in the Estuary list layout. */
class PsyLibraryFragment : Fragment() {
	companion object {
		const val ARG_LEVEL = "psy_level"
		const val ARG_LABEL = "psy_label"
		const val ARG_PARENT = "psy_parent"
	}

	private val viewModel by viewModel<PsyLibraryViewModel>()

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		val level = arguments?.getString(ARG_LEVEL)?.let(::decodeLevel)
		if (level != null) {
			PsyLibraryScreen(
				viewModel = viewModel,
				level = level,
				label = arguments?.getString(ARG_LABEL).orEmpty(),
				parentName = arguments?.getString(ARG_PARENT),
			)
		}
	}

	override fun onResume() {
		super.onResume()
		// Back from details, playback or a deeper level: put the focus back and reload quietly.
		viewModel.onReturned()
		// Give the Compose view the Android focus, so the first key press moves inside the list.
		view?.takeIf { !it.hasFocus() }?.requestFocus()
	}
}
