package org.jellyfin.androidtv.ui.playback

import android.os.Handler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.MutableLiveData
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jellyfin.androidtv.data.compat.StreamInfo
import org.jellyfin.androidtv.data.compat.VideoOptions
import org.jellyfin.androidtv.data.model.DataRefreshService
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.preference.constant.NextUpBehavior
import org.jellyfin.androidtv.preference.constant.RefreshRateSwitchingBehavior
import org.jellyfin.androidtv.preference.constant.StillWatchingBehavior
import org.jellyfin.androidtv.preference.constant.ZoomMode
import org.jellyfin.androidtv.ui.InteractionTrackerViewModel
import org.jellyfin.androidtv.ui.playback.segment.MediaSegmentRepository
import org.jellyfin.androidtv.util.apiclient.ReportingHelper
import org.jellyfin.androidtv.util.apiclient.Response
import org.jellyfin.androidtv.util.profile.createDeviceProfile
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.ServerVersion
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PlayMethod
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import java.util.UUID

/** A [PlaybackController] with a player and a server that do what the test says. */
private class Setup(nextUp: NextUpBehavior, stillWatching: StillWatchingBehavior) {
	class Request(val options: VideoOptions, val ticks: Long, val answer: Response<StreamInfo>)

	val requests = mutableListOf<Request>()
	val reported = mutableListOf<Pair<Long, Boolean>>()
	val delayed = mutableListOf<Pair<Runnable, Long>>()
	val queue = VideoQueueManager()
	val tracker = mockk<InteractionTrackerViewModel>(relaxed = true) { every { getShowStillWatching() } returns false }
	var playing = false
	var position = 0L
	var seekable = true

	private val owner = object : LifecycleOwner {
		private val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
		override val lifecycle: Lifecycle get() = registry
	}
	val fragment = mockk<CustomPlaybackOverlayFragment>(relaxed = true) {
		every { lifecycle } returns owner.lifecycle
		every { viewLifecycleOwnerLiveData } returns mockk<MutableLiveData<LifecycleOwner>> { every { value } returns owner }
	}.also { it.leanbackOverlayFragment = mockk(relaxed = true) }
	val player = mockk<VideoManager>(relaxed = true) {
		every { isInitialized } returns true
		every { isPlaying } answers { playing }
		every { isSeekable } answers { seekable }
		every { currentPosition } answers { position }
		every { duration } returns DURATION
		every { seekTo(any()) } answers { firstArg<Long>().also { position = it } }
		every { play() } answers { playing = true }
		every { pause() } answers { playing = false }
		every { stopPlayback() } answers { playing = false }
		every { setExoPlayerTrack(any(), any(), any()) } returns true
	}

	init {
		mockkConstructor(Handler::class)
		every { anyConstructed<Handler>().postDelayed(any(), any<Long>()) } answers { delayed.add(firstArg<Runnable>() to secondArg()) }
		every { anyConstructed<Handler>().post(any()) } answers { firstArg<Runnable>().run().let { true } }
		every { anyConstructed<Handler>().removeCallbacks(any<Runnable>()) } answers {
			delayed.removeAll { it.first === firstArg<Runnable>() }
			Unit
		}
		mockkStatic("org.jellyfin.androidtv.util.profile.DeviceProfileKt")
		every { createDeviceProfile(any(), any(), any()) } returns mockk()
		mockkStatic("org.jellyfin.androidtv.psy.player.PsyAudioChoiceKt")
		every { org.jellyfin.androidtv.psy.player.preferredAudioIndex(any<android.content.Context>(), any(), any()) } returns null
		mockkStatic("org.jellyfin.androidtv.ui.playback.PlaybackControllerHelperKt")
		every { any<PlaybackController>().disableDefaultSubtitles() } returns Unit
		every { any<PlaybackController>().createAudioDeviceWatcher(any()) } returns mockk(relaxed = true)

		val preferences = mockk<UserPreferences>(relaxed = true) {
			every { this@mockk[UserPreferences.refreshRateSwitchingBehavior] } returns RefreshRateSwitchingBehavior.DISABLED
			every { this@mockk[UserPreferences.subtitlesBurnDuringTranscode] } returns false
			every { this@mockk[UserPreferences.videoStartDelay] } returns 0L
			every { this@mockk[UserPreferences.liveTvDirectPlayEnabled] } returns false
			every { this@mockk[UserPreferences.nextUpBehavior] } returns nextUp
			every { this@mockk[UserPreferences.stillWatchingBehavior] } returns stillWatching
			every { this@mockk[UserPreferences.playerZoomMode] } returns ZoomMode.FIT
		}
		val manager = mockk<PlaybackManager> {
			every { getVideoStreamInfo(any(), any(), any(), any()) } answers {
				requests.add(Request(secondArg(), thirdArg(), arg(3)))
				mockk()
			}
			every { changeVideoStream(any(), any(), any(), any(), any()) } answers {
				requests.add(Request(thirdArg(), arg(3), arg(4)))
				mockk()
			}
		}
		val reporting = mockk<ReportingHelper>(relaxed = true) {
			every { reportProgress(any(), any(), any(), any(), any(), any()) } answers { reported.add(arg<Long>(4) / 10_000 to arg(5)) }
		}
		val segments = mockk<MediaSegmentRepository> { coEvery { getSegmentsForItem(any()) } returns emptyList() }
		startKoin {
			modules(module {
				single<PlaybackManager> { manager }
				single<UserPreferences> { preferences }
				single<VideoQueueManager> { queue }
				single<ApiClient> { mockk(relaxed = true) }
				single<DataRefreshService> { mockk(relaxed = true) }
				single<ReportingHelper> { reporting }
				single<InteractionTrackerViewModel> { tracker }
				single<MediaSegmentRepository> { segments }
				single { ServerVersion(12, 0, 0) }
			})
		}
	}

