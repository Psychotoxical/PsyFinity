package org.jellyfin.playback.jellyfin

import org.jellyfin.playback.jellyfin.mediastream.mediaSource
import android.content.Context
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jellyfin.playback.core.backend.PlayerBackend
import org.jellyfin.playback.core.backend.PlayerBackendEventListener
import org.jellyfin.playback.core.mediastream.MediaConversionMethod
import org.jellyfin.playback.core.mediastream.MediaStreamResolver
import org.jellyfin.playback.core.mediastream.PlayableMediaStream
import org.jellyfin.playback.core.model.PlayState
import org.jellyfin.playback.core.model.PositionInfo
import org.jellyfin.playback.core.model.RepeatMode
import org.jellyfin.playback.core.playbackManager
import org.jellyfin.playback.core.plugin.playbackPlugin
import org.jellyfin.playback.core.queue.QueueEntry
import org.jellyfin.playback.core.queue.queue
import org.jellyfin.playback.core.queue.supplier.QueueSupplier
import org.jellyfin.playback.jellyfin.playsession.PlaySessionService
import org.jellyfin.playback.jellyfin.queue.baseItem
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.HttpClientOptions
import org.jellyfin.sdk.api.client.HttpMethod
import org.jellyfin.sdk.api.client.RawResponse
import org.jellyfin.sdk.api.sockets.SocketApi
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.PlaybackProgressInfo
import org.jellyfin.sdk.model.api.PlaybackStartInfo
import org.jellyfin.sdk.model.api.PlaybackStopInfo
import org.jellyfin.sdk.model.extensions.inWholeTicks
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.jellyfin.sdk.model.api.RepeatMode as SdkRepeatMode

private class RecordingApiClient : ApiClient() {
	val reports = CopyOnWriteArrayList<Any>()

	override val baseUrl = "http://localhost"
	override val accessToken: String? = null
	override val clientInfo = ClientInfo("test", "1")
	override val deviceInfo = DeviceInfo("test", "test")
	override val httpClientOptions = HttpClientOptions()
	override val webSocket: SocketApi get() = error("no socket in tests")

	override fun update(baseUrl: String?, accessToken: String?, clientInfo: ClientInfo, deviceInfo: DeviceInfo) = Unit

	override suspend fun request(
		method: HttpMethod,
		pathTemplate: String,
		pathParameters: Map<String, Any?>,
		queryParameters: Map<String, Any?>,
		requestBody: Any?,
	): RawResponse {
		requestBody?.let(reports::add)
		return RawResponse(ByteArray(0), 204, emptyMap())
	}
}

