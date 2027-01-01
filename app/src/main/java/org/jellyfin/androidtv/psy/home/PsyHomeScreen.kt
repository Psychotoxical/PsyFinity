package org.jellyfin.androidtv.psy.home

import org.jellyfin.androidtv.psy.components.tr
import android.view.KeyEvent
import android.widget.ImageView
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.key
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.foundation.Image
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.psy.components.PsyClock
import org.jellyfin.androidtv.psy.components.PsyContextMenu
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.seerr.PsySeerrClient
import org.jellyfin.androidtv.psy.seerr.PSY_WISH_CHECK_MS
import org.jellyfin.androidtv.psy.seerr.PsyWishWatch
import org.jellyfin.androidtv.psy.components.PsyNewDot
import org.jellyfin.androidtv.psy.components.PsyListRow
import org.jellyfin.androidtv.psy.components.PsyPanel
import org.jellyfin.androidtv.psy.components.PsyWordmark
import org.jellyfin.androidtv.psy.player.PsyMiniPlayer
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.update.PsyUpdateDialog
import org.jellyfin.androidtv.psy.update.PsyUpdater
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.psy.library.menuDestinationLevel
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.settings.compat.SettingsViewModel
import org.jellyfin.androidtv.util.KeyProcessor
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemBackdropImages
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.androidtv.util.apiclient.parentBackdropImages
import org.jellyfin.androidtv.util.apiclient.seriesThumbImage
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel

private enum class PsyHomeTarget { NONE, CONTINUE, LATEST }

/** Keys a list line hands to the upstream KeyProcessor: the play keys, as upstream does. */
fun forwardsToKeyProcessor(code: Int): Boolean = code in setOf(
	KeyEvent.KEYCODE_MEDIA_PLAY,
	KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
)

/** The menu key opens the Psy context menu, like a long press on OK. */
fun opensContextMenu(code: Int): Boolean = code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_BUTTON_Y

