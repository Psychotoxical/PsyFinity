package org.jellyfin.androidtv.psy.player

import org.jellyfin.androidtv.psy.components.tr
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.psy.components.PsyFlag
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.components.PsyListRow
import org.jellyfin.androidtv.psy.components.PsyPanel
import org.jellyfin.androidtv.psy.components.PsyTopBar
import org.jellyfin.androidtv.psy.library.mediaFlags
import org.jellyfin.androidtv.psy.library.PsyLineKind
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.composable.LyricsDtoBox
import org.jellyfin.androidtv.ui.composable.modifier.fadingEdges
import org.jellyfin.androidtv.ui.composable.rememberPlayerPositionInfo
import org.jellyfin.androidtv.ui.composable.rememberPlayerProgress
import org.jellyfin.androidtv.ui.composable.rememberQueueEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.ui.playback.MediaManager
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.itemBackdropImages
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.androidtv.util.apiclient.albumPrimaryImage
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.androidtv.util.apiclient.parentImages
import org.jellyfin.playback.core.PlaybackManager
import org.jellyfin.playback.core.model.PlayState
import org.jellyfin.playback.core.queue.QueueEntry
import org.jellyfin.playback.core.queue.queue
import org.jellyfin.playback.jellyfin.lyrics.lyrics
import org.jellyfin.playback.jellyfin.lyrics.lyricsFlow
import org.jellyfin.playback.jellyfin.queue.baseItem
import org.jellyfin.playback.jellyfin.queue.baseItemFlow
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.ImageType
import org.koin.compose.koinInject

private const val QUEUE_PEEK = 30

