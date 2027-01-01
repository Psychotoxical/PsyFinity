package org.jellyfin.androidtv.auth

import android.util.Log
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.jellyfin.androidtv.auth.model.AuthenticationStoreServer
import org.jellyfin.androidtv.auth.model.AuthenticationStoreUser
import org.jellyfin.androidtv.auth.repository.ServerRepositoryImpl
import org.jellyfin.androidtv.auth.store.AuthenticationStore
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.androidtv.util.fakeJellyfin
import java.util.UUID

class AuthenticationStoreTests : FunSpec({
	// AtomicFile logs when the file system does not replace files by renaming (Windows)
	beforeSpec {
		mockkStatic(Log::class)
		every { Log.e(any(), any()) } returns 0
		every { Log.e(any(), any(), any()) } returns 0
	}
	afterSpec { unmockkStatic(Log::class) }

	val serverId = UUID.randomUUID()
	val userId = UUID.randomUUID()
	val info = """{"ServerName":"New name","Version":"12.0.0","Id":"$serverId","StartupWizardCompleted":true}"""

	fun store(): AuthenticationStore {
		val folder = tempdir()
		return AuthenticationStore(mockk { every { filesDir } returns folder }).apply {
			putServer(serverId, AuthenticationStoreServer(name = "Old name", address = "http://localhost"))
			putUser(serverId, userId, AuthenticationStoreUser(name = "user", accessToken = "token"))
		}
	}

	test("a server refresh keeps an account removed meanwhile removed") {
		val store = store()
		val api = FakeApiClient { path ->
			store.removeUser(serverId, userId)
			if ("Branding" in path) "{}" else info
		}
		ServerRepositoryImpl(fakeJellyfin(api), store).getServer(serverId)

		store.getServer(serverId)?.name shouldBe "New name"
		store.getUser(serverId, userId) shouldBe null
	}

	test("a server refresh does not bring a removed server back") {
		val store = store()
		val api = FakeApiClient { path ->
			store.removeServer(serverId)
			if ("Branding" in path) "{}" else info
		}
		ServerRepositoryImpl(fakeJellyfin(api), store).getServer(serverId)

		store.getServer(serverId) shouldBe null
	}
})
