package org.jellyfin.androidtv.auth

import org.jellyfin.androidtv.util.FakeSharedPreferences
import org.jellyfin.androidtv.preference.constant.UserSelectBehavior
import org.jellyfin.androidtv.preference.TelemetryPreferences
import org.jellyfin.androidtv.auth.repository.ServerUserRepositoryImpl
import android.content.Context
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.toList
import org.jellyfin.androidtv.auth.model.ApiClientErrorLoginState
import org.jellyfin.androidtv.auth.model.AuthenticationStoreUser
import org.jellyfin.androidtv.auth.model.AutomaticAuthenticateMethod
import org.jellyfin.androidtv.auth.model.CredentialAuthenticateMethod
import org.jellyfin.androidtv.auth.model.PrivateUser
import org.jellyfin.androidtv.auth.model.RequireSignInState
import org.jellyfin.androidtv.auth.model.Server
import org.jellyfin.androidtv.auth.repository.AuthenticationRepositoryImpl
import org.jellyfin.androidtv.auth.repository.SessionRepositoryImpl
import org.jellyfin.androidtv.auth.repository.SessionRepositoryState
import org.jellyfin.androidtv.auth.repository.destroySessionOf
import org.jellyfin.androidtv.auth.store.AuthenticationPreferences
import org.jellyfin.androidtv.auth.store.AuthenticationStore
import org.jellyfin.androidtv.preference.PreferencesRepository
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.androidtv.util.fakeJellyfin
import org.jellyfin.androidtv.util.sdk.isUsable
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.model.DeviceInfo
import java.util.UUID

