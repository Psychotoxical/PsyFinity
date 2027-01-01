package org.jellyfin.androidtv.integration

import android.content.pm.ApplicationInfo
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.integration.provider.isOwnImage
import org.jellyfin.androidtv.integration.provider.isSystemCaller

class ProviderAccessTests : FunSpec({
	test("the search is answered for the system and the app itself, not for other apps") {
		isSystemCaller(uid = 10_100, ownUid = 10_100, flags = listOf(0)) shouldBe true
		isSystemCaller(uid = 1_000, ownUid = 10_100, flags = emptyList()) shouldBe true
		isSystemCaller(uid = 10_050, ownUid = 10_100, flags = listOf(ApplicationInfo.FLAG_SYSTEM)) shouldBe true
		isSystemCaller(uid = 10_050, ownUid = 10_100, flags = listOf(ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) shouldBe true
		isSystemCaller(uid = 10_200, ownUid = 10_100, flags = listOf(0)) shouldBe false
		isSystemCaller(uid = 10_200, ownUid = 10_100, flags = emptyList()) shouldBe false
	}

	val servers = listOf("https://media.example.org/jellyfin", "http://10.0.0.2:8096")
	fun own(source: String) = isOwnImage(source, servers, "app.test")

	test("images of a known server and the app's own artwork are loaded") {
		own("https://media.example.org/jellyfin/Items/1/Images/Primary?tag=a") shouldBe true
		own("https://media.example.org:443/jellyfin/Items/1/Images/Backdrop/0") shouldBe true
		own("http://10.0.0.2:8096/Items/1/Images/Primary") shouldBe true
		own("android.resource://app.test/drawable/tile") shouldBe true
	}

	test("other addresses are not loaded") {
		own("https://other.example.org/Items/1/Images/Primary") shouldBe false
		own("http://media.example.org/jellyfin/Items/1/Images/Primary") shouldBe false
		own("http://10.0.0.2:9000/Items/1/Images/Primary") shouldBe false
		own("http://10.0.0.2:8096/System/Info") shouldBe false
		own("http://10.0.0.2:8096/Items/1/Images/../../../System/Info") shouldBe false
		own("http://10.0.0.2:8096/Items/1/Images/%2e%2e/Info") shouldBe false
		own("https://media.example.org/Items/1/Images/Primary") shouldBe false
		own("http://10.0.0.2:8096@other.example.org/Items/1/Images/Primary") shouldBe false
		own("android.resource://other.app/drawable/tile") shouldBe false
		own("not an address") shouldBe false
	}
})
