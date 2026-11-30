package org.jellyfin.androidtv.psy.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.psy.library.PsyStudioLogos
import org.jellyfin.androidtv.psy.library.isBlockLogo
import org.jellyfin.androidtv.psy.library.studioLogoSize

private class StudioLogo(val bitmap: ImageBitmap, val aspect: Float, val block: Boolean)

private fun opaqueShare(bitmap: Bitmap): Float {
	val pixels = IntArray(bitmap.width * bitmap.height)
	bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
	return pixels.count { (it ushr 24) >= 128 }.toFloat() / pixels.size.coerceAtLeast(1)
}

/**
 * The logo of the first of [studios] that has one (Kodi's Studio Icons); nothing when none has.
 * Every logo covers about the same area. Logos that come as an opaque picture instead of a white cut-out are left out:
 * on the dark theme they look like a stuck-on photo.
 */
@Composable
fun PsyStudioLogo(studios: List<String>, area: Float = 3600f, maxWidth: Float = 200f, maxHeight: Float = 46f) {
	val context = LocalContext.current
	val logo by produceState<StudioLogo?>(null, studios) {
		value = withContext(Dispatchers.IO) {
			PsyStudioLogos.logoFor(context, studios)?.let { path ->
				runCatching {
					context.assets.open(path).use { BitmapFactory.decodeStream(it) }?.let { bitmap ->
						StudioLogo(bitmap.asImageBitmap(), bitmap.width.toFloat() / bitmap.height, isBlockLogo(opaqueShare(bitmap)))
					}
				}.getOrNull()
			}
		}
	}
	logo?.takeUnless { it.block }?.let {
		val (width, height) = studioLogoSize(it.aspect, area, maxWidth, maxHeight)
		Image(
			bitmap = it.bitmap,
			contentDescription = studios.firstOrNull(),
			contentScale = ContentScale.Fit,
			modifier = Modifier.size(width.dp, height.dp),
		)
	}
}
