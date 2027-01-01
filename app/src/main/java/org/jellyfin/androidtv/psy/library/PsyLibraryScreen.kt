package org.jellyfin.androidtv.psy.library

import org.jellyfin.androidtv.psy.components.tr
import android.widget.ImageView
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.psy.components.PsyAutoScrollText
import org.jellyfin.androidtv.psy.components.PsyFlag
import org.jellyfin.androidtv.psy.components.PsyMarks
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.components.PsyListRow
import org.jellyfin.androidtv.psy.components.PsyPanel
import org.jellyfin.androidtv.psy.components.PsyTopBar
import org.jellyfin.androidtv.psy.home.forwardsToKeyProcessor
import org.jellyfin.androidtv.psy.home.opensContextMenu
import org.jellyfin.androidtv.psy.components.PsyContextMenu
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.util.KeyProcessor
import org.jellyfin.androidtv.util.PlaybackHelper
import org.jellyfin.androidtv.ui.composable.rememberQueueEntry
import org.jellyfin.androidtv.ui.playback.PlaybackLauncher
import org.jellyfin.playback.core.PlaybackManager
import org.jellyfin.playback.jellyfin.queue.baseItem
import org.jellyfin.androidtv.util.apiclient.albumPrimaryImage
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.androidtv.util.apiclient.seriesPrimaryImage
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.koin.compose.koinInject

private const val BACKGROUND_DELAY_MS = 250L
private const val LETTER_JUMP_DELAY_MS = 120L

/** Path in the top bar, e.g. "Filme / Titel", "Serien / Leuchtfeuer", "Leuchtfeuer / Staffel 3". */
fun libraryCrumb(level: PsyLibraryLevel, label: String, parentName: String?, sort: PsyLibrarySort): String = when (level) {
	is PsyLibraryLevel.Movies, is PsyLibraryLevel.Shows, is PsyLibraryLevel.Files -> "$label / ${sort.label}"
	is PsyLibraryLevel.Collection, is PsyLibraryLevel.Seasons, is PsyLibraryLevel.Person -> "$label / ${parentName.orEmpty()}"
	is PsyLibraryLevel.Episodes -> "${parentName.orEmpty()} / $label"
	is PsyLibraryLevel.Artists -> tr("$label / Interpreten", "$label / Artists")
	is PsyLibraryLevel.Albums, is PsyLibraryLevel.Songs, is PsyLibraryLevel.Genres, is PsyLibraryLevel.Playlists -> "$label / ${areaLabel(level)}"
	is PsyLibraryLevel.ArtistAlbums, is PsyLibraryLevel.AlbumTracks, is PsyLibraryLevel.GenreAlbums, is PsyLibraryLevel.PlaylistTracks -> "$label / ${parentName.orEmpty()}"
	is PsyLibraryLevel.Folder -> if (level.folder == level.view) tr("$label / Ordner", "$label / Folders") else "$label / ${parentName.orEmpty()}"
}

/** "Sortiert nach: Titel"; collections are always ordered by year, episodes and seasons by number. */
fun sortCaption(level: PsyLibraryLevel, sort: PsyLibrarySort): String = when (level) {
	is PsyLibraryLevel.Collection -> tr("Nach Jahr", "By year")
	is PsyLibraryLevel.Seasons -> tr("Staffeln", "Seasons")
	is PsyLibraryLevel.Episodes -> tr("Folgen", "Episodes")
	is PsyLibraryLevel.Person -> tr("In deiner Sammlung", "In your library")
	is PsyLibraryLevel.Artists -> tr("Nach Name", "By name")
	is PsyLibraryLevel.ArtistAlbums -> tr("Alben nach Jahr", "Albums by year")
	is PsyLibraryLevel.AlbumTracks -> tr("Titel", "Tracks")
	is PsyLibraryLevel.Genres -> tr("Nach Name", "By name")
	is PsyLibraryLevel.GenreAlbums -> tr("Alben nach Name", "Albums by name")
	is PsyLibraryLevel.Playlists -> tr("Nach Name", "By name")
	is PsyLibraryLevel.PlaylistTracks -> tr("In Listen-Reihenfolge", "In playlist order")
	is PsyLibraryLevel.Folder -> tr("Ordner zuerst, dann nach Name", "Folders first, then by name")
	else -> tr("Sortiert nach: ${sort.label}", "Sorted by: ${sort.label}")
}

