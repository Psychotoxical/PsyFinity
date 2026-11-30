package org.jellyfin.androidtv.psy.seerr

import android.view.LayoutInflater
import android.view.ViewGroup
import android.os.Bundle
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import org.koin.androidx.viewmodel.ext.android.viewModel

/** Wishes over Seerr: search, popular titles, own wishes, and for managers the open wishes of everybody. */
class PsyWishesFragment : Fragment() {
	private val viewModel by viewModel<PsyWishesViewModel>()

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		PsyWishesScreen(viewModel = viewModel)
	}

	override fun onResume() {
		super.onResume()
		viewModel.onReturned()
	}
}
