package org.jellyfin.androidtv.preference.store

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.preference.Preference
import org.jellyfin.preference.PreferenceEnum
import org.jellyfin.preference.migration.MigrationContext
import org.jellyfin.preference.store.AsyncPreferenceStore
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.extensions.displayPreferencesApi
import org.jellyfin.sdk.model.api.DisplayPreferencesDto
import timber.log.Timber

@Suppress("TooManyFunctions")
abstract class DisplayPreferencesStore(
	protected var displayPreferencesId: String,
	protected var app: String = "jellyfin-androidtv",
	private val api: ApiClient,
) : AsyncPreferenceStore<Unit, Unit>() {
	/** As last read from or written to the server, null until then. */
	private var displayPreferencesDto: DisplayPreferencesDto? = null

	/** Local changes the server does not have yet; null removes the value. */
	private val changes = mutableMapOf<String, String?>()

	override val shouldUpdate: Boolean
		get() = displayPreferencesDto == null

	private fun value(key: String): String? =
		if (key in changes) changes[key] else displayPreferencesDto?.customPrefs?.get(key)

	/**
	 * Save the local changes on top of the values of the server. Without those values (the last [update] failed) they
	 * are read first, so the defaults shown meanwhile never replace them.
	 */
	override suspend fun commit(): Boolean {
		try {
			val stored = displayPreferencesDto ?: load()
			val saved = changes.toMap()
			val updated = stored.copy(
				customPrefs = (stored.customPrefs + saved).filterKeys { key -> key !in saved || saved[key] != null }
			)
			api.displayPreferencesApi.updateDisplayPreferences(
				displayPreferencesId = displayPreferencesId,
				client = app,
				data = updated,
			)
			displayPreferencesDto = updated
			for ((key, value) in saved) if (changes[key] == value) changes.remove(key)
		} catch (err: ApiClientException) {
			Timber.e(err, "Unable to save displaypreferences. (displayPreferencesId=$displayPreferencesId, app=$app)")
			return false
		}

		return true
	}

	/** Forget local changes the server does not have. */
	fun discardChanges() = changes.clear()

	/**
	 * Clear local copy of display preferences and require an update for new modifications.
	 */
	fun clearCache() {
		displayPreferencesDto = null
		changes.clear()
	}

	private suspend fun load(): DisplayPreferencesDto = withContext(Dispatchers.IO) {
		api.displayPreferencesApi.getDisplayPreferences(
			displayPreferencesId = displayPreferencesId,
			client = app
		).content
	}

	override suspend fun update(): Boolean {
		try {
			displayPreferencesDto = load()
			changes.clear()

			return true
		} catch (err: ApiClientException) {
			Timber.e(err, "Unable to retrieve displaypreferences. (displayPreferencesId=$displayPreferencesId, app=$app)")

			return false
		}
	}

	override fun getInt(key: String, defaultValue: Int) =
		value(key)?.toIntOrNull() ?: defaultValue

	override fun getLong(key: String, defaultValue: Long) =
		value(key)?.toLongOrNull() ?: defaultValue

	override fun getFloat(key: String, defaultValue: Float) =
		value(key)?.toFloatOrNull() ?: defaultValue

	override fun getBool(key: String, defaultValue: Boolean) =
		value(key)?.toBooleanStrictOrNull() ?: defaultValue

	override fun getString(key: String, defaultValue: String) =
		value(key) ?: defaultValue

	override fun setInt(key: String, value: Int) {
		changes[key] = value.toString()
	}

	override fun setLong(key: String, value: Long) {
		changes[key] = value.toString()
	}

	override fun setFloat(key: String, value: Float) {
		changes[key] = value.toString()
	}

	override fun setBool(key: String, value: Boolean) {
		changes[key] = value.toString()
	}

	override fun setString(key: String, value: String) {
		changes[key] = value
	}

	override fun <T : Any> delete(preference: Preference<T>) {
		changes[preference.key] = null
	}

	override fun <T : Enum<T>> getEnum(preference: Preference<T>): T {
		val stringValue = value(preference.key)
		return if (stringValue.isNullOrBlank()) preference.defaultValue
		else preference.type.java.enumConstants?.find {
			(it is PreferenceEnum && it.serializedName == stringValue) || it.name == stringValue
		} ?: preference.defaultValue
	}

	override fun <V : Enum<V>> setEnum(preference: Preference<*>, value: Enum<V>) =
		setString(
			preference.key, when (value) {
				is PreferenceEnum -> value.serializedName ?: value.name
				else -> value.name
			}
		)

	override fun runMigrations(body: MigrationContext<Unit, Unit>.() -> Unit) {
		TODO("The DisplayPreferencesStore does not support migrations")
	}
}
