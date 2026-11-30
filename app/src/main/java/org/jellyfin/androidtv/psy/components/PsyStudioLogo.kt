package org.jellyfin.androidtv.psy.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.psy.library.PsyStudioLogos

/** The logo of the first of [studios] that has one (Kodi's Studio Icons); nothing when none has. */
@Composable
fun PsyStudioLogo(studios: List<String>, height: Dp = 26.dp, maxWidth: Dp = Dp.Unspecified) {
	val context = LocalContext.current
	val logo by produceState<ImageBitmap?>(null, studios) {
		value = withContext(Dispatchers.IO) {
			PsyStudioLogos.logoFor(context, studios)?.let { path ->
				runCatching { context.assets.open(path).use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
			}
		}
	}
	logo?.let { Image(bitmap = it, contentDescription = studios.firstOrNull(), modifier = Modifier.height(height).widthIn(max = maxWidth)) }
}
