package org.jellyfin.androidtv.util.sdk

import android.content.Context
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.lifecycleScope
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.ui.playback.PlaybackControllerContainer
import org.jellyfin.androidtv.ui.playback.PlaybackLauncher
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class SdkPlaybackHelperTests : FunSpec({
	val launcher = mockk<PlaybackLauncher>(relaxed = true)
	val preferences = mockk<UserPreferences> { every { this@mockk[UserPreferences.resumeSubtractDuration] } returns "0" }
	val toast = mockk<Toast>(relaxed = true)

	beforeTest {
		Dispatchers.setMain(UnconfinedTestDispatcher())
		clearMocks(launcher, toast)
		mockkStatic(Toast::class)
		every { Toast.makeText(any(), any<Int>(), any()) } returns toast
		every { Toast.makeText(any(), any<CharSequence>(), any()) } returns toast
	}
	afterTest {
		unmockkStatic(Toast::class)
		Dispatchers.resetMain()
	}

	fun context(): Context = mockk<Context>(relaxed = true, moreInterfaces = arrayOf(LifecycleOwner::class)).also {
		val registry = LifecycleRegistry.createUnsafe(it as LifecycleOwner)
		every { it.lifecycle } returns registry
		registry.currentState = Lifecycle.State.RESUMED
	}

	suspend fun Context.finish() = (this as LifecycleOwner).lifecycleScope.coroutineContext.job.children.toList().joinAll()

	fun helper(api: FakeApiClient) = SdkPlaybackHelper(api, preferences, launcher, PlaybackControllerContainer())

	test("an unreachable server shows a message and leaves the queue alone") {
		val context = context()
		with(helper(FakeApiClient())) {
			retrieveAndPlay(UUID.randomUUID(), false, context)
			retrieveAndPlay(listOf(UUID.randomUUID()), false, null, null, context)
			playInstantMix(context, mockk { every { id } returns UUID.randomUUID() })
		}
		context.finish()

		verify(exactly = 3) { toast.show() }
		verify(exactly = 0) { launcher.launch(any(), any(), any(), any(), any(), any()) }
	}

	test("a remote request for titles that are gone starts nothing") {
		val context = context()
		helper(FakeApiClient { """{"Items":[],"TotalRecordCount":0,"StartIndex":0}""" })
			.retrieveAndPlay(listOf(UUID.randomUUID()), false, null, null, context)
		context.finish()

		verify(exactly = 1) { toast.show() }
		verify(exactly = 0) { launcher.launch(any(), any(), any(), any(), any(), any()) }
	}

	test("a remote list starts at the wanted title and resumes that one") {
		val ids = List(4) { UUID.randomUUID() }
		val api = FakeApiClient {
			val items = ids.drop(2).joinToString(",") { id ->
				val ticks = if (id == ids[2]) 600_000_000 else 0
				"""{"Id":"$id","Type":"Movie","UserData":{"PlaybackPositionTicks":$ticks,"PlayCount":0,"IsFavorite":false,"Played":false,"Key":"","ItemId":"$id"},"MediaType":"Video"}"""
			}
			"""{"Items":[$items],"TotalRecordCount":2,"StartIndex":0}"""
		}
		val context = context()
		helper(api).retrieveAndPlay(ids, false, null, 2, context)
		context.finish()

		api.requests.single().query["ids"] shouldBe ids.drop(2)
		verify { launcher.launch(any(), match<List<BaseItemDto>> { it.first().id == ids[2] }, 60_000, any(), 0, false) }
	}

	test("a long playlist is queued completely, in order or shuffled without repeating a title") {
		val ids = List(1200) { UUID.randomUUID() }
		for (shuffle in listOf(false, true)) {
			lateinit var api: FakeApiClient
			api = FakeApiClient { path ->
				if (!path.endsWith("/Items")) """{"Id":"${ids[0]}","Type":"Playlist","MediaType":"Audio"}"""
				else {
					val query = api.requests.last().query
					val items = ids.drop(query["startIndex"] as Int).take(query["limit"] as Int)
						.joinToString(",") { """{"Id":"$it","Type":"Audio","MediaType":"Audio"}""" }
					"""{"Items":[$items],"TotalRecordCount":${ids.size},"StartIndex":0}"""
				}
			}
			val context = context()
			helper(api).retrieveAndPlay(ids[0], shuffle, context)
			context.finish()

			verify {
				launcher.launch(
					any(),
					match<List<BaseItemDto>> { items ->
						val queued = items.map { it.id }
						queued.toSet() == ids.toSet() && queued.size == ids.size && (queued == ids) == !shuffle
					},
					any(), any(), 0, shuffle,
				)
			}
		}
	}
})
