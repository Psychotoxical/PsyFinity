package org.jellyfin.androidtv.psy.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import org.koin.androidx.viewmodel.ext.android.viewModel

/** Search in the list layout: field on top, hits grouped by movies, series, episodes, people and concerts. */
class PsySearchFragment : Fragment() {
	companion object {
		const val ARG_QUERY = "psy_query"
	}

	private val viewModel by viewModel<PsySearchViewModel>()

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		// Search started from outside (Google TV search, voice): start with that term.
		arguments?.getString(ARG_QUERY)?.takeIf { it.isNotBlank() && viewModel.term.value.isEmpty() }?.let {
			viewModel.focusFirstHit = true
			viewModel.setTerm(it)
		}
	}

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		PsySearchScreen(viewModel = viewModel)
	}

	override fun onResume() {
		super.onResume()
		viewModel.onReturned()
		// Back from a hit the screen focuses that hit itself; focusing the view first would open the keyboard on the field.
		if (viewModel.focusedRow < 0) view?.takeIf { !it.hasFocus() }?.requestFocus()
	}
}
