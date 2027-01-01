package org.jellyfin.androidtv.ui.playback

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.MutableLiveData
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.jellyfin.androidtv.data.compat.PlaybackException
import org.jellyfin.androidtv.data.compat.StreamInfo
import org.jellyfin.androidtv.data.compat.VideoOptions
import org.jellyfin.androidtv.ui.playback.nextup.NextUpState
import org.jellyfin.androidtv.ui.playback.nextup.NextUpViewModel
import org.jellyfin.androidtv.ui.playback.segment.MediaSegmentRepository
import org.jellyfin.androidtv.ui.playback.stillwatching.StillWatchingState
import org.jellyfin.androidtv.ui.playback.stillwatching.StillWatchingViewModel
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.androidtv.util.apiclient.Response
import org.jellyfin.sdk.model.api.MediaSegmentDto
import org.jellyfin.sdk.model.api.PlayMethod
import org.jellyfin.sdk.model.api.PlaybackErrorCode
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import java.util.UUID

private class TestOwner : LifecycleOwner {
	private val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
	override val lifecycle: Lifecycle get() = registry
}

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackRequestFailureTests : FunSpec({
	beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
	afterTest { Dispatchers.resetMain() }

	test("seeking in a transcoded stream still asks for the new stream when the old one cannot be stopped") {
		val api = FakeApiClient()
		val stream = StreamInfo().apply {
			playSessionId = "session"
			playMethod = PlayMethod.TRANSCODE
		}
		val result = CompletableDeferred<Exception>()

		PlaybackManager(api).changeVideoStream(
			TestOwner(),
			stream,
			VideoOptions().apply { itemId = UUID.randomUUID() },
			0,
			object : Response<StreamInfo>() {
				override fun onResponse(response: StreamInfo) = Unit
				override fun onError(exception: Exception) {
					result.complete(exception)
				}
			},
		).join()

		withTimeout(5_000) { result.await() }.shouldBeInstanceOf<Exception>()
		api.requests.size shouldBe 2
	}

	test("the reason the server gives for refusing a stream reaches the player") {
		val result = CompletableDeferred<Exception>()
		PlaybackManager(FakeApiClient { """{"MediaSources":[],"ErrorCode":"NotAllowed"}""" }).getVideoStreamInfo(
			TestOwner(),
			VideoOptions().apply { itemId = UUID.randomUUID() },
			0,
			object : Response<StreamInfo>() {
				override fun onResponse(response: StreamInfo) = Unit
				override fun onError(exception: Exception) {
					result.complete(exception)
				}
			},
		).join()

		withTimeout(5_000) { result.await() }.shouldBeInstanceOf<PlaybackException>().errorCode shouldBe PlaybackErrorCode.NOT_ALLOWED
	}

	test("the next episode screen reports missing data when the server is gone") {
		val viewModel = NextUpViewModel(mockk(), FakeApiClient(), mockk())
		viewModel.setItemId(UUID.randomUUID()).join()
		viewModel.state.value shouldBe NextUpState.NO_DATA
	}

	test("the still watching screen reports missing data when the server is gone") {
		val viewModel = StillWatchingViewModel(mockk(), FakeApiClient(), mockk(), mockk())
		viewModel.setItemId(UUID.randomUUID()).join()
		viewModel.state.value shouldBe StillWatchingState.NO_DATA
	}

	test("media segments that arrive after the player was closed do not start it again") {
		val segments = CompletableDeferred<List<MediaSegmentDto>>()
		val repository = mockk<MediaSegmentRepository> { coEvery { getSegmentsForItem(any()) } coAnswers { segments.await() } }
		startKoin { modules(module { single<MediaSegmentRepository> { repository } }) }
		try {
			val owner = TestOwner()
			val fragment = mockk<CustomPlaybackOverlayFragment>(relaxed = true) {
				every { lifecycle } returns owner.lifecycle
				every { viewLifecycleOwnerLiveData } returns mockk<MutableLiveData<LifecycleOwner>> { every { value } returns owner }
			}
			var current: CustomPlaybackOverlayFragment? = fragment
			val controller = mockk<PlaybackController>(relaxed = true) {
				every { this@mockk.fragment } answers { current }
				every { hasFragment() } answers { current != null }
				every { hasInitializedVideoManager() } answers { current != null }
			}
			var started = false
			controller.applyMediaSegments(mockk()) { started = true }

			current = null
			segments.complete(emptyList())
			started shouldBe false
		} finally {
			stopKoin()
		}
	}
})
