package org.jellyfin.androidtv.auth

import org.jellyfin.sdk.model.api.ServerDiscoveryInfo
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.emptyFlow
import io.kotest.matchers.shouldBe
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import org.jellyfin.androidtv.auth.model.ConnectedState
import org.jellyfin.androidtv.auth.model.UnableToConnectState
import org.jellyfin.androidtv.auth.repository.ServerRepositoryImpl
import org.jellyfin.androidtv.auth.store.AuthenticationStore
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.androidtv.util.fakeJellyfin
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.discovery.DiscoveryService
import org.jellyfin.sdk.discovery.RecommendedServerInfo
import org.jellyfin.sdk.discovery.RecommendedServerInfoScore
import org.jellyfin.sdk.model.api.PublicSystemInfo
import java.util.UUID

class ServerRepositoryTests : FunSpec({
	fun repository(discovery: DiscoveryService): ServerRepositoryImpl {
		val jellyfin = fakeJellyfin(FakeApiClient())
		every { jellyfin.discovery } returns discovery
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

	test("a search without an answer empties the list of the last one") {
		val found = ServerDiscoveryInfo(address = "http://localhost", id = UUID.randomUUID().toString(), name = "Server", endpointAddress = null)
		val discovery = mockk<DiscoveryService> { every { discoverLocalServers(any(), any()) } returnsMany listOf(flowOf(found), emptyFlow()) }
		val repository = repository(discovery)

		repository.loadDiscoveryServers()
		repository.discoveredServers.value.size shouldBe 1
		repository.loadDiscoveryServers()
		repository.discoveredServers.value shouldBe emptyList()
	}
})