class SessionRepositoryTests : FunSpec({
	val serverId = UUID.randomUUID()
	val userId = UUID.randomUUID()
	val device = DeviceInfo("test", "test")
	val server = mockk<Server>(relaxed = true) {
		every { id } returns serverId
		every { address } returns "http://localhost"
		every { versionSupported } returns true
	}
	val user = PrivateUser(userId, serverId, "user", "token", null, 0)
	val preferences = mockk<AuthenticationPreferences>(relaxed = true) {
		every { this@mockk[AuthenticationPreferences.alwaysAuthenticate] } returns false
	}
	val store = mockk<AuthenticationStore>(relaxed = true) {
		every { getServer(serverId) } returns mockk(relaxed = true) { every { address } returns "http://localhost" }
		every { getUser(serverId, userId) } returns AuthenticationStoreUser(name = "user", accessToken = "token")
	}
	val settings = mockk<PreferencesRepository>(relaxed = true)

	fun sessions(api: FakeApiClient) = SessionRepositoryImpl(
		preferences, store, api, settings, device, mockk(relaxed = true),
		mockk(relaxed = true) { io.mockk.coEvery { getServer(serverId, any()) } returns server }, mockk(relaxed = true),
	)

	fun authentication(api: FakeApiClient) =
		AuthenticationRepositoryImpl(fakeJellyfin(api), sessions(api), store, api, preferences, device)

	test("ending the session takes the login and the settings of the user with it") {
		val api = FakeApiClient(accessToken = "token")
		sessions(api).destroyCurrentSession()

		api.accessToken shouldBe null
		api.isUsable shouldBe false
		api.baseUrl shouldBe "http://localhost"
		verify { settings.clear() }
	}

	test("signing out an account only ends the session when it is the one in use") {
		val repository = sessions(FakeApiClient())
		repository.destroySessionOf(serverId, userId) shouldBe false
	}

	test("a stored login the server rejects asks for the password") {
		val api = FakeApiClient { throw InvalidStatusException(401) }
		authentication(api).authenticate(server, AutomaticAuthenticateMethod(user)).toList().last() shouldBe RequireSignInState
	}

	test("an unreachable server is not mistaken for a missing login") {
		val api = FakeApiClient()
		val last = authentication(api).authenticate(server, AutomaticAuthenticateMethod(user)).toList().last()
		(last is ApiClientErrorLoginState) shouldBe true
		api.accessToken shouldBe null
	}

	test("a wrong password is told apart from a server that does not answer") {
		val rejected = FakeApiClient { throw InvalidStatusException(401) }
		authentication(rejected).authenticate(server, CredentialAuthenticateMethod("user", "wrong")).toList().last() shouldBe RequireSignInState

		val last = authentication(FakeApiClient()).authenticate(server, CredentialAuthenticateMethod("user", "right")).toList().last()
		(last is ApiClientErrorLoginState) shouldBe true
	}

	test("a sign-in given up halfway leaves no login behind") {
		val asked = CompletableDeferred<Unit>()
		val api = FakeApiClient {
			asked.complete(Unit)
			awaitCancellation()
		}
		val repository = sessions(api)
		coroutineScope {
			val login = async { repository.switchCurrentSession(serverId, userId) }
			asked.await()
			api.accessToken shouldBe "token"
			login.cancelAndJoin()
		}
		api.accessToken shouldBe null
		repository.state.value shouldBe SessionRepositoryState.READY
	}

	test("switching reports a failed request instead of a refused login") {
		shouldThrow<ApiClientException> { sessions(FakeApiClient()).switchCurrentSession(serverId, userId) }
	}

	test("the same user id on another server is another account") {
		val api = FakeApiClient { """{"Id":"$userId","Name":"user","HasPassword":true,"HasConfiguredPassword":true,"HasConfiguredEasyPassword":false}""" }
		val otherId = UUID.randomUUID()
		every { store.getServer(otherId) } returns mockk(relaxed = true) { every { address } returns "http://other" }
		every { store.getUser(otherId, userId) } returns AuthenticationStoreUser(name = "user", accessToken = "other token")
		val repository = SessionRepositoryImpl(
			preferences, store, api, settings, device, mockk(relaxed = true),
			mockk(relaxed = true) { io.mockk.coEvery { getServer(any(), any()) } returns server }, mockk(relaxed = true),
		)

		repository.switchCurrentSession(serverId, userId) shouldBe true
		repository.switchCurrentSession(otherId, userId) shouldBe true
		repository.currentSession.value?.serverId shouldBe otherId
	}

	test("crash reports do not use the login of an ended session") {
		val telemetry = mockk<TelemetryPreferences>(relaxed = true)
		SessionRepositoryImpl(preferences, store, FakeApiClient(accessToken = "token"), settings, device, mockk(relaxed = true), mockk(relaxed = true), telemetry)
			.destroyCurrentSession()

		verify { telemetry[TelemetryPreferences.crashReportToken] = "" }
		verify { telemetry[TelemetryPreferences.crashReportUrl] = "" }
	}

	test("the automatic sign-in ends with the account it was set to") {
		val context = mockk<Context> { every { getSharedPreferences(any(), any()) } returns FakeSharedPreferences(mutableMapOf()) }
		val automatic = AuthenticationPreferences(context)
		automatic[AuthenticationPreferences.autoLoginUserBehavior] = UserSelectBehavior.SPECIFIC_USER
		automatic[AuthenticationPreferences.autoLoginServerId] = serverId.toString()
		automatic[AuthenticationPreferences.autoLoginUserId] = userId.toString()

		automatic.forgetAutoLogin(serverId, UUID.randomUUID())
		automatic[AuthenticationPreferences.autoLoginUserBehavior] shouldBe UserSelectBehavior.SPECIFIC_USER

		every { store.removeUser(serverId, userId) } returns true
		ServerUserRepositoryImpl(mockk(), store, automatic).deleteStoredUser(user) shouldBe true
		automatic[AuthenticationPreferences.autoLoginUserBehavior] shouldBe UserSelectBehavior.DISABLED
		automatic[AuthenticationPreferences.autoLoginUserId] shouldBe ""
	}
})
