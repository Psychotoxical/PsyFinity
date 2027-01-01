package org.jellyfin.androidtv.auth

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withTimeout
import org.jellyfin.androidtv.auth.model.AuthenticationStoreServer
import org.jellyfin.androidtv.auth.model.AuthenticationStoreUser
import org.jellyfin.androidtv.auth.repository.CredentialPromptRepository
import org.jellyfin.androidtv.auth.repository.PasswordCheck
import org.jellyfin.androidtv.auth.repository.Session
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.auth.store.AuthenticationPreferences
import org.jellyfin.androidtv.auth.store.AuthenticationStore
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.androidtv.util.FakeSharedPreferences
import org.jellyfin.androidtv.util.fakeJellyfin
import org.jellyfin.androidtv.util.sdk.forUser
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.exception.TimeoutException
import org.jellyfin.sdk.model.DeviceInfo
import org.jellyfin.sdk.model.api.AuthenticateUserByName
import java.util.UUID

class CredentialPromptTests : FunSpec({
	val serverId = UUID.randomUUID()
	val userId = UUID.randomUUID()
	val device = DeviceInfo("test", "test")

	/** The account as the server sends it, [administrator] is null when it leaves the rights out. */
	fun account(user: UUID = userId, administrator: Boolean? = true): String {
		val flags = listOf(
			"IsHidden", "IsDisabled", "EnableUserPreferenceAccess", "EnableRemoteControlOfOtherUsers", "EnableSharedDeviceControl",
			"EnableRemoteAccess", "EnableLiveTvManagement", "EnableLiveTvAccess", "EnableMediaPlayback", "EnableAudioPlaybackTranscoding",
			"EnableVideoPlaybackTranscoding", "EnablePlaybackRemuxing", "ForceRemoteSourceTranscoding", "EnableContentDeletion",
			"EnableContentDownloading", "EnableSyncTranscoding", "EnableMediaConversion", "EnableAllDevices", "EnableAllChannels",
			"EnableAllFolders", "EnablePublicSharing",
		).joinToString("") { "\"$it\":false," }
		val numbers = listOf("InvalidLoginAttemptCount", "LoginAttemptsBeforeLockout", "MaxActiveSessions", "RemoteClientBitrateLimit")
			.joinToString("") { "\"$it\":0," }
		val policy = administrator?.let {
			""","Policy":{"IsAdministrator":$it,$flags$numbers"AuthenticationProviderId":"a","PasswordResetProviderId":"b","SyncPlayAccess":"None"}"""
		}.orEmpty()
		return """{"Id":"$user","Name":"user","HasPassword":true,"HasConfiguredPassword":true,"HasConfiguredEasyPassword":false$policy}"""
	}

	fun signedIn(user: UUID = userId, administrator: Boolean? = true) = """{"User":${account(user, administrator)},"AccessToken":"check"}"""

	class Setup(session: Boolean = true, answer: suspend (path: String) -> String) {
		val api = FakeApiClient(answer = answer)
		val jellyfin = fakeJellyfin(api)
		val preferences = AuthenticationPreferences(mockk { every { getSharedPreferences(any(), any()) } returns FakeSharedPreferences() }).apply {
			this[AuthenticationPreferences.alwaysAuthenticate] = true
		}
		val sessions = mockk<SessionRepository> {
			every { currentSession } returns MutableStateFlow(if (session) Session(userId, serverId, "token") else null)
		}
		val store = mockk<AuthenticationStore> {
			every { getServer(serverId) } returns AuthenticationStoreServer(name = "server", address = "http://localhost")
			every { getUser(serverId, userId) } returns AuthenticationStoreUser(name = "user", accessToken = "token")
		}
		val repository = CredentialPromptRepository(jellyfin, sessions, store, preferences, device)
		val enabled get() = preferences[AuthenticationPreferences.alwaysAuthenticate]
	}

	test("the right password turns it off and ends the login of the check") {
		val setup = Setup { path -> if ("Logout" in path) "" else signedIn() }
		setup.repository.turnOff("right") shouldBe PasswordCheck.CONFIRMED
		setup.enabled shouldBe false

		val body = setup.api.requests.first().body as AuthenticateUserByName
		body.username shouldBe "user"
		body.pw shouldBe "right"
		setup.api.requests.map { it.path } shouldContain "/Sessions/Logout"
		setup.api.accessToken shouldBe "check"
	}

	test("the check does not use the device of the session, the server would end its login") {
		val setup = Setup { signedIn() }
		setup.repository.turnOff("right")
		val used = slot<DeviceInfo>()
		verify { setup.jellyfin.createApi(any(), any(), any(), capture(used), any()) }
		listOf(device, device.forUser("user"), device.forUser(userId)).forEach { used.captured.id shouldNotBe it.id }
	}

	test("a wrong password leaves it on") {
		val setup = Setup { throw InvalidStatusException(401) }
		setup.repository.turnOff("wrong") shouldBe PasswordCheck.REJECTED
		setup.enabled shouldBe true
	}

	test("the right password of an account that is no administrator leaves it on") {
		listOf(false, null).forEach { administrator ->
			val setup = Setup { path -> if ("Logout" in path) "" else signedIn(administrator = administrator) }
			setup.repository.turnOff("right") shouldBe PasswordCheck.NOT_ADMINISTRATOR
			setup.enabled shouldBe true
			setup.api.requests.map { it.path } shouldContain "/Sessions/Logout"
		}
	}

	test("the rights are asked from the server each time") {
		var administrator: Boolean? = true
		val setup = Setup { account(administrator = administrator) }
		setup.repository.isAdministrator() shouldBe true
		administrator = false
		setup.repository.isAdministrator() shouldBe false
		administrator = null
		setup.repository.isAdministrator() shouldBe false
		setup.api.requests.map { it.path } shouldBe List(3) { "/Users/Me" }
		setup.enabled shouldBe true
	}

	test("the rights are unknown when the server does not answer or nobody is signed in") {
		Setup { throw TimeoutException("timeout") }.repository.isAdministrator() shouldBe null
		Setup(session = false) { account() }.repository.isAdministrator() shouldBe null
	}

	test("a server that does not answer, fails or refuses leaves it on") {
		listOf(ApiClientException("unreachable"), TimeoutException("timeout"), InvalidStatusException(500), InvalidStatusException(403)).forEach { error ->
			val setup = Setup { throw error }
			setup.repository.turnOff("right") shouldBe PasswordCheck.FAILED
			setup.enabled shouldBe true
		}
	}

	test("the password of another account or no session leaves it on") {
		val other = Setup { signedIn(UUID.randomUUID()) }
		other.repository.turnOff("right") shouldBe PasswordCheck.REJECTED
		other.enabled shouldBe true

		val none = Setup(session = false) { signedIn() }
		none.repository.turnOff("right") shouldBe PasswordCheck.FAILED
		none.enabled shouldBe true
	}

	test("cancelling leaves it on, also when the password was already confirmed") {
		val asked = CompletableDeferred<Unit>()
		val waiting = Setup {
			asked.complete(Unit)
			awaitCancellation()
		}
		coroutineScope {
			val check = async { waiting.repository.turnOff("right") }
			withTimeout(5_000) { asked.await() }
			check.cancelAndJoin()
		}
		waiting.enabled shouldBe true

		val confirmed = CompletableDeferred<Unit>()
		val cancelled = CompletableDeferred<Unit>()
		val late = Setup { path ->
			if ("Logout" in path) {
				confirmed.complete(Unit)
				cancelled.await()
			}
			signedIn()
		}
		coroutineScope {
			val check = async { late.repository.turnOff("right") }
			withTimeout(5_000) { confirmed.await() }
			check.cancel()
			cancelled.complete(Unit)
			check.join()
		}
		late.enabled shouldBe true
	}

	test("a login of the check that cannot be ended does not matter") {
		val setup = Setup { path -> if ("Logout" in path) throw ApiClientException("gone") else signedIn() }
		setup.repository.turnOff("right") shouldBe PasswordCheck.CONFIRMED
		setup.enabled shouldBe false
	}
})
