package org.jellyfin.androidtv.psy.player

import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.composable.rememberPlayerPositionInfo
import org.jellyfin.androidtv.ui.composable.rememberPlayerProgress
import org.jellyfin.androidtv.ui.composable.rememberQueueEntry
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.playback.MediaManager
import org.jellyfin.androidtv.util.apiclient.albumPrimaryImage
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.androidtv.util.apiclient.parentImages
import org.jellyfin.playback.core.PlaybackManager
import org.jellyfin.playback.core.model.PlayState
import org.jellyfin.playback.jellyfin.queue.baseItem
import org.jellyfin.playback.jellyfin.queue.baseItemFlow
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.ImageType
import org.koin.compose.koinInject

/** The block is shown while something plays or is paused; after Stop it goes away. */
fun miniPlayerVisible(playState: PlayState, hasEntry: Boolean): Boolean =
	hasEntry && (playState == PlayState.PLAYING || playState == PlayState.PAUSED)

/**
 * "Läuft gerade" block (designs 26 and 27) for the side menu and the home screen: cover, title, artist, progress and
 * Previous · Pause · Stop · Next. OK on the title opens the full "Läuft gerade" page. Draws nothing while idle.
 */
@Composable
fun PsyMiniPlayer(
	modifier: Modifier = Modifier,
	/** Stop removes the block with the focused button: the caller puts the focus back on its menu. */
	onStopped: () -> Unit = {},
) {
	val playbackManager = koinInject<PlaybackManager>()
	val mediaManager = koinInject<MediaManager>()
	val navigationRepository = koinInject<NavigationRepository>()
	val api = koinInject<ApiClient>()
	val entry by rememberQueueEntry(playbackManager)
	val playState by playbackManager.state.playState.collectAsState()
	if (!miniPlayerVisible(playState, entry != null)) return

	val item = entry?.run { baseItemFlow.collectAsState(baseItem).value }
	val position by rememberPlayerPositionInfo(playbackManager)
	val progress = rememberPlayerProgress(playbackManager)

	Column(
		modifier = modifier
			.fillMaxWidth()
			.drawBehind { drawRect(PsyColors.surface1, size = Size(size.width, 1.dp.toPx())) }
			.padding(horizontal = 12.dp, vertical = 11.dp),
		verticalArrangement = Arrangement.spacedBy(8.dp),
	) {
		Text(tr("Läuft gerade", "Now playing"), color = PsyColors.mauve, fontSize = 12.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium)

		val titleInteraction = remember { MutableInteractionSource() }
		val titleFocused by titleInteraction.collectIsFocusedAsState()
		Row(
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(9.dp),
			modifier = Modifier
				.fillMaxWidth()
				.clip(RoundedCornerShape(4.dp))
				.background(if (titleFocused) PsyColors.mauve else PsyColors.mantle.copy(alpha = 0f))
				.clickable(interactionSource = titleInteraction, indication = null) { navigationRepository.navigate(Destinations.nowPlaying) }
				.padding(5.dp),
		) {
			Box(modifier = Modifier.size(42.dp).clip(RoundedCornerShape(3.dp)).background(PsyColors.surface0)) {
				val cover = item?.itemImages?.get(ImageType.PRIMARY) ?: item?.albumPrimaryImage ?: item?.parentImages?.get(ImageType.PRIMARY)
				if (cover != null) {
					AsyncImage(
						url = cover.getUrl(api, fillWidth = 120, fillHeight = 120),
						blurHash = cover.blurHash,
						aspectRatio = 1f,
						scaleType = ImageView.ScaleType.CENTER_CROP,
						modifier = Modifier.fillMaxSize(),
					)
				}
			}
			Column(modifier = Modifier.weight(1f)) {
				Text(
					text = item?.name.orEmpty(),
					color = if (titleFocused) PsyColors.crust else PsyColors.text,
					fontSize = 14.sp,
					fontFamily = PsyType.body,
					fontWeight = FontWeight.Medium,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
				Text(
					text = listOfNotNull(item?.albumArtist ?: item?.artists?.firstOrNull(), item?.album).joinToString(" · "),
					color = if (titleFocused) PsyColors.mantle else PsyColors.subtext0,
					fontSize = 11.sp,
					fontFamily = PsyType.body,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}
		}

		// Progress is read only while drawing, so the menu does not recompose every frame.
		Box(modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(PsyColors.surface1)) {
			Box(Modifier.fillMaxSize().drawBehind { drawRect(PsyColors.mauve, size = Size(size.width * progress.value.coerceIn(0f, 1f), size.height)) })
		}
		Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
			Text(timeText(position.active), color = PsyColors.subtext0, fontSize = 10.sp, fontFamily = PsyType.mono)
			Text(timeText(position.duration), color = PsyColors.subtext0, fontSize = 10.sp, fontFamily = PsyType.mono)
		}

		Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
			MiniButton(PsyIcons.skipBack, tr("Zurück", "Previous")) { if (mediaManager.hasPrevAudioItem()) mediaManager.prevAudioItem() }
			MiniButton(if (playState == PlayState.PLAYING) PsyIcons.pause else PsyIcons.play, if (playState == PlayState.PLAYING) "Pause" else tr("Abspielen", "Play")) { mediaManager.togglePlayPause() }
			MiniButton(PsyIcons.stop, tr("Stopp", "Stop")) {
				onStopped()
				mediaManager.stopAudio(true)
			}
			MiniButton(PsyIcons.skipForward, tr("Weiter", "Next"), last = true) { if (mediaManager.hasNextAudioItem()) mediaManager.nextAudioItem() }
		}
	}
}

/** Square button; stays focusable at the ends of the queue so the focus never drops out of the block. */
@Composable
private fun MiniButton(icon: ImageVector, label: String, last: Boolean = false, onClick: () -> Unit) {
	val interaction = remember { MutableInteractionSource() }
	val focusManager = LocalFocusManager.current
	val focused by interaction.collectIsFocusedAsState()
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.width(36.dp)
			.height(30.dp)
			.clip(RoundedCornerShape(5.dp))
			.background(if (focused) PsyColors.mauve else PsyColors.surface0)
			.clickable(interactionSource = interaction, indication = null, onClickLabel = label, onClick = onClick)
			// In the side menu Right closes the menu; inside the row it moves to the next button, from the last it closes.
			.onKeyEvent {
				if (!last && it.type == KeyEventType.KeyDown && it.key == Key.DirectionRight) focusManager.moveFocus(FocusDirection.Right) else false
			},
	) {
		Image(imageVector = icon, contentDescription = label, colorFilter = ColorFilter.tint(if (focused) PsyColors.crust else PsyColors.text), modifier = Modifier.size(15.dp))
	}
}
