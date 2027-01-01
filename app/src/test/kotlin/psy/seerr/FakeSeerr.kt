package org.jellyfin.androidtv.psy.seerr

import android.content.Context
import com.sun.net.httpserver.HttpServer
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.androidtv.util.FakeSharedPreferences
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

/** A Seerr on this computer: [answer] gets "METHOD /path?query" and returns the body, or null for an error. */
class FakeSeerr(private val answer: (String) -> String?) : AutoCloseable {
	val calls = CopyOnWriteArrayList<String>()
	private val server = HttpServer.create(InetSocketAddress("localhost", 0), 0).apply {
		createContext("/") { exchange ->
			val call = "${exchange.requestMethod} ${exchange.requestURI}"
			calls += call
			val body = answer(call)
			val bytes = body.orEmpty().toByteArray()
			exchange.sendResponseHeaders(if (body == null) 500 else 200, if (bytes.isEmpty()) -1 else bytes.size.toLong())
			exchange.responseBody.use { if (bytes.isNotEmpty()) it.write(bytes) }
		}
		start()
	}

	fun client(permissions: Int = 2): PsySeerrClient {
		val url = "http://localhost:${server.address.port}"
		val preferences = mockk<UserPreferences> {
			every { this@mockk[UserPreferences.seerrUrl] } returns url
			every { this@mockk[UserPreferences.seerrEnabled] } returns true
			every { this@mockk[UserPreferences.seerrApprove] } returns true
		}
		val session = FakeSharedPreferences(
			mutableMapOf("cookie" to "c", "server" to url, "account" to "server/user", "user" to "user", "permissions" to permissions, "user_id" to 1),
		)
		val context = mockk<Context> { every { getSharedPreferences(any(), any()) } returns session }
		return PsySeerrClient(context, preferences, FakeApiClient()) { "server/user" }
	}

	override fun close() = server.stop(0)
}
