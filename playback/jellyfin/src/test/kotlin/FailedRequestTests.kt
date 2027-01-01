package org.jellyfin.playback.jellyfin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.playback.core.queue.QueueEntry
import org.jellyfin.playback.jellyfin.lyrics.LyricsPlayerService
import org.jellyfin.playback.jellyfin.lyrics.lyrics
import org.jellyfin.playback.jellyfin.mediasegment.MediaSegmentService
import org.jellyfin.playback.jellyfin.mediasegment.mediaSegments
import org.jellyfin.playback.jellyfin.queue.baseItem
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.HttpClientOptions
import org.jellyfin.sdk.api.client.HttpMethod
import org.jellyfin.sdk.api.client.RawResponse
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.sockets.SocketApi
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo
import org.jellyfin.sdk.model.api.BaseItemDto
import java.util.UUID

private class UnreachableApiClient : ApiClient() {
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
	): RawResponse = throw ApiClientException("server unreachable")
}

class FailedRequestTests : FunSpec({
	val api = UnreachableApiClient()

	fun entry() = QueueEntry().apply {
		baseItem = mockk<BaseItemDto> {
			every { id } returns UUID.randomUUID()
			every { hasLyrics } returns true
		}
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
