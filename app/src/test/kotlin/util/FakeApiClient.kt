package org.jellyfin.androidtv.util

import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.HttpClientOptions
import org.jellyfin.sdk.api.client.HttpMethod
import org.jellyfin.sdk.api.client.RawResponse
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.sockets.SocketApi
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo

/** Server stand-in: [answer] gets the path of each request and returns the JSON body or throws. */
class FakeApiClient(
	override var baseUrl: String? = "http://localhost",
	override var accessToken: String? = null,
	private val answer: suspend (path: String) -> String = { throw ApiClientException("server unreachable") },
) : ApiClient() {
	data class Request(val path: String, val query: Map<String, Any?>, val body: Any?)

	val requests = mutableListOf<Request>()

	override var clientInfo = ClientInfo("test", "1")
	override var deviceInfo = DeviceInfo("test", "test")
	override val httpClientOptions = HttpClientOptions()
	override val webSocket: SocketApi get() = error("no socket in tests")

	override fun update(baseUrl: String?, accessToken: String?, clientInfo: ClientInfo, deviceInfo: DeviceInfo) {
		this.baseUrl = baseUrl
		this.accessToken = accessToken
		this.clientInfo = clientInfo
		this.deviceInfo = deviceInfo
	}

	override suspend fun request(
		method: HttpMethod,
		pathTemplate: String,
		pathParameters: Map<String, Any?>,
		queryParameters: Map<String, Any?>,
		requestBody: Any?,
	): RawResponse {
		requests += Request(pathTemplate, queryParameters, requestBody)
		return RawResponse(answer(pathTemplate).toByteArray(), 200, emptyMap())
	}
}