@Composable
fun PsyHomeScreen(viewModel: PsyHomeViewModel) {
	val state by viewModel.state.collectAsState()
	val navigationRepository = koinInject<NavigationRepository>()
	val backgroundService = koinInject<BackgroundService>()
	val keyProcessor = koinInject<KeyProcessor>()
	val settingsViewModel = koinActivityViewModel<SettingsViewModel>()
	val activity = LocalActivity.current as? FragmentActivity
	val scope = rememberCoroutineScope()

	val menu = when (val current = state) {
		is PsyHomeState.Ready -> current.data.menu
		is PsyHomeState.Failed -> current.menu
		PsyHomeState.Loading -> emptyList()
	}
	val continueLines = (state as? PsyHomeState.Ready)?.data?.continueWatching.orEmpty()
	val latestLines = (state as? PsyHomeState.Ready)?.data?.latest.orEmpty()

	var selectedMenu by rememberSaveable { mutableIntStateOf(0) }
	// Keep the selection inside the menu, e.g. when a library disappeared on the server.
	val menuIndex = selectedMenu.coerceIn(0, (menu.size - 1).coerceAtLeast(0))
	var powerMenuOpen by remember { mutableStateOf(false) }
	var contextLine by remember { mutableStateOf<Pair<PsyHomeList, BaseItemDto>?>(null) }
	val menuFocus = remember { FocusRequester() }
	// Wishes (Seerr) below the libraries, once switched on in the settings.
	val seerr = koinInject<PsySeerrClient>()
	val wishesFocus = remember { FocusRequester() }
	val wishWatch = koinInject<PsyWishWatch>()
	val wishesTick by viewModel.resumeTick.collectAsState()
	// The settings lie over the home screen without leaving it: closing them re-reads the switch.
	val settingsShown by settingsViewModel.visible.collectAsState()
	val wishesShown = remember(state, wishesTick, settingsShown) { seerr.enabled }
	val wishNews by wishWatch.news.collectAsState()
	LaunchedEffect(wishesShown, wishesTick, settingsShown) {
		while (true) {
			wishWatch.check()
			if (!wishesShown) break
			delay(PSY_WISH_CHECK_MS)
		}
	}
	val continueFocus = remember { FocusRequester() }
	val latestFocus = remember { FocusRequester() }
	val rightTarget = when {
		continueLines.isNotEmpty() -> PsyHomeTarget.CONTINUE
		latestLines.isNotEmpty() -> PsyHomeTarget.LATEST
		else -> PsyHomeTarget.NONE
	}

	val lineFocus = remember { mutableMapOf<Pair<PsyHomeList, java.util.UUID>, FocusRequester>() }
	val tileFocus = remember { List(PSY_HOME_TILE_COUNT) { FocusRequester() } }
	fun lineRequester(list: PsyHomeList, item: BaseItemDto) = lineFocus.getOrPut(list to item.id) { FocusRequester() }

	// Put the focus back where it was (menu entry or list line), or on the first menu entry.
	// Keyed on the lists only: the menu counters arriving later must not pull the focus away.
	// Also re-run when the window gets its focus back (e.g. after the player closes).
	val windowFocused = LocalWindowInfo.current.isWindowFocused
	// The view is kept while another screen is shown, so coming back re-runs this only via the resume tick.
	val resumeTick by viewModel.resumeTick.collectAsState()
	val focusKey = listOf(
		state::class,
		menu.map { it.view.id },
		continueLines.map { it.item.id } + latestLines.map { it.item.id },
		windowFocused,
		resumeTick,
	)
	LaunchedEffect(focusKey) {
		if (!windowFocused) return@LaunchedEffect
		val current = state
		val target = when (current) {
			is PsyHomeState.Ready -> restoreFocus(viewModel.restoreTarget ?: viewModel.focus, current.data, viewModel.previousData)
			is PsyHomeState.Failed -> PsyHomeFocus.Menu(0)
			PsyHomeState.Loading -> return@LaunchedEffect
		}
		if (menu.isEmpty() && target is PsyHomeFocus.Menu) return@LaunchedEffect
		// The view is not focusable yet in the very first frame after coming back from another screen.
		if (target is PsyHomeFocus.Menu) selectedMenu = target.index
		// Next frame: the view is focusable again and menuFocus sits on the newly selected entry.
		withFrameNanos { }
		runCatching {
			when (target) {
				is PsyHomeFocus.Menu -> menuFocus.requestFocus()
				is PsyHomeFocus.Line -> lineFocus[target.list to target.itemId]?.requestFocus() ?: menuFocus.requestFocus()
				is PsyHomeFocus.Tile -> tileFocus[target.index].requestFocus()
				PsyHomeFocus.Wishes -> if (wishesShown) wishesFocus.requestFocus() else menuFocus.requestFocus()
			}
		}
		viewModel.restoreHandled()
	}

	// Back on the home screen: focus goes to the selected menu entry, the app stays open.
	val menuFocusPending by viewModel.menuFocusPending.collectAsState()
	LaunchedEffect(menuFocusPending) {
		if (!menuFocusPending) return@LaunchedEffect
		if (menu.isNotEmpty()) runCatching { menuFocus.requestFocus() }
		viewModel.menuFocusHandled()
	}

	fun openItem(item: BaseItemDto) = navigationRepository.navigate(Destinations.psyOpen(item))
	fun playKey(event: androidx.compose.ui.input.key.KeyEvent, item: BaseItemDto): Boolean {
		if (event.type != KeyEventType.KeyUp) return false
		val code = event.key.nativeKeyCode
		if (opensContextMenu(code)) {
			val list = (viewModel.focus as? PsyHomeFocus.Line)?.list ?: PsyHomeList.LATEST
			contextLine = list to item
			return true
		}
		if (!forwardsToKeyProcessor(code)) return false
		return activity != null && keyProcessor.handleKey(code, BaseItemDtoBaseRowItem(item), activity)
	}

	Box(modifier = Modifier.fillMaxSize()) {
		Row(modifier = Modifier.fillMaxSize()) {
			// Main menu
			Column(
				modifier = Modifier
					.width(235.dp)
					.fillMaxHeight()
					.background(PsyColors.crust.copy(alpha = 0.92f))
					.padding(top = 20.dp),
			) {
				PsyWordmark(modifier = Modifier.padding(start = 22.dp, bottom = 12.dp), height = 37)
				Row(
					modifier = Modifier.keepFocusFrom(FocusDirection.Up).padding(start = 22.dp, bottom = 16.dp),
					horizontalArrangement = Arrangement.spacedBy(9.dp),
				) {
					val onTileFocus: (Int) -> Unit = { viewModel.focus = PsyHomeFocus.Tile(it) }
					PsyIconTile(PsyIcons.power, tr("Aus", "Off"), tileFocus[0], { onTileFocus(0) }) { powerMenuOpen = true }
					PsyIconTile(PsyIcons.settings, tr("Einstellungen", "Settings"), tileFocus[1], { onTileFocus(1) }) { settingsViewModel.show() }
					PsyIconTile(PsyIcons.search, tr("Suche", "Search"), tileFocus[2], { onTileFocus(2) }) { navigationRepository.navigate(Destinations.psySearch()) }
				}
				PsyMenuScroll(modifier = Modifier.weight(1f)) {
					menu.forEachIndexed { index, entry ->
						PsyMenuItem(
							entry = entry,
							selected = index == menuIndex,
							modifier = Modifier
								.then(if (index == menuIndex) Modifier.focusRequester(menuFocus) else Modifier)
								.focusProperties {
									right = when (rightTarget) {
										PsyHomeTarget.CONTINUE -> continueFocus
										PsyHomeTarget.LATEST -> latestFocus
										PsyHomeTarget.NONE -> FocusRequester.Cancel
									}
								},
							onFocus = {
								selectedMenu = index
								viewModel.focus = PsyHomeFocus.Menu(index)
							},
							onClick = {
								navigationRepository.navigate(Destinations.psyLibrary(menuDestinationLevel(entry), entry.label))
							},
						)
					}
					if (wishesShown && menu.isNotEmpty()) {
						PsyMenuLine(
							icon = PsyIcons.heart,
							label = tr("Wünsche", "Wishes"),
							summary = null,
							news = wishNews.any,
							selected = false,
							modifier = Modifier
								.focusRequester(wishesFocus)
								.focusProperties {
									right = when (rightTarget) {
										PsyHomeTarget.CONTINUE -> continueFocus
										PsyHomeTarget.LATEST -> latestFocus
										PsyHomeTarget.NONE -> FocusRequester.Cancel
									}
								},
							onFocus = { viewModel.focus = PsyHomeFocus.Wishes },
							onClick = { navigationRepository.navigate(Destinations.psyWishes()) },
						)
					}
				}
				// Music keeps playing after leaving the album: pause and stop from here (design 27).
				PsyMiniPlayer(
					modifier = Modifier.keepFocusFrom(FocusDirection.Down).padding(start = 10.dp, end = 10.dp, bottom = 14.dp),
					onStopped = { runCatching { menuFocus.requestFocus() } },
				)
			}

			// Lists
			Row(
				modifier = Modifier
					.weight(1f)
					.fillMaxHeight()
					.padding(start = 25.dp, end = 24.dp, top = 70.dp, bottom = 30.dp),
				horizontalArrangement = Arrangement.spacedBy(16.dp),
			) {
				val failed = state is PsyHomeState.Failed
				PsyHomeColumn(
					title = tr("Weiterschauen", "Continue watching"),
					lines = continueLines,
					emptyText = if (failed) tr("Gerade nicht erreichbar", "Not reachable right now") else tr("Nichts angefangen", "Nothing started"),
					firstFocus = continueFocus,
					leftFocus = menuFocus,
					rightFocus = if (latestLines.isNotEmpty()) latestFocus else FocusRequester.Cancel,
					requesterFor = { lineRequester(PsyHomeList.CONTINUE, it) },
					onFocusItem = {
						viewModel.focus = PsyHomeFocus.Line(PsyHomeList.CONTINUE, it.id)
						backgroundService.setBackground(it)
					},
					onClick = ::openItem,
					onLongClick = { contextLine = PsyHomeList.CONTINUE to it },
					onKey = ::playKey,
					modifier = Modifier.weight(1f),
				)
				PsyHomeColumn(
					title = tr("Neu hinzugefügt", "Recently added"),
					lines = latestLines,
					emptyText = if (failed) tr("Gerade nicht erreichbar", "Not reachable right now") else tr("Nichts Neues", "Nothing new"),
					firstFocus = latestFocus,
					leftFocus = if (continueLines.isNotEmpty()) continueFocus else menuFocus,
					rightFocus = FocusRequester.Cancel,
					requesterFor = { lineRequester(PsyHomeList.LATEST, it) },
					onFocusItem = {
						viewModel.focus = PsyHomeFocus.Line(PsyHomeList.LATEST, it.id)
						backgroundService.setBackground(it)
					},
					onClick = ::openItem,
					onLongClick = { contextLine = PsyHomeList.LATEST to it },
					onKey = ::playKey,
					modifier = Modifier.weight(1f),
				)
			}
		}

		PsyClock(modifier = Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 24.dp))

		if (state is PsyHomeState.Failed) {
			Text(
				text = tr("Gerade nicht erreichbar. Zurück und erneut öffnen lädt neu.", "Not reachable right now. Go back and open again to reload."),
				color = PsyColors.subtext0,
				fontSize = 11.sp,
				modifier = Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 10.dp),
			)
		}

		// A newer PsyFinity on GitHub: offered once per start, "Later" hides it until the next one.
		val updater = koinInject<PsyUpdater>()
		val updateState by updater.state.collectAsState()
		var updateHidden by remember { mutableStateOf(updater.dismissed) }
		LaunchedEffect(Unit) { updater.check() }
		if (!updateHidden) PsyUpdateDialog(updater, updateState, onDismiss = {
			updater.dismissed = true
			updateHidden = true
		})

		if (powerMenuOpen) {
			PsyPowerMenu(onDismiss = { powerMenuOpen = false })
		}

		contextLine?.let { (list, item) ->
			PsyContextMenu(
				item = item,
				inContinueList = list == PsyHomeList.CONTINUE,
				isFile = false,
				scope = scope,
				onDismiss = { contextLine = null },
				onChanged = { viewModel.refresh(reloadSummaries = true) },
			)
		}

		val exitConfirm by viewModel.exitConfirm.collectAsState()
		if (exitConfirm) {
			PsyExitConfirm(onDismiss = { viewModel.dismissExitConfirm() })
		}
	}
}