/** "Ungesehen", tr("Favoriten", "Favorites") in the top bar when a filter is active. */
fun filterCaption(filter: PsyLibraryFilter): String? = listOfNotNull(
	filter.played?.let(::playedFilterLabel),
	tr("Favoriten", "Favorites").takeIf { filter.favoritesOnly },
).takeIf { it.isNotEmpty() }?.joinToString(", ")

@Composable
fun PsyLibraryScreen(
	viewModel: PsyLibraryViewModel,
	level: PsyLibraryLevel,
	label: String,
	parentName: String?,
) {
	val state by viewModel.state.collectAsState()
	val details by viewModel.focusedDetails.collectAsState()
	val person by viewModel.person.collectAsState()
	val navigationRepository = koinInject<NavigationRepository>()
	val backgroundService = koinInject<BackgroundService>()
	val keyProcessor = koinInject<KeyProcessor>()
	val playbackHelper = koinInject<PlaybackHelper>()
	val userPreferences = koinInject<UserPreferences>()
	val playbackLauncher = koinInject<PlaybackLauncher>()
	val playbackManager = koinInject<PlaybackManager>()
	val playingEntry by rememberQueueEntry(playbackManager)
	val playingId = playingEntry?.baseItem?.id
	val activity = LocalActivity.current as? FragmentActivity

	var optionsOpen by remember { mutableStateOf(false) }
	var contextItem by remember { mutableStateOf<PsyLibraryLine?>(null) }
	// The letters at the right edge: open, the chosen letter, and the letter of every line in the whole list (null while loading).
	var railOpen by remember { mutableStateOf(false) }
	var railLetter by remember { mutableStateOf<Char?>(null) }
	var letters by remember { mutableStateOf<List<Char>?>(null) }
	val letterStarts = remember(letters) { letterIndex(letters.orEmpty()) }
	var holdJob by remember { mutableStateOf<Job?>(null) }
	val scope = rememberCoroutineScope()
	LaunchedEffect(level) { viewModel.start(level) }

	val ready = state as? PsyLibraryState.Ready
	val lines = ready?.lines.orEmpty()
	var focused by remember { mutableIntStateOf(viewModel.focusedIndex) }
	val focusedLine = lines.getOrNull(focused)
	val listState = rememberLazyListState(initialFirstVisibleItemIndex = (viewModel.focusedIndex - 5).coerceAtLeast(0))
	val currentView by viewModel.view.collectAsState()
	// Grids (Wall, InfoWall, Banner) have their own scroll state; lists and rows share listState.
	val gridState = rememberLazyGridState(initialFirstVisibleItemIndex = viewModel.focusedIndex)
	val rowFocus = remember { mutableMapOf<Int, FocusRequester>() }
	fun requester(index: Int) = rowFocus.getOrPut(index) { FocusRequester() }
	val root = remember(lines.size) { if (level is PsyLibraryLevel.Files) libraryRoot(lines.mapNotNull { it.item.path }) else null }

	// Restore the focused line after coming back (details, playback, deeper level) or once the first page arrives.
	// Runs on every resume (the view is kept while detached) and when the first page arrives.
	// The target was captured on resume, before Android put its initial focus on the first line.
	val resumeTick by viewModel.resumeTick.collectAsState()
	val windowFocused = LocalWindowInfo.current.isWindowFocused
	LaunchedEffect(lines.isNotEmpty(), windowFocused, resumeTick) {
		// While the side menu is open the focus stays there, even when a changed sort reloads the list.
		if (lines.isEmpty() || !windowFocused || optionsOpen || railOpen) return@LaunchedEffect
		// Only when a line waits for its focus: a window focus change or a quiet reload while scrolling must not
		// pull the focus back to an index that lags behind the real one.
		val index = viewModel.pendingRestore()?.coerceIn(0, lines.size - 1) ?: return@LaunchedEffect
		if (currentView.columns > 1) {
			val shown = gridState.layoutInfo.visibleItemsInfo.let { if (it.isEmpty()) IntRange.EMPTY else it.first().index..it.last().index }
			if (index !in shown) gridState.scrollToItem(index)
		} else {
			val shown = listState.layoutInfo.visibleItemsInfo.let { if (it.isEmpty()) IntRange.EMPTY else it.first().index..it.last().index }
			restoreScrollTarget(index, shown)?.let { listState.scrollToItem(if (currentView.row) index else it) }
		}
		withFrameNanos { }
		runCatching { requester(index).requestFocus() }
		// From now on the live focus counts: a dialog closing (window focus) must not jump back.
		viewModel.restoreHandled()
	}

	// Empty or failed list: focus the first offered action, so the side menu stays reachable.
	val emptyFocus = remember { FocusRequester() }
	val actions = emptyActions(state)
	LaunchedEffect(actions, windowFocused, resumeTick) {
		if (actions.isEmpty() || !windowFocused || optionsOpen) return@LaunchedEffect
		withFrameNanos { }
		runCatching { emptyFocus.requestFocus() }
	}

	/** Moves the list to the first line of [letter]; stays where it is when the focused line has that letter already. */
	suspend fun jumpTo(letter: Char) {
		val start = letterStarts[letter] ?: return
		if (letters?.getOrNull(focused) == letter || !viewModel.loadUpTo(start) || !railOpen) return
		focused = start
		viewModel.focus(start)
		withFrameNanos { }
		if (currentView.columns > 1) gridState.scrollToItem(start) else listState.scrollToItem(start)
	}

	fun openRail() {
		letters = null
		railLetter = null
		railOpen = true
	}

	fun closeRail() {
		scope.launch {
			// OK right after the last step: the jump may still be waiting.
			railLetter?.let { jumpTo(it) }
			railOpen = false
			viewModel.onResumed()
		}
	}

	LaunchedEffect(railOpen) {
		if (!railOpen) return@LaunchedEffect
		val loaded = viewModel.loadLetters()
		if (loaded.isNullOrEmpty()) return@LaunchedEffect closeRail()
		letters = loaded
		railLetter = loaded.getOrNull(focused) ?: loaded.first()
	}

	// The list follows the chosen letter once the key rests; a newer letter cancels the jump that is still loading.
	LaunchedEffect(railLetter) {
		val letter = railLetter ?: return@LaunchedEffect
		delay(LETTER_JUMP_DELAY_MS)
		jumpTo(letter)
	}

	// Fanart follows the focus once it rests: loading and blurring it on every passing line made scrolling stutter.
	LaunchedEffect(focusedLine?.item?.id) {
		val item = focusedLine?.item ?: return@LaunchedEffect
		delay(BACKGROUND_DELAY_MS)
		backgroundService.setBackground(item)
	}

	fun open(line: PsyLibraryLine) {
		val child = childLevel(line, level)
		when {
			child != null -> navigationRepository.navigate(
				when (child) {
					is PsyLibraryLevel.Episodes -> Destinations.psyLibrary(child, line.item.name.orEmpty(), parentName ?: line.item.seriesName)
					// "Band A / Album A": the album's artist leads the path, as from a search hit.
					is PsyLibraryLevel.AlbumTracks -> Destinations.psyLibrary(child, line.item.albumArtist ?: parentName ?: label, line.item.name)
					else -> Destinations.psyLibrary(child, label, line.item.name)
				}
			)
			line.kind == PsyLineKind.FILE -> activity?.let { playbackHelper.retrieveAndPlay(listOf(line.item.id), false, null, null, it) }
			// A track plays its album (or the loaded song list) from this line on; the launcher opens "Läuft gerade".
			line.kind == PsyLineKind.TRACK -> activity?.let {
				val tracks = lines.filter { l -> l.kind == PsyLineKind.TRACK }
				playbackLauncher.launch(it, tracks.map { l -> l.item }, itemsPosition = tracks.indexOfFirst { l -> l === line }.coerceAtLeast(0), moreItems = viewModel.remainingTracks())
			}
			else -> navigationRepository.navigate(Destinations.psyOpen(line.item))
		}
	}

	/** A held key moves faster and faster along the list. False leaves the key to the normal focus move. */
	fun scrollWhileHeld(event: androidx.compose.ui.input.key.KeyEvent, index: Int): Boolean {
		val direction = when (event.key) {
			if (currentView.row) Key.DirectionRight else Key.DirectionDown -> 1
			if (currentView.row) Key.DirectionLeft else Key.DirectionUp -> -1
			else -> return false
		}
		val native = event.nativeKeyEvent
		if (event.type != KeyEventType.KeyDown || native.repeatCount == 0) return false
		// The previous jump is still on its way: a slow device gets fewer jumps, not a queue that runs on after the key is up.
		if (holdJob?.isActive == true) return true
		val columns = currentView.columns
		val step = holdStep(native.eventTime - native.downTime, columns)
		if (step == 1) return false
		if (direction > 0) viewModel.loadAhead(index)
		val target = holdTarget(index, direction, step, columns, lines.size)
		// At the end, or waiting for the next page: the focus must not leave the list.
		if (target == index) return true
		holdJob = scope.launch {
			// Scroll by the same distance, so the focused line stays at its place on the screen.
			if (columns > 1) gridState.scrollToItem((gridState.firstVisibleItemIndex + target - index).coerceAtLeast(0), gridState.firstVisibleItemScrollOffset)
			else listState.scrollToItem((listState.firstVisibleItemIndex + target - index).coerceAtLeast(0), listState.firstVisibleItemScrollOffset)
			withFrameNanos { }
			runCatching { requester(target).requestFocus() }
		}
		return true
	}

	fun onKey(event: androidx.compose.ui.input.key.KeyEvent, index: Int, line: PsyLibraryLine): Boolean {
		if (scrollWhileHeld(event, index)) return true
		// Left opens the side menu (Estuary) where nothing lies to the left: from a list, a grid's first column, a row's first item.
		if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft && leftOpensOptions(currentView, index)) {
			optionsOpen = true
			return true
		}
		if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight &&
			offersLetters(level, viewModel.sort) && rightOpensLetters(currentView, index, lines.size)
		) {
			openRail()
			return true
		}
		if (event.type != KeyEventType.KeyUp) return false
		val code = event.key.nativeKeyCode
		if (opensContextMenu(code)) {
			contextItem = line
			return true
		}
		if (!forwardsToKeyProcessor(code)) return false
		return activity != null && keyProcessor.handleKey(code, BaseItemDtoBaseRowItem(line.item), activity)
	}

	val letterRail: @Composable (Modifier) -> Unit = { modifier ->
		if (railOpen) PsyLetterRail(
			selected = railLetter,
			used = letterStarts.keys.takeIf { letters != null },
			onPick = { railLetter = it },
			onClose = ::closeRail,
			modifier = modifier,
		)
	}

	Box(modifier = Modifier.fillMaxSize()) {
		// Display-only areas leave the accessibility tree: an active accessibility service (e.g. a launcher's)
		// otherwise makes Compose re-check every text node on each key press.
		PsyTopBar(
			modifier = Modifier.clearAndSetSemantics { },
			title = libraryCrumb(level, label, parentName, viewModel.sort),
			subtitle = when {
				ready != null -> listOfNotNull(sortCaption(level, viewModel.sort), filterCaption(viewModel.filter), tr("Ansicht: ${currentView.label}", "View: ${currentView.label}").takeIf { currentView != PsyLibraryView.LIST }, "${focused + 1} / ${ready.total}").joinToString(" · ")
				// An empty list says why: which sort and filter are active.
				state == PsyLibraryState.Empty -> listOfNotNull(sortCaption(level, viewModel.sort), filterCaption(viewModel.filter), tr("0 Einträge", "0 items")).joinToString(" · ")
				else -> null
			},
		)

		if (currentView != PsyLibraryView.LIST && ready != null) {
			PsyLibraryViewContent(
				view = currentView,
				level = level,
				lines = lines,
				focused = focused,
				shown = details?.takeIf { it.id == focusedLine?.item?.id } ?: focusedLine?.item,
				listState = listState,
				gridState = gridState,
				actions = PsyViewActions(
					requester = ::requester,
					onFocus = { index ->
						focused = index
						viewModel.focus(index)
					},
					onClick = ::open,
					onLongClick = { contextItem = it },
					onKey = ::onKey,
				),
				modifier = Modifier.fillMaxSize().padding(top = 65.dp, bottom = 50.dp),
			)
			letterRail(Modifier.align(Alignment.CenterEnd).padding(top = 65.dp, bottom = 50.dp))
		} else Row(
			modifier = Modifier
				.fillMaxSize()
				.padding(top = 65.dp, bottom = 50.dp),
			horizontalArrangement = Arrangement.spacedBy(10.dp),
		) {
			// "Seiten spiegeln": poster on the left, text on the right; the list stays in the middle.
			val mirrored = userPreferences[UserPreferences.mirrorLists]
			val edgeShape = RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)
			val innerShape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)

			// Title, tagline, meta, plot
			val textPanel: @Composable () -> Unit = { PsyPanel(
				modifier = Modifier.width(300.dp).fillMaxHeight().clearAndSetSemantics { },
				shape = if (mirrored) innerShape else edgeShape,
			) {
				val shown = details?.takeIf { it.id == focusedLine?.item?.id } ?: focusedLine?.item
				val personItem = person.takeIf { level is PsyLibraryLevel.Person }
				if (personItem != null || shown != null) {
					val panel = if (personItem != null) {
						personPanel(personItem, movies = lines.count { it.item.type == BaseItemKind.MOVIE }, series = personSeriesCount(lines))
					} else {
						leftPanel(shown!!, level, root)
					}
					Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
						Text(panel.title, color = PsyColors.text, fontSize = 22.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
						panel.tagline?.let { Text(it, color = PsyColors.mauve, fontSize = 14.sp, fontStyle = FontStyle.Italic, maxLines = 2, overflow = TextOverflow.Ellipsis) }
						panel.origin?.let { Text(it, color = PsyColors.mauve, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
						if (panel.meta.isNotEmpty()) Text(panel.meta.joinToString("   "), color = PsyColors.subtext0, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
						panel.body?.let {
							// The actor page has no other place for the biography: it scrolls by itself like the plot on the info page.
							if (personItem != null) {
								PsyAutoScrollText(it, PsyColors.text, autoScroll = userPreferences[UserPreferences.plotAutoScroll], fontSize = 13.5.sp, lineHeight = 18.sp, fallbackMaxLines = 15)
							} else {
								Text(it, color = PsyColors.text, fontSize = 13.5.sp, lineHeight = 18.sp, overflow = TextOverflow.Ellipsis, maxLines = 15)
							}
						}
					}
				}
			} }

			// The list
			val listPanel: @Composable () -> Unit = { PsyPanel(modifier = Modifier.width(345.dp).fillMaxHeight()) {
				when (state) {
					PsyLibraryState.Loading -> Unit
					PsyLibraryState.Empty, PsyLibraryState.Failed -> Column(modifier = Modifier.fillMaxSize().padding(4.dp)) {
						Text(
							if (state == PsyLibraryState.Empty) tr("Keine Einträge", "No items") else tr("Gerade nicht erreichbar", "Not reachable right now"),
							color = PsyColors.subtext0,
							fontSize = 13.sp,
							modifier = Modifier.padding(10.dp),
						)
						actions.forEachIndexed { index, action ->
							PsyListRow(
								headline = when (action) {
									PsyEmptyAction.RETRY -> tr("Erneut laden", "Reload")
									PsyEmptyAction.OPTIONS -> tr("Optionen", "Options")
								},
								onClick = {
									when (action) {
										PsyEmptyAction.RETRY -> viewModel.reload()
										PsyEmptyAction.OPTIONS -> optionsOpen = true
									}
								},
								modifier = Modifier
									.fillMaxWidth()
									.then(if (index == 0) Modifier.focusRequester(emptyFocus) else Modifier)
									.onPreviewKeyEvent {
										if (it.type == KeyEventType.KeyDown && it.key == Key.DirectionLeft) {
											optionsOpen = true
											true
										} else false
									},
							)
						}
					}
					is PsyLibraryState.Ready -> LazyColumn(
						state = listState,
						modifier = Modifier.fillMaxSize().padding(4.dp).padding(end = if (railOpen) PSY_LETTER_RAIL_WIDTH else 0.dp),
					) {
						itemsIndexed(lines, key = { _, line -> line.listKey }) { index, line ->
							PsyListRow(
								headline = line.title,
								supporting = line.role,
								onClick = { open(line) },
								onLongClick = { contextItem = line },
								onFocus = {
									focused = index
									viewModel.focus(index)
								},
								modifier = Modifier
									.fillMaxWidth()
									// The focus is on the letters: a tint marks the line it goes back to.
									.then(if (railOpen && index == focused) Modifier.background(PsyColors.mauve.copy(alpha = 0.25f), RoundedCornerShape(4.dp)) else Modifier)
									.focusRequester(requester(index))
									.onPreviewKeyEvent { onKey(it, index, line) },
								leading = { isFocused -> PsyLineMark(line, isFocused, playing = line.item.id == playingId) },
								trailing = { isFocused ->
									line.trailing?.let {
										Text(it, color = if (isFocused) PsyColors.mantle else PsyColors.subtext0, fontSize = 12.sp, fontFamily = PsyType.body, maxLines = 1)
									}
								},
							)
						}
					}
				}
				letterRail(Modifier.align(Alignment.CenterEnd))
			} }

			// Poster or still
			val artPanel: @Composable () -> Unit = { PsyPanel(
				modifier = Modifier.weight(1f).fillMaxHeight().clearAndSetSemantics { },
				shape = if (mirrored) edgeShape else innerShape,
			) {
				val personItem = person.takeIf { level is PsyLibraryLevel.Person }
				if (personItem != null) PsyPersonArt(personItem, modifier = Modifier.align(Alignment.Center))
				else focusedLine?.let { PsyLineArt(it, modifier = Modifier.align(Alignment.Center)) }
			} }

			if (mirrored) {
				artPanel()
				listPanel()
				textPanel()
			} else {
				textPanel()
				listPanel()
				artPanel()
			}
		}

		contextItem?.let { line ->
			PsyContextMenu(
				item = line.item,
				inContinueList = false,
				isFile = line.kind == PsyLineKind.FILE,
				scope = scope,
				onDismiss = { contextItem = null },
				onChanged = { viewModel.reloadKeepingFocus() },
			)
		}

		PsyLibraryOptionsPanel(
			open = optionsOpen,
			level = level,
			sort = viewModel.sort,
			order = viewModel.order,
			filter = viewModel.filter,
			onChange = { sort, order, filter ->
				// The list starts over at the first line; the counter in the top bar follows at once.
				focused = 0
				viewModel.setOptions(sort, order, filter)
			},
			onSearch = {
				optionsOpen = false
				navigationRepository.navigate(Destinations.psySearch())
			},
			view = currentView.takeIf { viewOptions(level).size > 1 },
			onView = { viewModel.setView(nextView(currentView, level)) },
			onArea = nextArea(level)?.let { next ->
				{
					optionsOpen = false
					navigationRepository.navigate(Destinations.psyLibrary(next, label), replace = true)
				}
			},
			onClose = {
				optionsOpen = false
				viewModel.onResumed()
			},
		)

		// Bottom: options and media flags
		Row(
			modifier = Modifier
				.align(Alignment.BottomCenter)
				.fillMaxWidth()
				.height(40.dp)
				.clearAndSetSemantics { }
				.background(PsyColors.crust.copy(alpha = 0.9f))
				.padding(horizontal = 24.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(7.dp),
		) {
			Image(imageVector = PsyIcons.menu, contentDescription = null, colorFilter = ColorFilter.tint(PsyColors.mauve), modifier = Modifier.size(15.dp))
			Text(tr("Optionen", "Options"), color = PsyColors.subtext0, fontSize = 13.sp)
			// Wall shows posters only: the focused title sits in the bar (design 17).
			if (currentView == PsyLibraryView.WALL) focusedLine?.let {
				Text(it.title, color = PsyColors.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 20.dp))
			}
			Spacer(Modifier.weight(1f))
			val flagSource = details?.takeIf { it.id == focusedLine?.item?.id }
			if (level is PsyLibraryLevel.Person) {
				focusedLine?.role?.let { Text(tr("Rolle: $it", "Role: $it"), color = PsyColors.subtext0, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
			} else if (flagSource != null && focusedLine != null) {
				// Music keeps its text flags ("FLAC 24/96"); films, episodes and files get the marks in the chosen style.
				if (focusedLine.kind in musicKinds) mediaFlags(flagSource, focusedLine.kind).forEach { PsyFlag(it.text, it.highlighted) }
				else PsyMarks(mediaMarks(flagSource))
			}
		}
	}
}

@Composable
private fun PsyLineMark(line: PsyLibraryLine, focused: Boolean, playing: Boolean = false) {
	val music = line.kind == PsyLineKind.ARTIST || line.kind == PsyLineKind.ALBUM || line.kind == PsyLineKind.TRACK ||
		line.kind == PsyLineKind.GENRE || line.kind == PsyLineKind.PLAYLIST
	Box(modifier = Modifier.size(12.dp), contentAlignment = Alignment.Center) {
		if (playing) {
			Image(imageVector = PsyIcons.volume, contentDescription = null, colorFilter = ColorFilter.tint(if (focused) PsyColors.crust else PsyColors.mauve), modifier = Modifier.size(12.dp))
		} else if (line.watched && !music) {
			Image(imageVector = PsyIcons.check, contentDescription = null, colorFilter = ColorFilter.tint(if (focused) PsyColors.crust else PsyColors.green), modifier = Modifier.size(12.dp))
		} else if (line.kind == PsyLineKind.COLLECTION) {
			Image(imageVector = PsyIcons.stack, contentDescription = null, colorFilter = ColorFilter.tint(if (focused) PsyColors.crust else PsyColors.mauve), modifier = Modifier.size(12.dp))
		} else {
			Box(Modifier.size(5.dp).clip(RoundedCornerShape(1.dp)).background(if (focused) PsyColors.crust else PsyColors.overlay0))
		}
	}
}

@Composable
private fun PsyPersonArt(person: org.jellyfin.sdk.model.api.BaseItemDto, modifier: Modifier = Modifier) {
	val api = koinInject<ApiClient>()
	val image = person.itemImages[ImageType.PRIMARY]
	Box(
		modifier = modifier
			.width(260.dp)
			.height(390.dp)
			.clip(RoundedCornerShape(5.dp))
			.background(PsyColors.surface0),
		contentAlignment = Alignment.Center,
	) {
		if (image != null) {
			AsyncImage(
				url = image.getUrl(api, fillWidth = 520, fillHeight = 780),
				blurHash = image.blurHash,
				aspectRatio = 2f / 3f,
				scaleType = ImageView.ScaleType.CENTER_CROP,
				modifier = Modifier.fillMaxSize(),
			)
		} else {
			Image(imageVector = PsyIcons.user, contentDescription = null, colorFilter = ColorFilter.tint(PsyColors.overlay0), modifier = Modifier.size(64.dp))
		}
	}
}

@Composable
private fun PsyLineArt(line: PsyLibraryLine, modifier: Modifier = Modifier) {
	val api = koinInject<ApiClient>()
	val item = line.item
	val wide = line.kind == PsyLineKind.EPISODE || line.kind == PsyLineKind.FILE
	val square = line.kind == PsyLineKind.ALBUM || line.kind == PsyLineKind.TRACK || line.kind == PsyLineKind.ARTIST ||
		line.kind == PsyLineKind.GENRE || line.kind == PsyLineKind.PLAYLIST || line.kind == PsyLineKind.FOLDER
	val image = when (line.kind) {
		PsyLineKind.SEASON -> item.itemImages[ImageType.PRIMARY] ?: item.seriesPrimaryImage
		PsyLineKind.TRACK -> item.itemImages[ImageType.PRIMARY] ?: item.albumPrimaryImage
		else -> item.itemImages[ImageType.PRIMARY]
	}
	if (square) {
		val shape = if (line.kind == PsyLineKind.ARTIST) CircleShape else RoundedCornerShape(5.dp)
		Box(modifier = modifier.size(260.dp).clip(shape).background(PsyColors.surface0), contentAlignment = Alignment.Center) {
			if (image != null) {
				AsyncImage(
					url = image.getUrl(api, fillWidth = 600, fillHeight = 600),
					blurHash = image.blurHash,
					aspectRatio = 1f,
					scaleType = ImageView.ScaleType.CENTER_CROP,
					modifier = Modifier.fillMaxSize(),
				)
			} else {
				Image(imageVector = when (line.kind) { PsyLineKind.ARTIST -> PsyIcons.user; PsyLineKind.FOLDER -> PsyIcons.folder; else -> PsyIcons.music }, contentDescription = null, colorFilter = ColorFilter.tint(PsyColors.overlay0), modifier = Modifier.size(64.dp))
			}
		}
		return
	}
	Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
		Box(
			modifier = Modifier
				.width(if (wide) 265.dp else 260.dp)
				.height(if (wide) 149.dp else 390.dp)
				.clip(RoundedCornerShape(5.dp))
				.background(PsyColors.surface0),
		) {
			if (image != null) {
				AsyncImage(
					url = image.getUrl(api, fillWidth = if (wide) 530 else 520, fillHeight = if (wide) 298 else 780),
					blurHash = image.blurHash,
					aspectRatio = if (wide) 16f / 9f else 2f / 3f,
					scaleType = ImageView.ScaleType.CENTER_CROP,
					modifier = Modifier.fillMaxSize(),
				)
			}
		}
		val progress = line.progress
		if (wide && progress != null) {
			Box(Modifier.width(265.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(PsyColors.surface1)) {
				Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(PsyColors.mauve))
			}
		}
	}
}

private val musicKinds = setOf(PsyLineKind.ARTIST, PsyLineKind.ALBUM, PsyLineKind.TRACK, PsyLineKind.GENRE, PsyLineKind.PLAYLIST)
