package org.jellyfin.androidtv.psy.seerr

import android.content.Context
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.androidtv.util.FakeSharedPreferences

class PsySeerrAccountTests : FunSpec({
	var account: String? = "server/parent"
	var enabled = true
	val preferences = mockk<UserPreferences> {
		every { this@mockk[UserPreferences.seerrUrl] } returns "http://localhost:5055"
		every { this@mockk[UserPreferences.seerrEnabled] } answers { enabled }
		every { this@mockk[UserPreferences.seerrEnabled] = any() } answers { enabled = secondArg() }
	}

	fun client(): PsySeerrClient {
		val session = FakeSharedPreferences(
			mutableMapOf(
				"cookie" to "c", "server" to seerrBaseUrl("http://localhost:5055"), "account" to "server/parent",
				"user" to "parent", "permissions" to 2, "user_id" to 1,
			),
		)
		val context = mockk<Context> { every { getSharedPreferences(any(), any()) } returns session }
		return PsySeerrClient(context, preferences, FakeApiClient()) { account }
	}

	test("the Seerr session only works for the Jellyfin account that opened it") {
		val client = client()
		client.signedIn shouldBe true
		client.manager shouldBe true

		account = "server/child"
		client.signedIn shouldBe false
		client.userId shouldBe null
		client.manager shouldBe false

		account = null
		client.signedIn shouldBe false
		account = "server/parent"
	}

	test("disconnecting lasts: wishes are off, so nothing signs in again") {
		val client = client()
		client.enabled shouldBe true
		client.disconnect()
		client.signedIn shouldBe false
		client.enabled shouldBe false
	}
})