@Composable
private fun PsyIconTile(icon: ImageVector, label: String, focusRequester: FocusRequester, onFocus: () -> Unit, onClick: () -> Unit) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	LaunchedEffect(focused) { if (focused) onFocus() }
	Box(
		modifier = Modifier
			.focusRequester(focusRequester)
			.size(35.dp)
			.clip(RoundedCornerShape(6.dp))
			.background(if (focused) PsyColors.mauve else PsyColors.surface0)
			.clickable(interactionSource = interactionSource, indication = null, onClickLabel = label, onClick = onClick),
		contentAlignment = Alignment.Center,
	) {
		Image(
			imageVector = icon,
			contentDescription = label,
			colorFilter = ColorFilter.tint(if (focused) PsyColors.crust else PsyColors.subtext0),
			modifier = Modifier.size(17.dp),
		)
	}
}

@Composable
private fun PsyMenuItem(
	entry: PsyMenuEntry,
	selected: Boolean,
	onFocus: () -> Unit,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val icon = when (entry.kind) {
		PsyMenuKind.MOVIES -> PsyIcons.film
		PsyMenuKind.SHOWS -> PsyIcons.tv
		PsyMenuKind.MUSIC -> PsyIcons.music
		PsyMenuKind.OTHER -> PsyIcons.folder
	}
	PsyMenuLine(icon, entry.label, entry.summary, selected, onFocus, onClick, modifier)
}

