package org.jellyfin.androidtv.ui.startup

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jellyfin.androidtv.auth.model.AuthenticatedState
import org.jellyfin.androidtv.auth.model.PrivateUser
import org.jellyfin.androidtv.auth.model.PublicUser
import org.jellyfin.androidtv.auth.model.Server
import org.jellyfin.androidtv.auth.repository.AuthenticationRepository
import org.jellyfin.androidtv.auth.repository.ServerRepository
import org.jellyfin.androidtv.auth.repository.ServerUserRepository
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.androidtv.util.fakeJellyfin
import org.jellyfin.sdk.model.DeviceInfo
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class LoginCancellationTests : FunSpec({
	val scheduler = TestCoroutineScheduler()
	beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher(scheduler)) }
	afterTest { Dispatchers.resetMain() }

	fun server() = mockk<Server>(relaxed = true) {
		every { id } returns UUID.randomUUID()
		every { address } returns "http://localhost"
	}

	fun viewModel(api: FakeApiClient, authentication: AuthenticationRepository): UserLoginViewModel {
		val server = server()
		val servers = mockk<ServerRepository> { every { storedServers } returns MutableStateFlow(listOf(server)) }
		return UserLoginViewModel(fakeJellyfin(api), servers, authentication, DeviceInfo("test", "test")).apply { setServer(server.id) }
	}

	test("a password sign-in given up before the answer signs nobody in") {
		val answer = CompletableDeferred<Unit>()
		var finished = false
		val viewModel = viewModel(FakeApiClient(), mockk {
			every { authenticate(any(), any()) } returns flow {
				answer.await()
				finished = true
				emit(AuthenticatedState)
			}
		})
		viewModel.login("user", "password")
		viewModel.clearLoginState()
		answer.complete(Unit)

		finished shouldBe false
		viewModel.loginState.value shouldBe null
	}

	test("a Quick Connect code is no longer asked for after changing to the password") {
		val api = FakeApiClient {
			"""{"Authenticated":false,"Secret":"s","Code":"123456","DeviceId":"d","DeviceName":"n","AppName":"a","AppVersion":"1","DateAdded":"2027-01-01T00:00:00Z"}"""
		}
		val viewModel = viewModel(api, mockk())
		viewModel.initiateQuickconnect()
		api.requests.size shouldBe 1

		viewModel.cancelQuickConnect()
		repeat(3) {
			scheduler.advanceTimeBy(6_000)
			delay(100)
		}
		api.requests.size shouldBe 1
	}

	test("a slow server does not replace the users of the server chosen after it") {
		val slow = server()
		val chosen = server()
		val answer = CompletableDeferred<Unit>()
		val stranger = PublicUser(UUID.randomUUID(), slow.id, "stranger", null, null)
		val known = PublicUser(UUID.randomUUID(), chosen.id, "known", null, null)
		val users = mockk<ServerUserRepository> {
			every { getStoredServerUsers(any()) } returns emptyList<PrivateUser>()
			coEvery { getPublicServerUsers(slow) } coAnswers {
				answer.await()
				listOf(stranger)
			}
			coEvery { getPublicServerUsers(chosen) } returns listOf(known)
		}
		val viewModel = StartupViewModel(mockk(relaxed = true), users, mockk(), mockk(relaxed = true))
		viewModel.loadUsers(slow)
		viewModel.loadUsers(chosen)
		answer.complete(Unit)

		viewModel.users.value shouldContainExactly listOf(known)
	}
})
