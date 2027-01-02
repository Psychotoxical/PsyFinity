package org.jellyfin.androidtv.psy.info

import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.composable.AsyncImage

/** An actor with photo, name and role. The symbol stays visible when there is no photo or it cannot be loaded. */
@Composable
internal fun PsyCastCard(
	name: String,
	role: String?,
	imageUrl: String?,
	modifier: Modifier = Modifier,
	blurHash: String? = null,
	onFocus: () -> Unit = {},
	onClick: () -> Unit,
	onLongClick: (() -> Unit)? = null,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	LaunchedEffect(focused) { if (focused) onFocus() }
	Column(
		modifier = modifier
			.width(110.dp)
			.height(155.dp)
			.clip(RoundedCornerShape(5.dp))
			.background(if (focused) PsyColors.mauve else PsyColors.surface0.copy(alpha = 0.6f))
			.combinedClickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick, onLongClick = onLongClick),
	) {
		Box(modifier = Modifier.fillMaxWidth().height(110.dp).clipToBounds().background(PsyColors.surface0), contentAlignment = Alignment.Center) {
			Image(imageVector = PsyIcons.user, contentDescription = null, colorFilter = ColorFilter.tint(PsyColors.overlay0), modifier = Modifier.size(36.dp))
			if (imageUrl != null) {
				AsyncImage(
					url = imageUrl,
					blurHash = blurHash,
					aspectRatio = 1f,
					scaleType = ImageView.ScaleType.CENTER_CROP,
					modifier = Modifier.fillMaxSize(),
				)
			}
		}
		Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
			Text(name, color = if (focused) PsyColors.crust else PsyColors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
			role?.let { Text(it, color = if (focused) PsyColors.mantle else PsyColors.subtext0, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
		}
	}
}