/** tr("Läuft gerade", "Now playing") (mockup 14): cover and info left, lyrics in the middle, queue right, controls below. */
@Composable
fun PsyNowPlayingScreen() {
	val playbackManager = koinInject<PlaybackManager>()
	val mediaManager = koinInject<MediaManager>()
	val backgroundService = koinInject<BackgroundService>()
	val api = koinInject<ApiClient>()
	val context = LocalContext.current

	val entry by rememberQueueEntry(playbackManager)
	val item = entry?.run { baseItemFlow.collectAsState(baseItem).value }
	val lyrics = entry?.run { lyricsFlow.collectAsState(lyrics).value }
	val playState by playbackManager.state.playState.collectAsState()
	val order by playbackManager.state.playbackOrder.collectAsState()
	val repeat by playbackManager.state.repeatMode.collectAsState()
	val entries by playbackManager.queue.entries.collectAsState()
	val position by rememberPlayerPositionInfo(playbackManager)
	// Read only while drawing the bar: reading it here would recompose the whole screen every frame.
	val progress = rememberPlayerProgress(playbackManager)
	val audioDevice = remember(entry, playState) { currentAudioDevice(context) }

	var upcoming by remember { mutableStateOf<List<QueueEntry>>(emptyList()) }
	LaunchedEffect(entry, entries, order) {
		// With shuffle the order is fixed in advance: after a jump the playing track can still be in it.
		val current = entry
		upcoming = runCatching { playbackManager.queue.peekNext(QUEUE_PEEK).filter { it !== current } }.getOrDefault(emptyList())
	}
	LaunchedEffect(item?.id) { item?.let(backgroundService::setBackground) }

	// Artist picture for the middle: a wide backdrop fits the panel best, the portrait photo otherwise.
	val userPreferences = koinInject<UserPreferences>()
	var showLyrics by remember { mutableStateOf(userPreferences[UserPreferences.nowPlayingLyrics]) }
	val artistId = item?.let(::artistIdOf)
	var artistImage by remember { mutableStateOf<JellyfinImage?>(null) }
	var artistBackdrop by remember { mutableStateOf<JellyfinImage?>(null) }
	LaunchedEffect(artistId) {
		artistImage = null
		artistBackdrop = null
		val id = artistId ?: return@LaunchedEffect
		val artist = runCatching { withContext(Dispatchers.IO) { api.userLibraryApi.getItem(itemId = id).content } }.getOrNull() ?: return@LaunchedEffect
		artistBackdrop = artist.itemBackdropImages.firstOrNull()
		artistImage = artistBackdrop ?: artist.itemImages[ImageType.PRIMARY]
	}
	var fullscreen by remember { mutableStateOf(false) }
	val fullscreenFocus = remember { FocusRequester() }
	val queuePosition = mediaManager.currentAudioQueueDisplayPosition?.let { pos ->
		mediaManager.currentAudioQueueDisplaySize?.let { tr("Titel $pos von $it", "Track $pos of $it") }
	}

	val playFocus = remember { FocusRequester() }
	val windowFocused = LocalWindowInfo.current.isWindowFocused
	var closedFullscreen by remember { mutableStateOf(false) }
	LaunchedEffect(windowFocused, fullscreen) {
		if (!windowFocused || fullscreen) return@LaunchedEffect
		withFrameNanos { }
		// Back from the fullscreen player lands on its button again.
		runCatching { if (closedFullscreen) fullscreenFocus.requestFocus() else playFocus.requestFocus() }
	}

	if (fullscreen) {
		PsyFullscreenPlayer(
			item = item,
			backdrop = artistBackdrop,
			queuePosition = queuePosition,
			next = upcoming.firstOrNull()?.baseItem?.let(::queueLine),
			active = position.active,
			duration = position.duration,
			progress = progress,
			playState = playState,
			order = order,
			repeat = repeat,
			onClose = {
				closedFullscreen = true
				fullscreen = false
			},
		)
		return
	}

	Box(modifier = Modifier.fillMaxSize()) {
		val info = item?.let(::nowPlayingInfo)
		PsyTopBar(
			modifier = Modifier.clearAndSetSemantics { },
			title = tr("Läuft gerade", "Now playing"),
			subtitle = queuePosition,
		)

		// Left: cover and what is playing
		Column(
			modifier = Modifier.padding(start = 24.dp, top = 75.dp).width(240.dp).clearAndSetSemantics { },
			verticalArrangement = Arrangement.spacedBy(6.dp),
		) {
			Box(
				modifier = Modifier.size(240.dp).clip(RoundedCornerShape(6.dp)).background(PsyColors.surface0),
				contentAlignment = Alignment.Center,
			) {
				val cover = item?.itemImages?.get(ImageType.PRIMARY) ?: item?.albumPrimaryImage ?: item?.parentImages?.get(ImageType.PRIMARY)
				if (cover != null) {
					AsyncImage(
						url = cover.getUrl(api, fillWidth = 540, fillHeight = 540),
						blurHash = cover.blurHash,
						aspectRatio = 1f,
						scaleType = ImageView.ScaleType.CENTER_CROP,
						modifier = Modifier.fillMaxSize(),
					)
				} else {
					Image(imageVector = PsyIcons.music, contentDescription = null, colorFilter = ColorFilter.tint(PsyColors.overlay0), modifier = Modifier.size(64.dp))
				}
			}
			if (info != null) {
				Text(info.title, color = PsyColors.text, fontSize = 20.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
				info.artist?.let { Text(it, color = PsyColors.mauve, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
				info.album?.let { Text(it, color = PsyColors.subtext0, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
			}
		}

		// Middle: lyrics or the artist image (switch below), the album text when neither is there
		PsyPanel(
			modifier = Modifier
				.padding(start = 290.dp, top = 75.dp, bottom = 135.dp)
				.width(370.dp)
				.fillMaxHeight()
				.clearAndSetSemantics { },
		) {
			val picture = artistImage
			val middle = middleContent(showLyrics, hasLyrics = lyrics != null, hasArtistImage = picture != null)
			if (middle == PsyMiddle.ARTIST_IMAGE && picture != null) {
				AsyncImage(
					url = picture.getUrl(api, fillWidth = 740, fillHeight = 660),
					blurHash = picture.blurHash,
					aspectRatio = 740f / 660f,
					scaleType = ImageView.ScaleType.CENTER_CROP,
					modifier = Modifier.fillMaxSize(),
				)
			} else if (middle == PsyMiddle.LYRICS && lyrics != null) {
				LyricsDtoBox(
					lyricDto = lyrics,
					currentTimestamp = position.active,
					duration = position.duration,
					paused = playState != PlayState.PLAYING,
					fontSize = 15.sp,
					color = PsyColors.text,
					modifier = Modifier.fillMaxSize().fadingEdges(vertical = 40.dp).padding(horizontal = 16.dp),
				)
			} else {
				Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
					Text(tr("Kein Liedtext", "No lyrics"), color = PsyColors.subtext0, fontSize = 13.sp)
					item?.overview?.takeIf(String::isNotBlank)?.let {
						Text(it, color = PsyColors.text, fontSize = 13.5.sp, lineHeight = 18.sp, maxLines = 14, overflow = TextOverflow.Ellipsis)
					}
				}
			}
		}

		// Right: what comes next; OK jumps there
		PsyPanel(
			modifier = Modifier
				.align(Alignment.TopEnd)
				.padding(top = 75.dp, bottom = 135.dp)
				.width(280.dp)
				.fillMaxHeight(),
			shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp),
		) {
			Column(modifier = Modifier.fillMaxSize().padding(4.dp)) {
				Text(tr("Als Nächstes", "Up next"), color = PsyColors.mauve, fontSize = 13.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 4.dp))
				if (upcoming.isEmpty()) {
					Text(tr("Warteschlange leer", "Queue empty"), color = PsyColors.subtext0, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp))
				}
				LazyColumn(modifier = Modifier.fillMaxSize()) {
					itemsIndexed(upcoming, key = { index, e -> "$index-${e.baseItem?.id}" }) { _, next ->
						val line = next.baseItem?.let(::queueLine) ?: return@itemsIndexed
						PsyListRow(
							headline = line.title,
							supporting = line.artist,
							onClick = {
								// The pressed line leaves the list (it plays now): the focus goes back to Pause.
								mediaManager.playFrom(next)
								runCatching { playFocus.requestFocus() }
							},
							modifier = Modifier.fillMaxWidth(),
							trailing = { focused ->
								line.length?.let { Text(it, color = if (focused) PsyColors.mantle else PsyColors.subtext0, fontSize = 12.sp, maxLines = 1) }
							},
						)
					}
				}
			}
		}

		// Bottom: time, bar, buttons
		Column(
			modifier = Modifier
				.align(Alignment.BottomCenter)
				.fillMaxWidth()
				.height(125.dp)
				.background(PsyColors.crust.copy(alpha = 0.9f))
				.padding(horizontal = 30.dp, vertical = 10.dp),
			verticalArrangement = Arrangement.spacedBy(8.dp),
		) {
			Row(modifier = Modifier.fillMaxWidth().clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				Text(timeText(position.active), color = PsyColors.text, fontSize = 18.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium)
				Spacer(Modifier.weight(1f))
				Image(imageVector = PsyIcons.volume, contentDescription = null, colorFilter = ColorFilter.tint(PsyColors.mauve), modifier = Modifier.size(14.dp))
				Text(audioDevice.label, color = PsyColors.subtext0, fontSize = 12.sp)
				item?.let { mediaFlags(it, PsyLineKind.TRACK).drop(1).forEach { flag -> PsyFlag(flag.text, flag.highlighted) } }
				Spacer(Modifier.weight(1f))
				Text(timeText(position.duration), color = PsyColors.subtext0, fontSize = 18.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium)
			}
			Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(PsyColors.surface1).clearAndSetSemantics { }) {
				Box(Modifier.fillMaxSize().drawBehind { drawRect(PsyColors.mauve, size = Size(size.width * progress.value.coerceIn(0f, 1f), size.height)) })
			}
			Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
				Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
					PsyRoundButton(PsyIcons.skipBack, tr("Zurück", "Previous"), enabled = mediaManager.hasPrevAudioItem()) { mediaManager.prevAudioItem() }
					PsyRoundButton(PsyIcons.rewind, tr("Zurückspulen", "Rewind")) { mediaManager.rewind() }
					PsyRoundButton(
						if (playState == PlayState.PLAYING) PsyIcons.pause else PsyIcons.play,
						if (playState == PlayState.PLAYING) "Pause" else tr("Abspielen", "Play"),
						modifier = Modifier.focusRequester(playFocus),
					) { mediaManager.togglePlayPause() }
					PsyRoundButton(PsyIcons.fastForward, tr("Vorspulen", "Fast forward")) { mediaManager.fastForward() }
					PsyRoundButton(PsyIcons.skipForward, tr("Weiter", "Next"), enabled = mediaManager.hasNextAudioItem()) { mediaManager.nextAudioItem() }
					Spacer(Modifier.width(18.dp))
					PsyRoundButton(PsyIcons.shuffle, tr("Zufall", "Shuffle"), active = shuffleOn(order)) { mediaManager.shuffleAudioQueue() }
					PsyRoundButton(PsyIcons.repeat, tr("Wiederholen", "Repeat"), active = repeatOn(repeat)) { mediaManager.toggleRepeat() }
					// Shows what the middle switches to: the picture while lyrics are on, the text while the picture is.
					PsyRoundButton(if (showLyrics) PsyIcons.image else PsyIcons.lyrics, if (showLyrics) tr("Interpretenbild", "Artist image") else tr("Liedtext", "Lyrics")) {
						showLyrics = !showLyrics
						userPreferences[UserPreferences.nowPlayingLyrics] = showLyrics
					}
					PsyRoundButton(PsyIcons.maximize, tr("Vollbild", "Fullscreen"), modifier = Modifier.focusRequester(fullscreenFocus)) { fullscreen = true }
				}
			}
		}
	}
}

/** Round player button; [active] tints the icon mauve (shuffle, repeat on), focus fills it mauve. */
@Composable
internal fun PsyRoundButton(
	icon: ImageVector,
	label: String,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	active: Boolean = false,
	size: Dp = 44.dp,
	onClick: () -> Unit,
) {
	val interaction = remember { MutableInteractionSource() }
	val focused by interaction.collectIsFocusedAsState()
	val tint = when {
		focused -> PsyColors.crust
		!enabled -> PsyColors.overlay0
		active -> PsyColors.mauve
		else -> PsyColors.text
	}
	Box(
		modifier = modifier
			.size(size)
			.clip(CircleShape)
			.background(if (focused) PsyColors.mauve else PsyColors.surface0.copy(alpha = 0.85f))
			.clickable(interactionSource = interaction, indication = null, enabled = enabled, onClickLabel = label, onClick = onClick),
		contentAlignment = Alignment.Center,
	) {
		Image(imageVector = icon, contentDescription = label, colorFilter = ColorFilter.tint(tint), modifier = Modifier.size(size * 0.45f))
		if (active && !focused) Box(Modifier.offset(y = size * 0.39f).size(4.dp).clip(CircleShape).background(PsyColors.mauve))
	}
}
