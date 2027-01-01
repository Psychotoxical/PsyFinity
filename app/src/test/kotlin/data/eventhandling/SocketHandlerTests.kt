package org.jellyfin.androidtv.data.eventhandling

import android.widget.Toast
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import io.kotest.core.spec.style.FunSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.playback.PlaybackControllerContainer
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class SocketHandlerTests : FunSpec({
	test("a library that cannot be opened remotely shows a message and stays on the page") {
		Dispatchers.setMain(UnconfinedTestDispatcher())
		mockkStatic(Toast::class)
		try {
			val toast = mockk<Toast>(relaxed = true)
			every { Toast.makeText(any(), any<Int>(), any()) } returns toast
			val navigation = mockk<NavigationRepository>(relaxed = true)
			val handler = SocketHandler(
				context = mockk(),
				api = FakeApiClient(),
				dataRefreshService = mockk(),
				mediaManager = mockk(),
				playbackControllerContainer = PlaybackControllerContainer(),
				navigationRepository = navigation,
				audioManager = mockk(),
				playbackHelper = mockk(),
				lifecycle = LifecycleRegistry.createUnsafe(mockk<LifecycleOwner>()),
			)

			handler.onDisplayContent(UUID.randomUUID(), BaseItemKind.COLLECTION_FOLDER)

			verify { toast.show() }
			verify(exactly = 0) { navigation.navigate(any()) }
		} finally {
			unmockkStatic(Toast::class)
			Dispatchers.resetMain()
		}
	}
})
