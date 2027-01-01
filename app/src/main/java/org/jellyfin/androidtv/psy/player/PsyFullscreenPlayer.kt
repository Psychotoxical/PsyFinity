package org.jellyfin.androidtv.psy.player

import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jellyfin.androidtv.psy.components.PsyClock
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.playback.MediaManager
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.albumPrimaryImage
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.androidtv.util.apiclient.parentImages
import org.jellyfin.playback.core.model.PlayState
import org.jellyfin.playback.core.model.PlaybackOrder
import org.jellyfin.playback.core.model.RepeatMode
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.ImageType
import org.koin.compose.koinInject
import kotlin.time.Duration

/** Seconds without a key press before the buttons fade out; the picture stays. */
private const val IDLE_MS = 6_000L

/**
 * Fullscreen player in the style of Psysonic "Minimal": the artist backdrop over the whole screen,
 * cover and text at the bottom left, progress bar and buttons below. Back closes it; the buttons fade
 * after a while without a key, the first key only brings them back.
 */
@Composable
fun PsyFullscreenPlayer(
	item: BaseItemDto?,
	backdrop: JellyfinImage?,
	queuePosition: String?,
	next: PsyQueueLine?,
	active: Duration,
	duration: Duration,
	progress: State<Float>,
	playState: PlayState,
	order: PlaybackOrder,
	repeat: RepeatMode,
	onClose: () -> Unit,
) {
	val mediaManager = koinInject<MediaManager>()
	val api = koinInject<ApiClient>()
	val info = item?.let(::nowPlayingInfo)

	var idle by remember { mutableStateOf(false) }
	var keys by remember { mutableIntStateOf(0) }
	LaunchedEffect(keys) {
		idle = false
		delay(IDLE_MS)
		idle = true
	}
	val controlsAlpha by animateFloatAsState(if (idle) 0f else 1f, tween(600), label = "controls")

	val playFocus = remember { FocusRequester() }
	LaunchedEffect(Unit) {
		withFrameNanos { }
		runCatching { playFocus.requestFocus() }
	}
	BackHandler(onBack = onClose)

	Box(
		modifier = Modifier
			.fillMaxSize()
			.background(PsyColors.crust)
			.onPreviewKeyEvent { event ->
				if (event.type != KeyEventType.KeyDown || event.key == Key.Back) return@onPreviewKeyEvent false
				val wasIdle = idle
				keys++
				// While the buttons are hidden the first key only shows them again.
				wasIdle
			},
	) {
		// Sharp artist backdrop, darker towards the bottom so the text stays readable
		if (backdrop != null) {
			AsyncImage(
				url = backdrop.getUrl(api, fillWidth = 1920, fillHeight = 1080),
				blurHash = backdrop.blurHash,
				aspectRatio = 16f / 9f,
				scaleType = ImageView.ScaleType.CENTER_CROP,
				modifier = Modifier.fillMaxSize(),
			)
		}
		Box(
			Modifier.fillMaxSize().background(
				Brush.verticalGradient(
					0f to PsyColors.crust.copy(alpha = 0.55f),
					0.25f to PsyColors.crust.copy(alpha = 0.1f),
					0.55f to PsyColors.crust.copy(alpha = 0.35f),
					1f to PsyColors.crust.copy(alpha = 0.97f),
				),
			),
		)

		// Top: what this is, and the clock
		Row(
			modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 24.dp).clearAndSetSemantics { },
			verticalAlignment = Alignment.CenterVertically,
		) {
			Text(tr("Läuft gerade", "Now playing"), color = PsyColors.mauve, fontSize = 16.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium)
			queuePosition?.let { Text("  ·  $it", color = PsyColors.subtext0, fontSize = 16.sp) }
			Spacer(Modifier.weight(1f))
			PsyClock()
		}

		// Bottom: cover with title, artist, year and genre, who comes next; below the bar and the buttons
		Column(
			modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 40.dp, end = 40.dp, bottom = 24.dp),
			verticalArrangement = Arrangement.spacedBy(14.dp),
		) {
			Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.clearAndSetSemantics { }) {
				Box(
					modifier = Modifier.size(190.dp).clip(RoundedCornerShape(6.dp)).background(PsyColors.surface0),
					contentAlignment = Alignment.Center,
				) {
					val cover = item?.itemImages?.get(ImageType.PRIMARY) ?: item?.albumPrimaryImage ?: item?.parentImages?.get(ImageType.PRIMARY)
					if (cover != null) {
						AsyncImage(
							url = cover.getUrl(api, fillWidth = 480, fillHeight = 480),
							blurHash = cover.blurHash,
							aspectRatio = 1f,
							scaleType = ImageView.ScaleType.CENTER_CROP,
							modifier = Modifier.fillMaxSize(),
						)
					} else {
						Image(imageVector = PsyIcons.music, contentDescription = null, colorFilter = ColorFilter.tint(PsyColors.overlay0), modifier = Modifier.size(64.dp))
					}
				}
				Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
					Text(info?.title ?: "—", color = PsyColors.text, fontSize = 38.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
					info?.artist?.let { Text(it, color = PsyColors.mauve, fontSize = 22.sp, fontFamily = PsyType.display, maxLines = 1, overflow = TextOverflow.Ellipsis) }
					item?.let(::fullscreenMeta)?.let { Text(it, color = PsyColors.subtext0, fontSize = 15.sp, maxLines = 1) }
					next?.let {
						Text(tr("Als Nächstes: ${nextText(it)}", "Up next: ${nextText(it)}"), color = PsyColors.subtext0, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
					}
				}
			}

			Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(PsyColors.surface1.copy(alpha = 0.8f)).clearAndSetSemantics { }) {
				Box(Modifier.fillMaxSize().drawBehind { drawRect(PsyColors.mauve, size = Size(size.width * progress.value.coerceIn(0f, 1f), size.height)) })
			}

			Row(modifier = Modifier.fillMaxWidth().alpha(controlsAlpha), verticalAlignment = Alignment.CenterVertically) {
				Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
					PsyRoundButton(PsyIcons.skipBack, tr("Zurück", "Previous"), enabled = mediaManager.hasPrevAudioItem()) { mediaManager.prevAudioItem() }
					PsyRoundButton(
						if (playState == PlayState.PLAYING) PsyIcons.pause else PsyIcons.play,
						if (playState == PlayState.PLAYING) "Pause" else tr("Abspielen", "Play"),
						modifier = Modifier.focusRequester(playFocus),
						size = 54.dp,
					) { mediaManager.togglePlayPause() }
					PsyRoundButton(PsyIcons.stop, tr("Stopp", "Stop")) {
						onClose()
						mediaManager.stopAudio(true)
					}
					PsyRoundButton(PsyIcons.skipForward, tr("Weiter", "Next"), enabled = mediaManager.hasNextAudioItem()) { mediaManager.nextAudioItem() }
				}
				Spacer(Modifier.width(24.dp))
				Text("${timeText(active)} / ${timeText(duration)}", color = PsyColors.subtext0, fontSize = 16.sp, fontFamily = PsyType.display, modifier = Modifier.clearAndSetSemantics { })
				Spacer(Modifier.weight(1f))
				Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
					PsyRoundButton(PsyIcons.shuffle, tr("Zufall", "Shuffle"), active = shuffleOn(order)) { mediaManager.shuffleAudioQueue() }
					PsyRoundButton(PsyIcons.repeat, tr("Wiederholen", "Repeat"), active = repeatOn(repeat)) { mediaManager.toggleRepeat() }
				}
			}
		}
	}
}
