package org.jellyfin.androidtv.psy.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import org.koin.androidx.viewmodel.ext.android.viewModel

/** Psy home screen: main menu on the left, continue watching and recently added as vertical lists. */
class PsyHomeFragment : Fragment() {
	private val viewModel by viewModel<PsyHomeViewModel>()

	// The app is closed only via "Aus" → "App beenden", never by one Back too many.
	private val backCallback = object : OnBackPressedCallback(true) {
		override fun handleOnBackPressed() = viewModel.onBack()
	}

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		PsyHomeScreen(viewModel = viewModel)
	}

	override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
		super.onViewCreated(view, savedInstanceState)
		requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backCallback)
	}

	override fun onResume() {
		super.onResume()
		// Before the view takes the focus: remember where it was, then let the screen put it back.
		viewModel.onResumed()
		viewModel.refresh()
		// Give the Compose view the Android focus, so the first key press already moves inside the screen.
		view?.takeIf { !it.hasFocus() }?.requestFocus()
	}
}
