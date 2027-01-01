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
import java.io.File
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

	/** Renaming does not replace a file on Windows, so it makes room for the next one. */
	fun File.makeRoom() = resolve("authentication_store.json").delete()

	fun store(folder: File = tempdir()): AuthenticationStore {
		return AuthenticationStore(mockk { every { filesDir } returns folder }).apply {
			putServer(serverId, AuthenticationStoreServer(name = "Old name", address = "http://localhost"))
			putUser(serverId, userId, AuthenticationStoreUser(name = "user", accessToken = "token"))
		}
	}

	test("a server refresh keeps an account removed meanwhile removed") {
		val folder = tempdir()
		val store = store(folder)
		val api = FakeApiClient { path ->
			folder.makeRoom()
			store.removeUser(serverId, userId)
			if ("Branding" in path) "{}" else info
		}
		ServerRepositoryImpl(fakeJellyfin(api), store).getServer(serverId)

		store.getServer(serverId)?.name shouldBe "New name"
		store.getUser(serverId, userId) shouldBe null
	}

	test("a server refresh does not bring a removed server back") {
		val folder = tempdir()
		val store = store(folder)
		val api = FakeApiClient { path ->
			folder.makeRoom()
			store.removeServer(serverId)
			if ("Branding" in path) "{}" else info
		}
		ServerRepositoryImpl(fakeJellyfin(api), store).getServer(serverId)

		store.getServer(serverId) shouldBe null
	}

	test("an account stays in the list when its removal could not be written") {
		val folder = tempdir()
		val store = store(folder)
		// In the way of the file that is written first
		val obstacle = folder.resolve("authentication_store.json.new").apply { mkdir() }
		store.signOut(serverId, userId) shouldBe false
		store.getUser(serverId, userId)?.accessToken shouldBe "token"
		store.removeUser(serverId, userId) shouldBe false
		store.getUser(serverId, userId)?.name shouldBe "user"
		store.removeServer(serverId) shouldBe false
		store.getServer(serverId)?.name shouldBe "Old name"
		obstacle.delete()

		folder.makeRoom()
		store.signOut(serverId, userId) shouldBe true
		store.getUser(serverId, userId)?.accessToken shouldBe null
		folder.makeRoom()
		store.removeUser(serverId, userId) shouldBe true
		store.getUser(serverId, userId) shouldBe null
	}

	test("a refreshed server is shown with its new details") {
		val store = store()
		val repository = ServerRepositoryImpl(fakeJellyfin(FakeApiClient { path -> if ("Branding" in path) "{}" else info }), store)
		repository.loadStoredServers()
		val before = repository.storedServers.value.single()

		repository.updateServer(before) shouldBe true
		repository.storedServers.value.single().name shouldBe "New name"
		(repository.storedServers.value.single() == before) shouldBe false
	}
})
