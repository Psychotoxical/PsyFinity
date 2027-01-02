package org.jellyfin.androidtv.psy.player

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.HttpMethod
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import timber.log.Timber
import java.util.UUID

/** An actor of the running scene; [id] is the person on the server, if it knows them. */
data class PsySceneActor(val id: UUID?, val name: String, val role: String?)

/** Who is on screen, and when, as the X-Ray server plugin (jellyfin-xray) answers it. Times are in seconds. */
@Serializable
data class PsySceneTimeline(
	@SerialName("People") val people: List<Person> = emptyList(),
	@SerialName("Scenes") val scenes: List<Scene> = emptyList(),
) {
	@Serializable
	data class Person(
		@SerialName("Id") val id: String? = null,
		@SerialName("Name") val name: String,
		@SerialName("Role") val role: String? = null,
	)

	/** [people] are positions in the list of all people, leading roles first. */
	@Serializable
	data class Scene(
		@SerialName("Start") val start: Double,
		@SerialName("End") val end: Double,
		@SerialName("People") val people: List<Int> = emptyList(),
	)

	/** The actors of the scene at [positionMs]; empty where nobody was recognised. */
	fun actorsAt(positionMs: Long): List<PsySceneActor> {
		val seconds = positionMs / 1000.0
		val scene = scenes.firstOrNull { seconds >= it.start && seconds < it.end } ?: return emptyList()
		return scene.people
			.mapNotNull(people::getOrNull)
			.map { PsySceneActor(it.id?.toUUIDOrNull(), it.name, it.role?.takeIf(String::isNotBlank)) }
	}

	companion object {
		private val json = Json { ignoreUnknownKeys = true }

		fun parse(text: String): PsySceneTimeline = json.decodeFromString(serializer(), text)
	}
}

/** The timeline of the playing file, loaded once per file. */
class PsySceneCast {
	private var sourceId: UUID? = null
	private var timeline: PsySceneTimeline? = null

	/** The timeline for the file with this id, null when there is none or it belongs to another file. */
	fun timelineOf(sourceId: String?): PsySceneTimeline? = timeline?.takeIf { this.sourceId == sourceId?.toUUIDOrNull() }

	/**
	 * Asks the server unless the answer for this file is known. Without the plugin, or for a file it has not
	 * analysed, the server answers 404 and there is simply no timeline. Other failures are asked again next time.
	 */
	suspend fun load(api: ApiClient, sourceId: String?) {
		val id = sourceId?.toUUIDOrNull() ?: return
		if (this.sourceId == id) return
		val loaded = try {
			val response = api.request(HttpMethod.GET, "/XRay/Items/{itemId}", mapOf("itemId" to id))
			PsySceneTimeline.parse(response.body.decodeToString()).takeIf { it.scenes.isNotEmpty() }
		} catch (err: CancellationException) {
			throw err
		} catch (err: InvalidStatusException) {
			if (err.status != 404) {
				Timber.w(err, "Scene cast not loaded")
				return
			}
			null
		} catch (err: Exception) {
			Timber.w(err, "Scene cast not loaded")
			return
		}
		timeline = loaded
		this.sourceId = id
	}
}
