package org.jellyfin.androidtv.psy.info

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.util.UUID

/** Info page of a movie, episode or file (Estuary DialogVideoInfo). */
class PsyInfoFragment : Fragment() {
	companion object {
		const val ARG_ID = "psy_item"
	}

	private val viewModel by viewModel<PsyInfoViewModel>()

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		val id = arguments?.getString(ARG_ID)?.let { runCatching { UUID.fromString(it) }.getOrNull() }
		if (id != null) PsyInfoScreen(viewModel = viewModel, itemId = id)
	}

	override fun onResume() {
		super.onResume()
		// Back from the player or a person page: put the focus back and refresh the resume point.
		viewModel.onReturned()
		view?.takeIf { !it.hasFocus() }?.requestFocus()
	}
}
