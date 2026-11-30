package org.jellyfin.androidtv.psy.seerr

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

class PsySeerrQualityTests : FunSpec({
	test("profiles may be picked by admins, request managers and users with advanced requests, as in Seerr") {
		canRequestAdvanced(2) shouldBe true
		canRequestAdvanced(16) shouldBe true
		canRequestAdvanced(8192 or 32) shouldBe true
		canRequestAdvanced(32) shouldBe false
	}

	test("4K may be wished by admins and users with the 4K right for that kind") {
		canRequest4k(2, isTv = false) shouldBe true
		canRequest4k(1024, isTv = true) shouldBe true
		canRequest4k(2048, isTv = false) shouldBe true
		canRequest4k(2048, isTv = true) shouldBe false
		canRequest4k(4096, isTv = true) shouldBe true
		canRequest4k(32, isTv = false) shouldBe false
	}

	test("the default server of the kind is used, else the first one") {
		val servers = listOf(
			SeerrService(id = 0, name = "HD", is4k = false),
			SeerrService(id = 1, name = "HD main", is4k = false, isDefault = true),
			SeerrService(id = 2, name = "UHD", is4k = true),
		)
		pickServer(servers, is4k = false)?.id shouldBe 1
		pickServer(servers, is4k = true)?.id shouldBe 2
		pickServer(servers.take(2), is4k = true) shouldBe null
		pickServer(emptyList(), is4k = false) shouldBe null
	}

	test("server answers with profiles are read") {
		val details = parseServiceDetails(
			"""{"server":{"id":1,"name":"Radarr","is4k":false,"isDefault":true,"activeDirectory":"/movies","activeProfileId":4,"activeTags":[]},
			"profiles":[{"id":4,"name":"HD-1080p"},{"id":5,"name":"HD-720p"}],"rootFolders":[],"tags":[]}""",
		)
		details.server.activeProfileId shouldBe 4
		details.server.activeDirectory shouldBe "/movies"
		details.profiles.map { it.name } shouldBe listOf("HD-1080p", "HD-720p")
	}

	test("a plain wish sends no quality, so Seerr uses its defaults") {
		val body = json(requestBody("movie", 603, seasons = null, quality = PsyWishQuality()))
		body.keys shouldBe setOf("mediaType", "mediaId")
	}

	test("a wish with quality sends 4K, server, profile and folder") {
		val body = json(requestBody("tv", 1399, seasons = listOf(1, 2), quality = PsyWishQuality(is4k = true, serverId = 2, profileId = 7, rootFolder = "/tv4k")))
		body["is4k"].toString() shouldBe "true"
		body["serverId"].toString() shouldBe "2"
		body["profileId"].toString() shouldBe "7"
		body["rootFolder"].toString() shouldBe "\"/tv4k\""
		body["seasons"].toString() shouldBe "[1,2]"
	}

	test("a 4K wish shows the 4K state of the title, a normal one the normal state") {
		val raw = """{"results":[
			{"id":1,"status":2,"type":"movie","is4k":true,"media":{"tmdbId":603,"mediaType":"movie","status":5,"status4k":3}},
			{"id":2,"status":2,"type":"movie","is4k":false,"media":{"tmdbId":604,"mediaType":"movie","status":5,"status4k":1}}
		]}"""
		val wishes = parseRequests(raw)
		wishes[0].is4k shouldBe true
		wishes[0].state shouldBe PsyWishState.APPROVED
		wishes[1].is4k shouldBe false
		wishes[1].state shouldBe PsyWishState.AVAILABLE
	}

	test("Seerr says whether 4K servers exist") {
		val settings = parsePublicSettings("""{"initialized":true,"movie4kEnabled":true,"series4kEnabled":false}""")
		settings.movie4kEnabled shouldBe true
		settings.series4kEnabled shouldBe false
	}

	test("the picked variant becomes the wish: with profiles server, profile and folder, without only 4K") {
		val server = SeerrService(id = 2, is4k = true, activeDirectory = "/uhd", activeProfileId = 7)
		qualityFor(PsyQualityVariant(true, server, listOf(SeerrProfile(7, "UHD"), SeerrProfile(8, "Remux"))), profileId = 8) shouldBe
			PsyWishQuality(is4k = true, serverId = 2, profileId = 8, rootFolder = "/uhd")
		qualityFor(PsyQualityVariant(true, server, emptyList()), profileId = null) shouldBe PsyWishQuality(is4k = true)
		qualityFor(PsyQualityVariant(false, null, emptyList()), profileId = null) shouldBe PsyWishQuality()
	}

	test("the profile Seerr uses by default is picked first") {
		val server = SeerrService(id = 1, activeProfileId = 5)
		defaultProfile(PsyQualityVariant(false, server, listOf(SeerrProfile(4, "a"), SeerrProfile(5, "b")))) shouldBe 5
		defaultProfile(PsyQualityVariant(false, SeerrService(id = 1, activeProfileId = 9), listOf(SeerrProfile(4, "a")))) shouldBe 4
		defaultProfile(PsyQualityVariant(false, null, emptyList())) shouldBe null
	}
})