@OptIn(ExperimentalCoroutinesApi::class)
class PlaySessionTests : FunSpec({
	beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
	afterTest { Dispatchers.resetMain() }

	class Setup(progressInterval: Duration) {
		val api = RecordingApiClient()
		lateinit var events: PlayerBackendEventListener
		val entry = QueueEntry().apply { baseItem = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.AUDIO) }
		val stream = PlayableMediaStream("session", MediaConversionMethod.None, mockk(), emptyList(), entry, "")
		val backend = mockk<PlayerBackend>(relaxed = true) {
			every { setListener(any()) } answers { firstArg<PlayerBackendEventListener?>()?.let { events = it } }
			every { getPositionInfo() } returns PositionInfo(3.minutes, 3.minutes, 5.minutes)
		}
		val manager = playbackManager(mockk<Context>(relaxed = true)) {
			install(playbackPlugin {
				provide(backend)
				provide(object : MediaStreamResolver {
					override suspend fun getStream(queueEntry: QueueEntry) = stream
				})
				provide(PlaySessionService(api, progressInterval, seekReportDelay = 50.milliseconds))
			})
		}

		suspend fun start() {
			manager.queue.addSupplier(object : QueueSupplier {
				override val size = 1
				override suspend fun getItem(index: Int) = entry.takeIf { index == 0 }
			})
			// Lets the services subscribe to the player events
			delay(200.milliseconds)
			events.onPlayStateChange(PlayState.PLAYING, false, stream, Duration.ZERO)
			eventually(2.seconds) { api.reports.filterIsInstance<PlaybackStartInfo>().size shouldBe 1 }
		}

		fun progress() = api.reports.filterIsInstance<PlaybackProgressInfo>()
	}

	test("the start is reported once the first buffering is over, and buffering is no pause") {
		val setup = Setup(1.hours)
		delay(200.milliseconds)
		setup.events.onPlayStateChange(PlayState.PLAYING, true, setup.stream, Duration.ZERO)
		delay(200.milliseconds)
		setup.api.reports.size shouldBe 0

		setup.events.onPlayStateChange(PlayState.PLAYING, false, setup.stream, Duration.ZERO)
		setup.events.onPlayStateChange(PlayState.PLAYING, true, setup.stream, 1.minutes)
		setup.events.onPlayStateChange(PlayState.PLAYING, false, setup.stream, 1.minutes)
		delay(200.milliseconds)
		setup.api.reports.size shouldBe 1
	}

	test("the position is reported regularly while playing, but not in a pause or after the end") {
		val setup = Setup(50.milliseconds)
		setup.start()
		eventually(2.seconds) { setup.progress().size shouldBeGreaterThan 2 }
		setup.progress().first().positionTicks shouldBe 3.minutes.inWholeTicks

		setup.events.onPlayStateChange(PlayState.PAUSED, false, setup.stream, 3.minutes)
		delay(200.milliseconds)
		val paused = setup.progress().size
		delay(200.milliseconds)
		setup.progress().size shouldBe paused

		setup.events.onPlayStateChange(PlayState.PLAYING, false, setup.stream, 3.minutes)
		eventually(2.seconds) { setup.progress().size shouldBeGreaterThan paused + 2 }

		setup.events.onPlayStateChange(PlayState.STOPPED, false, setup.stream, 3.minutes)
		delay(200.milliseconds)
		val stopped = setup.progress().size
		delay(200.milliseconds)
		setup.progress().size shouldBe stopped
	}

	test("several jumps in a row are reported once") {
		val setup = Setup(1.hours)
		setup.start()
		repeat(5) { setup.events.onSeek(setup.stream, 3.minutes) }
		eventually(2.seconds) { setup.progress().size shouldBe 1 }
		delay(200.milliseconds)
		setup.progress().single().positionTicks shouldBe 3.minutes.inWholeTicks
	}

	test("an error is not reported as a regular end, and a repeated title not as repeating all") {
		val setup = Setup(1.hours)
		setup.manager.state.setRepeatMode(RepeatMode.REPEAT_ENTRY_INFINITE)
		setup.start()
		setup.api.reports.filterIsInstance<PlaybackStartInfo>().single().repeatMode shouldBe SdkRepeatMode.REPEAT_ONE

		setup.events.onPlayStateChange(PlayState.ERROR, false, setup.stream, 1.minutes)
		setup.events.onPlayStateChange(PlayState.STOPPED, false, setup.stream, 1.minutes)
		eventually(2.seconds) { setup.api.reports.filterIsInstance<PlaybackStopInfo>().size shouldBe 1 }
		delay(200.milliseconds)
		setup.api.reports.filterIsInstance<PlaybackStopInfo>().single().failed shouldBe true
	}

	test("the reports name the media source that plays") {
		val setup = Setup(50.milliseconds)
		setup.entry.mediaSource = mockk { every { id } returns "source" }
		setup.start()
		eventually(2.seconds) { setup.progress().size shouldBeGreaterThan 0 }
		setup.api.reports.filterIsInstance<PlaybackStartInfo>().single().mediaSourceId shouldBe "source"
		setup.progress().first().mediaSourceId shouldBe "source"
	}
})
