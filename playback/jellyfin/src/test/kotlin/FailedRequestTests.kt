package org.jellyfin.playback.jellyfin

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.playback.core.mediastream.MediaStreamUnreachableException
import org.jellyfin.playback.core.queue.QueueEntry
import org.jellyfin.playback.core.queue.metadata
import org.jellyfin.playback.jellyfin.lyrics.LyricsPlayerService
import org.jellyfin.playback.jellyfin.lyrics.lyrics
import org.jellyfin.playback.jellyfin.mediasegment.MediaSegmentService
import org.jellyfin.playback.jellyfin.mediasegment.mediaSegments
import org.jellyfin.playback.jellyfin.mediastream.JellyfinMediaStreamResolver
import org.jellyfin.playback.jellyfin.queue.baseItem
import org.jellyfin.playback.jellyfin.queue.createBaseItemQueueEntry
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.HttpClientOptions
import org.jellyfin.sdk.api.client.HttpMethod
import org.jellyfin.sdk.api.client.RawResponse
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.sockets.SocketApi
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaType
import java.util.UUID

private class UnreachableApiClient(
	private val error: ApiClientException = ApiClientException("server unreachable"),
) : ApiClient() {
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
	): RawResponse = throw error
}

class FailedRequestTests : FunSpec({
	val api = UnreachableApiClient()

	fun entry() = QueueEntry().apply {
		baseItem = mockk<BaseItemDto> {
			every { id } returns UUID.randomUUID()
			every { hasLyrics } returns true
		}
	}

	test("no answer is told apart from a title that cannot be played") {
		fun resolver(error: ApiClientException) = JellyfinMediaStreamResolver(
			api = UnreachableApiClient(error),
			deviceProfileBuilder = { mockk(relaxed = true) },
		)

		val entry = QueueEntry().apply { baseItem = BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.AUDIO, mediaType = MediaType.AUDIO) }
		shouldThrow<MediaStreamUnreachableException> { resolver(ApiClientException("server unreachable")).getStream(entry) }
		shouldThrow<MediaStreamUnreachableException> { resolver(InvalidStatusException(503)).getStream(entry) }
		shouldThrow<InvalidStatusException> { resolver(InvalidStatusException(404)).getStream(entry) }
	}

	test("a track on a sampler shows its own artist") {
		fun artist(artists: List<String>?) = createBaseItemQueueEntry(
			api,
			BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.AUDIO, mediaType = MediaType.AUDIO, artists = artists, albumArtist = "Various Artists"),
		).metadata.artist

		artist(listOf("Band A", "Band B")) shouldBe "Band A, Band B"
		artist(emptyList()) shouldBe "Various Artists"
		artist(null) shouldBe "Various Artists"
	}

	test("music plays on without lyrics when they cannot be loaded") {
		val entry = entry()
		LyricsPlayerService(api).fetchLyrics(entry)
		entry.lyrics shouldBe null
	}

	test("playback goes on without media segments when they cannot be loaded") {
		val entry = entry()
		MediaSegmentService(api, emptySet()).fetchMediaSegments(entry)
		entry.mediaSegments shouldBe null
	}
})
