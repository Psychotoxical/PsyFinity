package org.jellyfin.androidtv.psy.library

import android.content.Context
import java.text.Normalizer
import kotlin.math.sqrt

/**
 * Studio logos from Kodi's "Studio Icons - White" (Team Kodi, CC BY-SA 3.0), in assets/studios as <key>.webp.
 * The key is the studio name in lower case without accents and punctuation ("Warner Bros. Pictures" → warnerbrospictures).
 */
fun studioKey(name: String): String =
	Normalizer.normalize(name, Normalizer.Form.NFD).lowercase().filter { it in 'a'..'z' || it in '0'..'9' }

private val endings = listOf("pictures", "studios", "studio", "entertainment", "films", "film", "productions", "production", "gmbh", "inc", "llc", "ltd", "company", "media", "group")

/** The key of the first studio that has a logo; a name with a common ending ("… Pictures", "… GmbH") is tried without it too. */
fun studioLogoKey(studios: List<String>, logos: Set<String>): String? {
	for (name in studios) {
		var key = studioKey(name)
		while (key.isNotEmpty()) {
			if (key in logos) return key
			val ending = endings.firstOrNull { key.endsWith(it) && key.length > it.length } ?: break
			key = key.removeSuffix(ending)
		}
	}
	return null
}

/**
 * Width and height for a logo of this [aspect] (width / height) so that all logos cover about the same [area]:
 * a long wordmark gets flatter, a square symbol taller, both within [maxWidth] × [maxHeight].
 */
fun studioLogoSize(aspect: Float, area: Float, maxWidth: Float, maxHeight: Float): Pair<Float, Float> {
	var height = sqrt(area / aspect)
	if (height > maxHeight) height = maxHeight
	var width = aspect * height
	if (width > maxWidth) {
		width = maxWidth
		height = width / aspect
	}
	return width to height
}

/** A logo that is mostly opaque is a picture on its own background, not a white cut-out like the rest of the pack. */
fun isBlockLogo(opaqueShare: Float): Boolean = opaqueShare > 0.6f

/** The logo files in the APK, read once. */
object PsyStudioLogos {
	@Volatile private var keys: Set<String>? = null

	fun keys(context: Context): Set<String> = keys ?: synchronized(this) {
		keys ?: (context.assets.list("studios")?.map { it.removeSuffix(".webp") }?.toSet() ?: emptySet()).also { keys = it }
	}

	/** Asset path of the logo for these studios, or null. */
	fun logoFor(context: Context, studios: List<String>): String? = studioLogoKey(studios, keys(context))?.let { "studios/$it.webp" }
}
