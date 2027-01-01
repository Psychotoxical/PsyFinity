package org.jellyfin.androidtv.psy.info

import org.jellyfin.androidtv.psy.components.noAnswer
import org.jellyfin.androidtv.psy.components.showNote
import org.jellyfin.androidtv.psy.components.tr
import android.content.ActivityNotFoundException
import android.widget.ImageView
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.psy.components.PsyContextMenu
import org.jellyfin.androidtv.psy.components.PsyFlag
import org.jellyfin.androidtv.psy.components.PsyMarks
import org.jellyfin.androidtv.psy.components.PsyStudioLogo
import org.jellyfin.androidtv.psy.components.PsyAutoScrollText
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.components.PsyListRow
import org.jellyfin.androidtv.psy.components.PsyPanel
import org.jellyfin.androidtv.psy.home.forwardsToKeyProcessor
import org.jellyfin.androidtv.psy.home.opensContextMenu
import org.jellyfin.androidtv.psy.library.PsyLibraryLevel
import org.jellyfin.androidtv.psy.library.PsyLineKind
import org.jellyfin.androidtv.psy.library.clock
import org.jellyfin.androidtv.psy.library.mediaMarks
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.trailer.PsyTrailerDialog
import org.jellyfin.androidtv.psy.trailer.youtubeTrailerIds
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.playback.PlaybackLauncher
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.util.KeyProcessor
import org.jellyfin.androidtv.util.apiclient.Response
import org.jellyfin.androidtv.util.runCatchingRequest
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.jellyfin.androidtv.util.PlaybackHelper
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.androidtv.util.apiclient.parentImages
import org.jellyfin.androidtv.util.sdk.TrailerUtils
import org.jellyfin.sdk.model.serializer.toUUID
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.koin.compose.koinInject
import timber.log.Timber
import java.time.LocalDateTime
import java.util.UUID

private fun buttonLabel(button: PsyInfoButton): String = when (button) {
	PsyInfoButton.RESUME -> tr("Fortsetzen", "Resume")
	PsyInfoButton.PLAY -> tr("Abspielen", "Play")
	PsyInfoButton.FROM_START -> tr("Von vorn", "From start")
	PsyInfoButton.TRAILER -> "Trailer"
	PsyInfoButton.MEDIA_DETAILS -> tr("Mediendetails", "Media details")
	PsyInfoButton.EXTRAS -> "Extras"
	PsyInfoButton.SAME_DIRECTOR -> tr("Gleiche Regie", "Same director")
	PsyInfoButton.COLLECTION -> tr("Filmreihe", "Collection")
	PsyInfoButton.VERSIONS -> tr("Versionen", "Versions")
}

private fun buttonIcon(button: PsyInfoButton): ImageVector = when (button) {
	PsyInfoButton.RESUME, PsyInfoButton.PLAY -> PsyIcons.play
	PsyInfoButton.FROM_START -> PsyIcons.rotateCcw
	PsyInfoButton.TRAILER -> PsyIcons.clapperboard
	PsyInfoButton.MEDIA_DETAILS -> PsyIcons.info
	PsyInfoButton.EXTRAS -> PsyIcons.stack
	PsyInfoButton.SAME_DIRECTOR -> PsyIcons.user
	PsyInfoButton.COLLECTION -> PsyIcons.stack
	PsyInfoButton.VERSIONS -> PsyIcons.film
}

private enum class PsyInfoDialog { PLOT, MEDIA, EXTRAS, VERSIONS, CONTEXT }

@Composable
fun PsyInfoScreen(viewModel: PsyInfoViewModel, itemId: UUID) {
	val state by viewModel.state.collectAsState()
	LaunchedEffect(itemId) { viewModel.start(itemId) }

	when (val current = state) {
		PsyInfoState.Loading -> Box(Modifier.fillMaxSize())
		PsyInfoState.Failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
			val retry = remember { FocusRequester() }
			Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
				Text(tr("Gerade nicht erreichbar", "Not reachable right now"), color = PsyColors.subtext0, fontSize = 14.sp)
				PsyListRow(headline = tr("Erneut laden", "Reload"), onClick = { viewModel.start(itemId) }, modifier = Modifier.width(220.dp).focusRequester(retry))
			}
			LaunchedEffect(Unit) {
				withFrameNanos { }
				runCatching { retry.requestFocus() }
			}
		}
		is PsyInfoState.Ready -> {
			// Opened by id from elsewhere (channels, search, remote): series, collections, people and unsupported
			// kinds go on to their own page instead, replacing this one so Back returns to where the user came from.
			if (infoTarget(current.item) is PsyInfoTarget.Info) {
				PsyInfoContent(viewModel, current.item, current.collection)
			} else {
				val navigationRepository = koinInject<NavigationRepository>()
				LaunchedEffect(current.item.id) { navigationRepository.navigate(Destinations.psyOpen(current.item), replace = true) }
			}
		}
	}
}

