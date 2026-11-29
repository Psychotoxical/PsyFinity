package org.jellyfin.androidtv.psy.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The newest release on GitHub: its version, release text and the fixed-name APK (PsyFinity.apk). */
data class PsyRelease(val version: String, val notes: String, val apkUrl: String, val apkSize: Long)

const val PSY_APK_NAME = "PsyFinity.apk"

private fun parts(version: String): List<Int> =
	version.removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

/** Development builds (version "0.0.0-dev.1" without a release tag) never look for updates. */
fun updatesEnabled(current: String): Boolean = !current.contains("-dev")

/** True when [latest] (a tag like "v1.1.0") is a higher version than the installed [current]. */
fun isNewer(latest: String, current: String): Boolean {
	if (!updatesEnabled(current)) return false
	val a = parts(latest)
	val b = parts(current)
	for (i in 0 until maxOf(a.size, b.size)) {
		val x = a.getOrElse(i) { 0 }
		val y = b.getOrElse(i) { 0 }
		if (x != y) return x > y
	}
	return false
}

@Serializable
private data class GithubAsset(val name: String, val size: Long = 0, @SerialName("browser_download_url") val url: String)

@Serializable
private data class GithubRelease(@SerialName("tag_name") val tag: String, val body: String? = null, val assets: List<GithubAsset> = emptyList())

private val json = Json { ignoreUnknownKeys = true }

/** The release from the GitHub API answer of releases/latest; null without PsyFinity.apk. */
fun parseRelease(text: String): PsyRelease? {
	val release = json.decodeFromString<GithubRelease>(text)
	val apk = release.assets.firstOrNull { it.name == PSY_APK_NAME } ?: return null
	return PsyRelease(release.tag.removePrefix("v"), release.body.orEmpty(), apk.url, apk.size)
}

/** The bullet points of the release text, without headings and the download table. */
fun releaseSummary(notes: String): List<String> = notes.lineSequence()
	.map { it.trim() }
	.takeWhile { !it.equals("## Download", ignoreCase = true) }
	.filter { it.startsWith("- ") }
	.map { it.removePrefix("- ") }
	.toList()