@Composable
private fun PsyMenuLine(
	icon: ImageVector,
	label: String,
	summary: String?,
	selected: Boolean,
	onFocus: () -> Unit,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
	news: Boolean = false,
) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	LaunchedEffect(focused) { if (focused) onFocus() }
	val textColor = when {
		focused -> PsyColors.crust
		selected -> PsyColors.text
		else -> PsyColors.subtext0
	}
	val iconColor = when {
		focused -> PsyColors.crust
		selected -> PsyColors.mauve
		else -> PsyColors.overlay0
	}

	Row(
		modifier = modifier
			.fillMaxWidth()
			.height(PSY_MENU_LINE_HEIGHT)
			.background(if (focused) PsyColors.mauve else PsyColors.crust.copy(alpha = 0f))
			.clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
			.padding(horizontal = 22.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(13.dp),
	) {
		Image(imageVector = icon, contentDescription = null, colorFilter = ColorFilter.tint(iconColor), modifier = Modifier.size(21.dp))
		Column {
			Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
				Text(label, color = textColor, fontSize = 19.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
				if (news) PsyNewDot()
			}
			if (focused && summary != null) {
				Text(summary, color = PsyColors.mantle, fontSize = 11.sp, fontFamily = PsyType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
			}
		}
	}
}

@Composable
private fun PsyHomeColumn(
	title: String,
	lines: List<PsyHomeLine>,
	emptyText: String,
	firstFocus: FocusRequester,
	leftFocus: FocusRequester,
	rightFocus: FocusRequester,
	requesterFor: (BaseItemDto) -> FocusRequester,
	onFocusItem: (BaseItemDto) -> Unit,
	onClick: (BaseItemDto) -> Unit,
	onLongClick: (BaseItemDto) -> Unit,
	onKey: (androidx.compose.ui.input.key.KeyEvent, BaseItemDto) -> Boolean,
	modifier: Modifier = Modifier,
) {
	PsyPanel(modifier = modifier.fillMaxHeight()) {
		Column(modifier = Modifier.padding(vertical = 10.dp)) {
			Text(
				text = title,
				color = PsyColors.text,
				fontSize = 16.sp,
				fontFamily = PsyType.display,
				fontWeight = FontWeight.Medium,
				modifier = Modifier.padding(start = 14.dp, bottom = 5.dp),
			)
			if (lines.isEmpty()) {
				Text(emptyText, color = PsyColors.subtext0, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
			} else {
				// At most PSY_HOME_LIST_LIMIT lines: a plain scrolling column keeps every line focusable for restoring.
				Column(
					modifier = Modifier
						.fillMaxWidth()
						.verticalScroll(rememberScrollState())
						.padding(horizontal = 5.dp),
				) {
					lines.forEachIndexed { index, line ->
						key(line.item.id) {
							PsyListRow(
								headline = line.title,
								supporting = line.detail,
								onClick = { onClick(line.item) },
								onLongClick = { onLongClick(line.item) },
								onFocus = { onFocusItem(line.item) },
								modifier = Modifier
									.fillMaxWidth()
									.then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
									.focusRequester(requesterFor(line.item))
									.focusProperties {
										left = leftFocus
										right = rightFocus
									}
									.onPreviewKeyEvent { onKey(it, line.item) },
								leading = { PsyThumb(line) },
							)
						}
					}
				}
			}
		}
	}
}

@Composable
private fun PsyThumb(line: PsyHomeLine) {
	val api = koinInject<ApiClient>()
	val item = line.item
	val image = when (item.type) {
		BaseItemKind.EPISODE -> item.itemImages[ImageType.PRIMARY] ?: item.seriesThumbImage
		else -> item.itemImages[ImageType.THUMB] ?: item.itemBackdropImages.firstOrNull() ?: item.parentBackdropImages.firstOrNull()
			?: item.itemImages[ImageType.PRIMARY]
	}
	Box(
		modifier = Modifier
			.width(60.dp)
			.height(34.dp)
			.clip(RoundedCornerShape(3.dp))
			.background(PsyColors.surface0),
	) {
		if (image != null) {
			AsyncImage(
				url = image.getUrl(api, fillWidth = 240, fillHeight = 136),
				blurHash = image.blurHash,
				aspectRatio = 16f / 9f,
				scaleType = ImageView.ScaleType.CENTER_CROP,
				modifier = Modifier.fillMaxSize(),
			)
		}
		val progress = line.progress
		if (progress != null) {
			Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(PsyColors.crust.copy(alpha = 0.6f)))
			Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(progress).height(3.dp).background(PsyColors.mauve))
		}
	}
	Spacer(Modifier.width(2.dp))
}