	val items = List(3) { item() }
	val controller = PlaybackController(items, fragment).apply { init(player, fragment) }

	/** @param burnedIn The subtitle track the server burns into the picture. */
	fun stream(method: PlayMethod = PlayMethod.DIRECT_PLAY, burnedIn: Int? = null) = StreamInfo().apply {
		mediaSource = source(burnedIn)
		mediaUrl = "http://localhost/video"
		playMethod = method
	}

	/** The server answers the last request and the player starts at [at]. */
	fun start(at: Long = 0, stream: StreamInfo = stream()) {
		requests.last().answer.onResponse(stream)
		playing = true
		position = at
		controller.onPrepared()
		repeat(4) { controller.onProgress() }
	}

	companion object {
		const val DURATION = 3_600_000L

		private fun audio(number: Int) = mockk<MediaStream>(relaxed = true) {
			every { index } returns number
			every { type } returns MediaStreamType.AUDIO
			every { language } returns "ger"
		}

		private fun burnedIn(number: Int) = mockk<MediaStream>(relaxed = true) {
			every { index } returns number
			every { type } returns MediaStreamType.SUBTITLE
			every { language } returns "sub$number"
			every { deliveryMethod } returns SubtitleDeliveryMethod.ENCODE
		}

		val source = source(null)

		private fun source(subtitle: Int?) = mockk<MediaSourceInfo>(relaxed = true) {
			every { id } returns "source"
			every { mediaStreams } returns listOf(audio(0), audio(1), burnedIn(2), burnedIn(3))
			every { defaultAudioStreamIndex } returns 0
			every { defaultSubtitleStreamIndex } returns subtitle
			every { runTimeTicks } returns DURATION * 10_000
		}

		fun item() = mockk<BaseItemDto>(relaxed = true) {
			every { id } returns UUID.randomUUID()
			every { type } returns BaseItemKind.EPISODE
			every { locationType } returns null
			every { mediaSources } returns listOf(source)
			every { mediaStreams } returns null
			every { runTimeTicks } returns DURATION * 10_000
		}
	}
}

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackControllerTests : FunSpec({
	fun playerTest(
		name: String,
		nextUp: NextUpBehavior = NextUpBehavior.DISABLED,
		stillWatching: StillWatchingBehavior = StillWatchingBehavior.DISABLED,
		block: Setup.() -> Unit,
	) = test(name) {
		Dispatchers.setMain(UnconfinedTestDispatcher())
		try {
			Setup(nextUp, stillWatching).block()
		} finally {
			stopKoin()
			unmockkAll()
			Dispatchers.resetMain()
		}
	}

	playerTest("a late answer for the previous item does not replace the current one") {
		controller.play(0)
		controller.next()
		val (first, second) = requests
		val stream = stream()
		second.answer.onResponse(stream)
		first.answer.onResponse(stream())
		first.answer.onError(Exception("late"))

		controller.currentStreamInfo shouldBe stream
		verify(exactly = 1) { player.setMediaStreamInfo(any(), any()) }
		verify(exactly = 0) { fragment.closePlayer() }
	}

	playerTest("seeking a paused video keeps it paused at the new position") {
		controller.play(0)
		start()
		controller.pause()
		controller.seek(60_000)

		controller.isPaused shouldBe true
		playing shouldBe false
		controller.currentPosition shouldBe 60_000
		reported.last() shouldBe (60_000L to true)

		controller.play(controller.currentPosition)
		playing shouldBe true
	}

	playerTest("seeking a playing video keeps it playing") {
		controller.play(0)
		start()
		controller.seek(60_000)
		controller.isPaused shouldBe false
		playing shouldBe true
	}

	playerTest("a paused stream that cannot seek is rebuilt when playback goes on") {
		controller.play(0)
		start()
		controller.pause()
		seekable = false
		controller.seek(60_000)
		requests.size shouldBe 1
		controller.isPaused shouldBe true

		controller.play(controller.currentPosition)
		requests.size shouldBe 2
		requests.last().ticks shouldBe 60_000L * 10_000
	}

	playerTest("a paused video waits with the new stream after the audio output changed") {
		controller.play(0)
		start(at = 30_000)
		controller.pause()
		controller.refreshStream()
		controller.isPaused shouldBe true
		requests.size shouldBe 1

		controller.play(0)
		requests.size shouldBe 2
		requests.last().ticks shouldBe 30_000L * 10_000
	}

	playerTest("the audio track picked by the user stays when the same item is loaded again") {
		controller.play(0)
		start()
		controller.switchAudioStream(1)
		controller.refreshStream()
		requests.last().options.audioStreamIndex shouldBe 1

		start()
		controller.next()
		requests.last().options.audioStreamIndex shouldBe 0
	}

	playerTest("another audio track of a transcoded stream keeps a paused video paused and plays when it goes on") {
		controller.play(0)
		start(at = 30_000, stream = stream(PlayMethod.TRANSCODE))
		controller.pause()
		controller.switchAudioStream(1)

		controller.isPaused shouldBe true
		playing shouldBe false
		requests.size shouldBe 1
		controller.audioStreamIndex shouldBe 1

		controller.playPause()
		requests.size shouldBe 2
		requests.last().ticks shouldBe 30_000L * 10_000
		requests.last().options.audioStreamIndex shouldBe 1
		start(at = 30_000, stream = stream(PlayMethod.TRANSCODE))
		controller.isPaused shouldBe false
		playing shouldBe true
	}

	playerTest("burned-in subtitles picked, changed and switched off in a pause wait until playback goes on") {
		fun pick(index: Int, answer: StreamInfo) {
			val before = requests.size
			controller.pause()
			controller.setSubtitleIndex(index)
			controller.isPaused shouldBe true
			playing shouldBe false
			requests.size shouldBe before

			controller.playPause()
			requests.size shouldBe before + 1
			requests.last().ticks shouldBe 30_000L * 10_000
			requests.last().options.subtitleStreamIndex shouldBe index
			start(at = 30_000, stream = answer)
			playing shouldBe true
		}
		controller.play(0)
		start(at = 30_000)
		pick(2, stream(PlayMethod.TRANSCODE, burnedIn = 2))
		pick(3, stream(PlayMethod.TRANSCODE, burnedIn = 3))
		pick(-1, stream())
	}

	playerTest("a jump after picking a track in a pause decides where playback goes on") {
		controller.play(0)
		start(at = 30_000, stream = stream(PlayMethod.TRANSCODE))
		controller.pause()
		controller.switchAudioStream(1)
		controller.seek(60_000)
		controller.isPaused shouldBe true

		controller.playPause()
		requests.last().ticks shouldBe 60_000L * 10_000
		requests.last().options.audioStreamIndex shouldBe 1
	}

	playerTest("another audio track of a transcoded stream loads right away while the video plays") {
		controller.play(0)
		start(at = 30_000, stream = stream(PlayMethod.TRANSCODE))
		controller.switchAudioStream(1)
		requests.size shouldBe 2
		requests.last().ticks shouldBe 30_000L * 10_000
	}

	playerTest("the next episode starts directly when neither screen is due", stillWatching = StillWatchingBehavior.DEFAULT) {
		controller.play(0)
		start()
		controller.onCompletion()
		requests.last().options.itemId shouldBe items[1].id
		verify(exactly = 0) { fragment.showNextUp(any()) }
		verify(exactly = 0) { fragment.closePlayer() }
	}

	playerTest("the still watching screen shows when it is due", stillWatching = StillWatchingBehavior.DEFAULT) {
		every { tracker.getShowStillWatching() } returns true
		controller.play(0)
		start()
		controller.onCompletion()
		requests.size shouldBe 1
		val next = items[1].id
		verify { fragment.showStillWatching(next) }
	}

	playerTest("the position moves on in the next episode after skipping the credits") {
		controller.play(0)
		start()
		controller.seek(Setup.DURATION, true)
		start()
		position = 5_000
		controller.onProgress()
		controller.currentPosition shouldBe 5_000
	}

	playerTest("a pending jump is not carried over to the next item") {
		controller.play(0)
		start(at = 10_000)
		val skip = PlaybackController::class.java.getDeclaredMethod("skip", Int::class.java).apply { isAccessible = true }
		skip.invoke(controller, 30_000)
		delayed.count { it.second == 800L } shouldBe 1
		controller.next()
		delayed.filter { it.second == 800L }.shouldBeEmpty()
	}

	playerTest("the first progress report of a resumed film has its resume point") {
		controller.play(3_120_000)
		requests.last().answer.onResponse(stream())
		playing = true
		controller.onPrepared()
		reported.first() shouldBe (3_120_000L to false)
	}

	playerTest("subtitles that were off by themselves are not remembered as switched off") {
		controller.play(0)
		start()
		queue.getLastPlayedSubtitleLanguageIsoCode() shouldBe null
		// a track that is missing in the stream
		controller.setSubtitleIndex(9, true)
		queue.getLastPlayedSubtitleLanguageIsoCode() shouldBe null
	}

	playerTest("a remote pause and continue only act when the state differs") {
		controller.play(0)
		start()
		controller.setPaused(false)
		playing shouldBe true
		controller.setPaused(true)
		controller.setPaused(true)
		playing shouldBe false
		controller.setPaused(false)
		playing shouldBe true
	}
})
