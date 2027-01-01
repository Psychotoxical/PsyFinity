package org.jellyfin.androidtv.preference

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.ui.settings.compat.saveOrDiscard
import org.jellyfin.androidtv.util.FakeApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.model.api.DisplayPreferencesDto

class DisplayPreferencesStoreTests : FunSpec({
	var online = true
	fun answer(values: String) = """{"RememberIndexing":false,"PrimaryImageHeight":0,"PrimaryImageWidth":0,"CustomPrefs":{$values},
		"ScrollDirection":"Horizontal","ShowBackdrop":true,"RememberSorting":false,"SortOrder":"Ascending","ShowSidebar":false}"""

	fun api(values: () -> String) = FakeApiClient {
		if (!online) throw ApiClientException("server unreachable")
		answer(values())
	}

	fun FakeApiClient.saved() = requests.mapNotNull { it.body as? DisplayPreferencesDto }

	beforeTest { online = true }

	val length = UserSettingPreferences.skipForwardLength

	test("the settings of the previous user are gone when those of the next one cannot be loaded") {
		val api = api { "\"${length.key}\":\"77000\"" }
		val settings = UserSettingPreferences(api)
		val repository = PreferencesRepository(api, LiveTvPreferences(api), settings)
		repository.onSessionChanged()
		settings[length] shouldBe 77_000

		online = false
		repository.onSessionChanged()
		settings[length] shouldBe length.defaultValue
	}

	test("a change after a failed load keeps the other values of the server") {
		val api = api { "\"other\":\"kept\"" }
		val settings = UserSettingPreferences(api)
		online = false
		settings.update() shouldBe false
		settings.shouldUpdate shouldBe true

		online = true
		settings[length] = 5_000
		settings.commit() shouldBe true
		api.saved().single().customPrefs shouldBe mapOf("other" to "kept", length.key to "5000")
		api.saved().single().showBackdrop shouldBe true
	}

	test("a change the server did not take is undone") {
		val api = api { "\"${length.key}\":\"77000\"" }
		val settings = UserSettingPreferences(api)
		settings.update()

		online = false
		settings[length] = 5_000
		saveOrDiscard(settings) shouldBe false
		settings[length] shouldBe 77_000
	}
})
