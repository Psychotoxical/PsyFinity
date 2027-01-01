package org.jellyfin.androidtv.auth

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import kotlinx.coroutines.flow.toList
import org.jellyfin.androidtv.auth.model.ConnectedState
import org.jellyfin.androidtv.auth.model.UnableToConnectState
import org.jellyfin.androidtv.auth.repository.ServerRepositoryImpl
import org.jellyfin.androidtv.auth.store.AuthenticationStore
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.JellyfinOptions
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.discovery.DiscoveryService
import org.jellyfin.sdk.discovery.RecommendedServerInfo
import org.jellyfin.sdk.discovery.RecommendedServerInfoScore
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo
import org.jellyfin.sdk.model.api.PublicSystemInfo
import java.util.UUID

class ServerRepositoryTests : FunSpec({
	fun repository(discovery: DiscoveryService): ServerRepositoryImpl {
		val options = JellyfinOptions(
			context = mockk(relaxed = true),
			clientInfo = ClientInfo("test", "1"),
			deviceInfo = DeviceInfo("test", "test"),
			apiClientFactory = mockk(),
			socketConnectionFactory = mockk(),
			minimumServerVersion = Jellyfin.minimumVersion,
		)
		val jellyfin = spyk(Jellyfin(options)) {
			every { this@spyk.discovery } returns discovery
			every { createApi(any(), any(), any(), any(), any()) } returns FakeApiClient()
		}
		return ServerRepositoryImpl(jellyfin, mockk<AuthenticationStore>(relaxed = true) {
			every { getServer(any()) } returns null
			every { getServers() } returns emptyMap()
		})
	}

	test("a server is added with the default look when its branding cannot be loaded") {
		val info = mockk<PublicSystemInfo>(relaxed = true) {
			every { id } returns UUID.randomUUID().toString()
			every { serverName } returns "Server"
			every { version } returns "12.0.0"
		}
		val recommendation = mockk<RecommendedServerInfo> {
			every { address } returns "http://localhost"
			every { score } returns RecommendedServerInfoScore.GREAT
			every { systemInfo } returns Result.success(info)
		}
		val discovery = mockk<DiscoveryService> {
			every { getAddressCandidates(any()) } returns listOf("http://localhost")
			coEvery { getRecommendedServers(any<Collection<String>>(), any()) } returns listOf(recommendation)
		}

		repository(discovery).addServer("localhost").toList().last().shouldBeInstanceOf<ConnectedState>()
	}

	test("a connection that breaks while searching is reported as unable to connect") {
		val discovery = mockk<DiscoveryService> {
			every { getAddressCandidates(any()) } throws ApiClientException("connection lost")
		}

		repository(discovery).addServer("localhost").toList().last().shouldBeInstanceOf<UnableToConnectState>()
	}
})
