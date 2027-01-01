package org.jellyfin.androidtv.util

import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.jellyfin.sdk.api.client.ApiClient
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import java.util.UUID
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
class KeyProcessorHelperTests : FunSpec({
	test("a failed request for the first unwatched episode shows its message on the main thread") {
		val mainThread = Executors.newSingleThreadExecutor { Thread(it, "test-main") }.asCoroutineDispatcher()
		Dispatchers.setMain(mainThread)
		startKoin {
			modules(module {
				single<ApiClient> { FakeApiClient() }
				single<PlaybackHelper> { mockk() }
			})
		}
		mockkStatic(Toast::class)
		try {
			val toastThread = CompletableDeferred<String>()
			every { Toast.makeText(any(), any<Int>(), any()) } answers {
				toastThread.complete(Thread.currentThread().name)
				mockk(relaxed = true)
			}
			val owner = mockk<LifecycleOwner>()
			val registry = LifecycleRegistry.createUnsafe(owner).apply { currentState = Lifecycle.State.RESUMED }
			val activity = mockk<FragmentActivity>(relaxed = true) { every { lifecycle } returns registry }

			activity.playFirstUnwatchedItem(UUID.randomUUID())

			withTimeout(5_000) { toastThread.await() }.substringBefore(" @") shouldBe "test-main"
		} finally {
			unmockkStatic(Toast::class)
			stopKoin()
			Dispatchers.resetMain()
			mainThread.close()
		}
	}
})
