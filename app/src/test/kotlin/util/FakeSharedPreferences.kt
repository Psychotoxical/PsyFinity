package org.jellyfin.androidtv.util

import android.content.SharedPreferences

/** Keeps the values in memory. */
class FakeSharedPreferences(private val values: MutableMap<String, Any?> = mutableMapOf()) : SharedPreferences {
	override fun getAll(): Map<String, *> = values
	override fun getString(key: String, default: String?) = values[key] as String? ?: default
	@Suppress("UNCHECKED_CAST")
	override fun getStringSet(key: String, default: Set<String>?) = values[key] as Set<String>? ?: default
	override fun getInt(key: String, default: Int) = values[key] as Int? ?: default
	override fun getLong(key: String, default: Long) = values[key] as Long? ?: default
	override fun getFloat(key: String, default: Float) = values[key] as Float? ?: default
	override fun getBoolean(key: String, default: Boolean) = values[key] as Boolean? ?: default
	override fun contains(key: String) = key in values
	override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
	override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

	override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
		private fun put(key: String, value: Any?) = apply { values[key] = value }
		override fun putString(key: String, value: String?) = put(key, value)
		override fun putStringSet(key: String, value: Set<String>?) = put(key, value)
		override fun putInt(key: String, value: Int) = put(key, value)
		override fun putLong(key: String, value: Long) = put(key, value)
		override fun putFloat(key: String, value: Float) = put(key, value)
		override fun putBoolean(key: String, value: Boolean) = put(key, value)
		override fun remove(key: String) = apply { values.remove(key) }
		override fun clear() = apply { values.clear() }
		override fun commit() = true
		override fun apply() = Unit
	}
}
