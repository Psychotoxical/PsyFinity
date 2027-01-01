package org.jellyfin.androidtv.util

import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.JellyfinOptions
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo

/** A [Jellyfin] whose API clients are all [api]. */
fun fakeJellyfin(api: ApiClient): Jellyfin {
	val options = JellyfinOptions(
		context = mockk(relaxed = true),
		clientInfo = ClientInfo("test", "1"),
		deviceInfo = DeviceInfo("test", "test"),
		apiClientFactory = mockk(),
		socketConnectionFactory = mockk(),
		minimumServerVersion = Jellyfin.minimumVersion,
	)
	return spyk(Jellyfin(options)) { every { createApi(any(), any(), any(), any(), any()) } returns api }
}