@Composable
private fun PsyInfoContent(viewModel: PsyInfoViewModel, item: BaseItemDto, collection: BaseItemDto?) {
	val context = LocalContext.current
	val activity = LocalActivity.current as? FragmentActivity
	val api = koinInject<ApiClient>()
	val navigationRepository = koinInject<NavigationRepository>()
	val backgroundService = koinInject<BackgroundService>()
	val playbackHelper = koinInject<PlaybackHelper>()
	val playbackLauncher = koinInject<PlaybackLauncher>()
	val keyProcessor = koinInject<KeyProcessor>()
	val scope = rememberCoroutineScope()
	val userPreferences = koinInject<UserPreferences>()
	val interactionTracker = koinInject<org.jellyfin.androidtv.ui.InteractionTrackerViewModel>()
	val lifecycle = LocalLifecycleOwner.current.lifecycle

	val youtubeTrailers = remember(item) { youtubeTrailerIds(item) }
	val hasTrailer = remember(item) { youtubeTrailers.isNotEmpty() || TrailerUtils.hasPlayableTrailers(context, item) }
	val buttons = remember(item, hasTrailer, collection) { infoButtons(item, hasTrailer, hasCollection = collection != null) }
	val castList = remember(item) { cast(item) }
	val rows = remember(item) { infoRows(item, LocalDateTime.now()) }
	val flags = remember(item) { mediaMarks(item) }

	var dialog by remember { mutableStateOf<PsyInfoDialog?>(null) }
	var playingTrailer by remember { mutableStateOf<List<String>?>(null) }
	var extras by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }

	val buttonFocus = remember(buttons.size) { List(buttons.size) { FocusRequester() } }
	val castFocus = remember(castList.size) { List(castList.size) { FocusRequester() } }
	val plotFocus = remember { FocusRequester() }
	val castState = rememberLazyListState()

	LaunchedEffect(item.id) { backgroundService.setBackground(item) }

	// Focus: first button on arrival, the remembered element after coming back from the player or a person page.
	val resumeTick by viewModel.resumeTick.collectAsState()
	val windowFocused = LocalWindowInfo.current.isWindowFocused
	LaunchedEffect(item.id, resumeTick, windowFocused) {
		if (!windowFocused || dialog != null) return@LaunchedEffect
		val target = restoreInfoFocus(viewModel.restoreTarget ?: viewModel.focus, buttons, castList.size)
		if (target is PsyInfoFocus.Cast) castState.scrollToItem(target.index)
		withFrameNanos { }
		runCatching {
			when (target) {
				is PsyInfoFocus.Button -> buttonFocus.getOrNull(buttons.indexOf(target.kind))?.requestFocus()
				is PsyInfoFocus.Cast -> castFocus[target.index].requestFocus()
				PsyInfoFocus.Plot -> plotFocus.requestFocus()
			}
		}
		viewModel.restoreHandled()
	}

	// As the upstream details page: the queue (following episodes, intros for a movie from the start) comes from getItemsToPlay.
	fun play(positionMs: Int, fromStart: Boolean) {
		playbackHelper.getItemsToPlay(context, item, fromStart && item.type == BaseItemKind.MOVIE, false, object : Response<List<BaseItemDto>>(lifecycle) {
			override fun onResponse(response: List<BaseItemDto>) {
				if (!isActive) return
				if (response.isEmpty()) return showNote(context, tr("Nichts zum Abspielen gefunden", "Nothing to play"))
				// As upstream: resets the "still watching" counter for the new queue.
				interactionTracker.notifyStartSession(item, response)
				playbackLauncher.launch(context, response, positionMs, false, 0, false)
			}

			override fun onError(exception: Exception) {
				Timber.w(exception, "Failed to load the items to play")
				if (isActive) showNote(context, noAnswer())
			}
		})
	}

	fun otherTrailer() {
		// YouTube trailers play inside the app; the YouTube app stays the fallback.
		if (youtubeTrailers.isNotEmpty()) {
			playingTrailer = youtubeTrailers
			return
		}
		val intent = TrailerUtils.getExternalTrailerIntent(context, item)
		try {
			if (intent != null) context.startActivity(intent) else showNote(context, tr("Trailer nicht gefunden", "Trailer not found"))
		} catch (error: ActivityNotFoundException) {
			Timber.w(error, "No app for the external trailer")
			showNote(context, tr("Keine App für diesen Trailer", "No app for this trailer"))
		}
	}

	fun trailer() {
		if ((item.localTrailerCount ?: 0) == 0) return otherTrailer()
		scope.launch {
			val trailers = runCatchingRequest { viewModel.localTrailers() }
				.onFailure { Timber.w(it, "Failed to load trailers") }
				.getOrDefault(emptyList())
			if (trailers.isNotEmpty()) playbackLauncher.launch(context, trailers, 0) else otherTrailer()
		}
	}

	fun press(button: PsyInfoButton) {
		when (button) {
		PsyInfoButton.RESUME -> play(resumeStartMs(item.userData?.playbackPositionTicks ?: 0, userPreferences[UserPreferences.resumeSubtractDuration].toIntOrNull() ?: 0), fromStart = false)
		PsyInfoButton.PLAY, PsyInfoButton.FROM_START -> play(0, fromStart = true)
		PsyInfoButton.TRAILER -> trailer()
		PsyInfoButton.MEDIA_DETAILS -> dialog = PsyInfoDialog.MEDIA
		PsyInfoButton.EXTRAS -> scope.launch {
			try {
				extras = viewModel.extras()
				if (extras.isNotEmpty()) dialog = PsyInfoDialog.EXTRAS else showNote(context, tr("Keine Extras gefunden", "No extras found"))
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Failed to load extras")
				showNote(context, noAnswer())
			}
		}
		PsyInfoButton.SAME_DIRECTOR -> {
			val director = item.people.orEmpty().firstOrNull { it.id == director(item) }
			if (director != null) navigationRepository.navigate(Destinations.psyLibrary(PsyLibraryLevel.Person(director.id), tr("Regie", "Director"), director.name))
		}
		PsyInfoButton.COLLECTION -> collection?.let { navigationRepository.navigate(Destinations.psyLibrary(PsyLibraryLevel.Collection(it.id), tr("Filme", "Movies"), it.name)) }
		PsyInfoButton.VERSIONS -> dialog = PsyInfoDialog.VERSIONS
		}
	}

	Box(
		modifier = Modifier
			.fillMaxSize()
			.onPreviewKeyEvent {
				if (it.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
				val code = it.key.nativeKeyCode
				when {
					opensContextMenu(code) -> {
						dialog = PsyInfoDialog.CONTEXT
						true
					}
					forwardsToKeyProcessor(code) -> activity != null && keyProcessor.handleKey(code, BaseItemDtoBaseRowItem(item), activity)
					else -> false
				}
			},
	) {
		// Header: clear logo left, title and genres centered, studio logo right
		val logo = item.itemImages[ImageType.LOGO] ?: item.parentImages[ImageType.LOGO]
		if (logo != null) {
			AsyncImage(
				url = logo.getUrl(api, maxHeight = 120),
				aspectRatio = 4f,
				scaleType = ImageView.ScaleType.FIT_START,
				modifier = Modifier.offset(x = 30.dp, y = 12.dp).width(200.dp).height(50.dp),
			)
		}
		Box(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, end = 30.dp).height(50.dp), contentAlignment = Alignment.CenterEnd) {
			PsyStudioLogo(item.studios?.mapNotNull { it.name }.orEmpty())
		}
		Column(
			modifier = Modifier.fillMaxWidth().padding(top = 13.dp, start = 245.dp, end = 245.dp),
			horizontalAlignment = Alignment.CenterHorizontally,
		) {
			val year = item.productionYear?.takeIf { item.type != BaseItemKind.EPISODE }?.let { " ($it)" }.orEmpty()
			Text(infoTitle(item) + year, color = PsyColors.text, fontSize = 24.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
			infoSubtitle(item)?.let { Text(it, color = PsyColors.mauve, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
		}

		// Poster (or still for an episode)
		Box(
			modifier = Modifier.offset(x = 30.dp, y = 75.dp).width(260.dp).height(390.dp).clip(RoundedCornerShape(6.dp)).background(PsyColors.surface0),
		) {
			val image = item.itemImages[ImageType.PRIMARY]
			if (image != null) {
				AsyncImage(
					url = image.getUrl(api, fillWidth = 520, fillHeight = 780),
					blurHash = image.blurHash,
					aspectRatio = 2f / 3f,
					scaleType = if (item.type == BaseItemKind.EPISODE) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP,
					modifier = Modifier.fillMaxSize(),
				)
			}
		}

		// Cast row
		PsyPanel(modifier = Modifier.offset(x = 310.dp, y = 75.dp).width(620.dp).height(165.dp)) {
			if (castList.isEmpty()) {
				Text(tr("Keine Besetzung", "No cast"), color = PsyColors.subtext0, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
			} else {
				LazyRow(state = castState, modifier = Modifier.fillMaxSize().padding(5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
					itemsIndexed(castList, key = { index, member -> "${member.id}-$index" }) { index, member ->
						PsyCastCard(
							member = member,
							modifier = Modifier.focusRequester(castFocus[index]),
							onFocus = { viewModel.focus = PsyInfoFocus.Cast(index) },
							onClick = { navigationRepository.navigate(Destinations.psyLibrary(PsyLibraryLevel.Person(member.id), tr("Schauspieler", "Actors"), member.name)) },
							onLongClick = { dialog = PsyInfoDialog.CONTEXT },
						)
					}
				}
			}
		}

		// Plot (OK = full text)
		PsyFocusPanel(
			modifier = Modifier
				.offset(x = 310.dp, y = 250.dp)
				.width(380.dp)
				.height(165.dp)
				.focusRequester(plotFocus)
				// The plot is wider than a cast card: geometry would pick the card above its middle (the second one).
				.focusProperties { castFocus.getOrNull(castState.firstVisibleItemIndex)?.let { up = it } },
			onFocus = { viewModel.focus = PsyInfoFocus.Plot },
			onClick = { dialog = PsyInfoDialog.PLOT },
			onLongClick = { dialog = PsyInfoDialog.CONTEXT },
		) { focused ->
			Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
				item.taglines?.firstOrNull()?.let { Text(it, color = if (focused) PsyColors.crust else PsyColors.mauve, fontSize = 12.sp, fontStyle = FontStyle.Italic, maxLines = 2, overflow = TextOverflow.Ellipsis) }
				PsyAutoScrollText(
					text = item.overview.orEmpty(),
					color = if (focused) PsyColors.crust else PsyColors.text,
					autoScroll = userPreferences[UserPreferences.plotAutoScroll],
				)
			}
		}

		// Data column
		PsyPanel(modifier = Modifier.offset(x = 700.dp, y = 250.dp).width(230.dp).height(165.dp)) {
			Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
				rows.forEach { row ->
					Row {
						Text("${row.label}: ", color = PsyColors.mauve, fontSize = 11.5.sp, maxLines = 1)
						Text(row.value, color = PsyColors.text, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
					}
				}
			}
		}

		// Buttons
		Row(
			modifier = Modifier.offset(x = 310.dp, y = 426.dp).width(620.dp).horizontalScroll(rememberScrollState()),
			horizontalArrangement = Arrangement.spacedBy(6.dp),
		) {
			buttons.forEachIndexed { index, button ->
				val detail = when (button) {
					PsyInfoButton.RESUME -> item.userData?.playbackPositionTicks?.let { tr("ab ${clock(it)}", "from ${clock(it)}") }
					PsyInfoButton.EXTRAS -> item.specialFeatureCount?.toString()
					PsyInfoButton.VERSIONS -> item.mediaSources?.size?.toString()
					else -> null
				}
				PsyInfoButtonView(
					icon = buttonIcon(button),
					label = buttonLabel(button),
					detail = detail,
					modifier = Modifier.focusRequester(buttonFocus[index]),
					onFocus = { viewModel.focus = PsyInfoFocus.Button(button) },
					onClick = { press(button) },
					onLongClick = { dialog = PsyInfoDialog.CONTEXT },
				)
			}
		}

		// Footer: hint and media flags
		Row(
			modifier = Modifier
				.align(Alignment.BottomCenter)
				.fillMaxWidth()
				.height(32.dp)
				.background(PsyColors.crust.copy(alpha = 0.9f))
				.padding(horizontal = 24.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(7.dp),
		) {
			Text(tr("Hoch: Beschreibung und Schauspieler · OK auf Beschreibung: ganzer Text", "Up: plot and cast · OK on plot: full text"), color = PsyColors.subtext0, fontSize = 11.sp)
			Spacer(Modifier.weight(1f))
			PsyMarks(flags)
		}
	}

	playingTrailer?.let { ids ->
		PsyTrailerDialog(
			videoIds = ids,
			title = "${tr("Trailer", "Trailer")} · ${item.name.orEmpty()}",
			onDismiss = { playingTrailer = null },
			// Only on request: switching apps unasked leaves the remote far from PsyFinity.
			onOpenInYouTube = { id ->
				playingTrailer = null
				try {
					context.startActivity(TrailerUtils.getExternalTrailerIntent("https://www.youtube.com/watch?v=$id"))
				} catch (error: ActivityNotFoundException) {
					Timber.w(error, "No app for the external trailer")
				}
			},
		)
	}

	when (dialog) {
		PsyInfoDialog.PLOT -> PsyTextDialog(title = item.name.orEmpty(), lines = listOfNotNull(item.taglines?.firstOrNull()) + textChunks(item.overview.orEmpty()), onDismiss = { dialog = null })
		PsyInfoDialog.MEDIA -> PsyTextDialog(title = tr("Mediendetails", "Media details"), lines = mediaDetailLines(item), onDismiss = { dialog = null })
		PsyInfoDialog.EXTRAS -> PsyPickDialog(
			title = "Extras",
			entries = extras.map { it.name.orEmpty() },
			onPick = { index ->
				dialog = null
				extras.getOrNull(index)?.let { extra -> activity?.let { playbackHelper.retrieveAndPlay(listOf(extra.id), false, 0L, null, it) } }
			},
			onDismiss = { dialog = null },
		)
		PsyInfoDialog.VERSIONS -> {
			val versions = item.mediaSources.orEmpty()
			PsyPickDialog(
				title = tr("Versionen", "Versions"),
				entries = versions.map { listOfNotNull(it.name, it.container?.uppercase()).joinToString(" · ") },
				checked = versions.indexOfFirst { it.id == item.id.toString().replace("-", "") }.coerceAtLeast(0),
				onPick = { index ->
					dialog = null
					versions.getOrNull(index)?.id?.let { runCatching { it.toUUID() }.getOrNull() }?.let(viewModel::switchVersion)
				},
				onDismiss = { dialog = null },
			)
		}
		PsyInfoDialog.CONTEXT -> PsyContextMenu(
			item = item,
			inContinueList = false,
			isFile = false,
			withDetails = false,
			scope = scope,
			onDismiss = { dialog = null },
			onChanged = { viewModel.onReturned() },
		)
		null -> Unit
	}
}

@Composable
private fun PsyCastCard(member: PsyCastMember, modifier: Modifier, onFocus: () -> Unit, onClick: () -> Unit, onLongClick: () -> Unit) {
	val api = koinInject<ApiClient>()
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
			val image = member.image
			if (image != null) {
				AsyncImage(
					url = image.getUrl(api, fillWidth = 220, fillHeight = 220),
					blurHash = image.blurHash,
					aspectRatio = 1f,
					scaleType = ImageView.ScaleType.CENTER_CROP,
					modifier = Modifier.fillMaxSize(),
				)
			} else {
				Image(imageVector = PsyIcons.user, contentDescription = null, colorFilter = ColorFilter.tint(PsyColors.overlay0), modifier = Modifier.size(36.dp))
			}
		}
		Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
			Text(member.name, color = if (focused) PsyColors.crust else PsyColors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
			member.role?.let { Text(it, color = if (focused) PsyColors.mantle else PsyColors.subtext0, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
		}
	}
}

@Composable
private fun PsyInfoButtonView(icon: ImageVector, label: String, detail: String?, modifier: Modifier, onFocus: () -> Unit, onClick: () -> Unit, onLongClick: () -> Unit) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	LaunchedEffect(focused) { if (focused) onFocus() }
	val color = if (focused) PsyColors.crust else PsyColors.text
	Column(
		modifier = modifier
			.width(83.dp)
			.height(64.dp)
			.clip(RoundedCornerShape(5.dp))
			.background(if (focused) PsyColors.mauve else PsyColors.panel)
			.combinedClickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick, onLongClick = onLongClick),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.Center,
	) {
		Image(imageVector = icon, contentDescription = null, colorFilter = ColorFilter.tint(color), modifier = Modifier.size(16.dp))
		Text(label, color = color, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
		detail?.let { Text(it, color = if (focused) PsyColors.mantle else PsyColors.subtext0, fontSize = 9.sp, maxLines = 1) }
	}
}

@Composable
private fun PsyFocusPanel(modifier: Modifier, onFocus: () -> Unit, onClick: () -> Unit, onLongClick: () -> Unit, content: @Composable (Boolean) -> Unit) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	LaunchedEffect(focused) { if (focused) onFocus() }
	Box(
		modifier = modifier
			.clip(RoundedCornerShape(6.dp))
			.background(if (focused) PsyColors.mauve else PsyColors.panel)
			.combinedClickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick, onLongClick = onLongClick),
	) { content(focused) }
}

@Composable
private fun PsyTextDialog(title: String, lines: List<String>, onDismiss: () -> Unit) {
	// Something to focus (and to close with OK) even when the server sent nothing.
	val lines = lines.ifEmpty { listOf(tr("Keine Angaben", "No details")) }
	val focus = remember { FocusRequester() }
	Dialog(onDismissRequest = onDismiss) {
		Column(modifier = Modifier.width(520.dp).clip(RoundedCornerShape(6.dp)).background(PsyColors.mantle)) {
			Text(title, color = PsyColors.text, fontSize = 15.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium, modifier = Modifier.fillMaxWidth().background(PsyColors.surface0).padding(horizontal = 16.dp, vertical = 11.dp))
			// The list itself takes the focus, so up and down scroll long texts.
			LazyColumn(modifier = Modifier.height(320.dp).padding(horizontal = 6.dp, vertical = 6.dp)) {
				itemsIndexed(lines) { index, line ->
					// Whole text, several lines; every paragraph is focusable so the list scrolls with up and down.
					Text(
						line,
						color = PsyColors.text,
						fontSize = 13.sp,
						lineHeight = 19.sp,
						modifier = Modifier
							.fillMaxWidth()
							.then(if (index == 0) Modifier.focusRequester(focus) else Modifier)
							.combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
							.padding(horizontal = 10.dp, vertical = 6.dp),
					)
				}
			}
		}
	}
	LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
private fun PsyPickDialog(title: String, entries: List<String>, onPick: (Int) -> Unit, onDismiss: () -> Unit, checked: Int = -1) {
	val focus = remember { FocusRequester() }
	Dialog(onDismissRequest = onDismiss) {
		Column(modifier = Modifier.width(360.dp).clip(RoundedCornerShape(6.dp)).background(PsyColors.mantle).padding(bottom = 5.dp)) {
			Text(title, color = PsyColors.text, fontSize = 15.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium, modifier = Modifier.fillMaxWidth().background(PsyColors.surface0).padding(horizontal = 14.dp, vertical = 11.dp))
			Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
				entries.forEachIndexed { index, entry ->
					PsyListRow(
						headline = entry,
						onClick = { onPick(index) },
						modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 2.dp).then(if (index == checked.coerceAtLeast(0)) Modifier.focusRequester(focus) else Modifier),
						leading = if (checked >= 0) { focused ->
							Box(modifier = Modifier.size(12.dp), contentAlignment = Alignment.Center) {
								if (index == checked) Image(imageVector = PsyIcons.check, contentDescription = null, colorFilter = ColorFilter.tint(if (focused) PsyColors.crust else PsyColors.green), modifier = Modifier.size(12.dp))
							}
						} else null,
					)
				}
			}
		}
	}
	LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
