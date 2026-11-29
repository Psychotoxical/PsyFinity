package org.jellyfin.androidtv.psy.search

import org.jellyfin.androidtv.psy.components.tr
import android.widget.ImageView
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.components.PsyListRow
import org.jellyfin.androidtv.psy.components.PsyPanel
import org.jellyfin.androidtv.psy.components.PsyTopBar
import org.jellyfin.androidtv.psy.library.PsyLibraryLevel
import org.jellyfin.androidtv.psy.library.leftPanel
import org.jellyfin.androidtv.psy.library.personPanel
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.util.PlaybackHelper
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.koin.compose.koinInject
import java.util.UUID

private val noLibrary = PsyLibraryLevel.Movies(UUID(0, 0))

/** Short line on the right of a hit: year, tr("Serie", "Series"), the series of an episode. */
private fun hitTrailing(item: BaseItemDto): String? = when (item.type) {
	BaseItemKind.MOVIE -> item.productionYear?.toString()
	BaseItemKind.SERIES -> item.productionYear?.toString() ?: tr("Serie", "Series")
	BaseItemKind.EPISODE -> item.seriesName
	else -> null
}

@Composable
fun PsySearchScreen(viewModel: PsySearchViewModel) {
	val term by viewModel.term.collectAsState()
	val state by viewModel.state.collectAsState()
	val navigationRepository = koinInject<NavigationRepository>()
	val backgroundService = koinInject<BackgroundService>()
	val playbackHelper = koinInject<PlaybackHelper>()
	val activity = LocalActivity.current as? FragmentActivity

	val rows = (state as? PsySearchState.Ready)?.rows.orEmpty()
	var focused by remember { mutableIntStateOf(viewModel.focusedRow) }
	// A new search term starts over: the side panels must not show the hit at the old index.
	LaunchedEffect(term) { if (viewModel.focusedRow < 0) focused = -1 }
	val focusedHit = (rows.getOrNull(focused) as? PsySearchRow.Hit)?.item

	val fieldFocus = remember { FocusRequester() }
	val rowFocus = remember { mutableMapOf<Int, FocusRequester>() }
	fun requester(index: Int) = rowFocus.getOrPut(index) { FocusRequester() }

	// First visit: the field (Google TV keyboard opens on focus). After a hit: back to that hit.
	val resumeTick by viewModel.resumeTick.collectAsState()
	LaunchedEffect(resumeTick) {
		withFrameNanos { }
		val back = viewModel.focusedRow
		if (viewModel.focusFirstHit) return@LaunchedEffect
		runCatching { if (back >= 0 && back < rows.size) requester(back).requestFocus() else fieldFocus.requestFocus() }
	}
	LaunchedEffect(rows) {
		if (!viewModel.focusFirstHit) return@LaunchedEffect
		val first = rows.indexOfFirst { it is PsySearchRow.Hit }
		if (first < 0) return@LaunchedEffect
		withFrameNanos { }
		runCatching { requester(first).requestFocus() }
		viewModel.focusFirstHit = false
	}

	fun open(hit: PsySearchRow.Hit) {
		val item = hit.item
		if (hit.group == PsySearchGroup.VIDEOS) activity?.let { playbackHelper.retrieveAndPlay(listOf(item.id), false, null, null, it) }
		else navigationRepository.navigate(Destinations.psyOpen(item))
	}

	Box(modifier = Modifier.fillMaxSize()) {
		PsyTopBar(
			title = tr("Suche", "Search"),
			subtitle = when (val s = state) {
				is PsySearchState.Ready -> tr("${s.rows.count { it is PsySearchRow.Hit }} Treffer", "${s.rows.count { it is PsySearchRow.Hit }} hits")
				PsySearchState.Loading -> tr("Sucht …", "Searching …")
				else -> null
			},
		)

		Row(
			modifier = Modifier.fillMaxSize().padding(top = 65.dp, bottom = 12.dp),
			horizontalArrangement = Arrangement.spacedBy(10.dp),
		) {
			// Left: info on the focused hit
			PsyPanel(modifier = Modifier.width(300.dp).fillMaxHeight(), shape = RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)) {
				if (focusedHit != null) {
					val panel = if (focusedHit.type == BaseItemKind.PERSON) personPanel(focusedHit, 0, 0) else leftPanel(focusedHit, noLibrary, null)
					Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
						Text(panel.title, color = PsyColors.text, fontSize = 22.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
						panel.tagline?.let { Text(it, color = PsyColors.mauve, fontSize = 14.sp, fontStyle = FontStyle.Italic, maxLines = 2, overflow = TextOverflow.Ellipsis) }
						if (panel.meta.isNotEmpty()) Text(panel.meta.joinToString("   "), color = PsyColors.subtext0, fontSize = 12.sp, maxLines = 1)
						panel.body?.let { Text(it, color = PsyColors.text, fontSize = 13.5.sp, lineHeight = 18.sp, maxLines = 15, overflow = TextOverflow.Ellipsis) }
					}
				}
			}

			// Middle: field and results
			PsyPanel(modifier = Modifier.width(345.dp).fillMaxHeight()) {
				Column(modifier = Modifier.fillMaxSize().padding(4.dp)) {
					// Down from the field goes to the first hit (the text field would keep the focus otherwise).
					val firstHit = rows.indexOfFirst { it is PsySearchRow.Hit }
					PsySearchField(
						term = term,
						onChange = viewModel::setTerm,
						modifier = Modifier
							.fillMaxWidth()
							.focusRequester(fieldFocus)
							.onPreviewKeyEvent {
								if (it.type == KeyEventType.KeyDown && it.key == Key.DirectionDown && firstHit >= 0) {
									runCatching { requester(firstHit).requestFocus() }
									true
								} else false
							},
					)
					when (state) {
						PsySearchState.Idle -> PsyHint(tr("Mindestens zwei Zeichen eingeben", "Type at least two characters"))
						PsySearchState.Loading -> Unit
						PsySearchState.Empty -> PsyHint(tr("Nichts gefunden", "Nothing found"))
						PsySearchState.Failed -> PsyHint(tr("Gerade nicht erreichbar", "Not reachable right now"))
						is PsySearchState.Ready -> LazyColumn(modifier = Modifier.fillMaxSize().padding(top = 4.dp)) {
							itemsIndexed(rows, key = { index, row -> if (row is PsySearchRow.Hit) "${row.group}-${row.item.id}" else "h$index" }) { index, row ->
								when (row) {
									is PsySearchRow.Header -> Text(
										"${row.label} · ${row.count}",
										color = PsyColors.mauve,
										fontSize = 12.sp,
										fontFamily = PsyType.display,
										fontWeight = FontWeight.Medium,
										modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 2.dp),
									)
									is PsySearchRow.Hit -> PsyListRow(
										headline = row.item.name.orEmpty(),
										onClick = { open(row) },
										onFocus = {
											focused = index
											viewModel.focusedRow = index
											backgroundService.setBackground(row.item)
										},
										modifier = Modifier.fillMaxWidth().focusRequester(requester(index)),
										trailing = { isFocused ->
											hitTrailing(row.item)?.let {
												Text(it, color = if (isFocused) PsyColors.mantle else PsyColors.subtext0, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.width(110.dp))
											}
										},
									)
								}
							}
						}
					}
				}
			}

			// Right: poster or photo
			PsyPanel(modifier = Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)) {
				focusedHit?.let { PsyHitArt(it, modifier = Modifier.align(Alignment.Center)) }
			}
		}
	}
}

@Composable
private fun PsyHint(text: String) {
	Text(text, color = PsyColors.subtext0, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
}

@Composable
private fun PsySearchField(term: String, onChange: (String) -> Unit, modifier: Modifier) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	BasicTextField(
		value = term,
		onValueChange = onChange,
		singleLine = true,
		interactionSource = interactionSource,
		textStyle = TextStyle(color = PsyColors.text, fontSize = 15.sp, fontFamily = PsyType.body),
		cursorBrush = SolidColor(PsyColors.mauve),
		keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Text, imeAction = ImeAction.Search, showKeyboardOnFocus = true),
		modifier = modifier,
		decorationBox = { inner ->
			Row(
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(10.dp),
				modifier = Modifier
					.clip(RoundedCornerShape(5.dp))
					.background(PsyColors.surface0)
					.border(2.dp, if (focused) PsyColors.mauve else PsyColors.surface1, RoundedCornerShape(5.dp))
					.padding(horizontal = 12.dp, vertical = 10.dp),
			) {
				Image(imageVector = PsyIcons.search, contentDescription = null, colorFilter = ColorFilter.tint(PsyColors.mauve), modifier = Modifier.size(16.dp))
				Box {
					if (term.isEmpty()) Text(tr("Titel, Serie oder Person", "Title, series or person"), color = PsyColors.overlay0, fontSize = 15.sp)
					inner()
				}
			}
		},
	)
}

@Composable
private fun PsyHitArt(item: BaseItemDto, modifier: Modifier = Modifier) {
	val api = koinInject<ApiClient>()
	val wide = item.type == BaseItemKind.EPISODE || item.type == BaseItemKind.VIDEO
	val image = item.itemImages[ImageType.PRIMARY]
	Box(
		modifier = modifier
			.width(if (wide) 265.dp else 260.dp)
			.height(if (wide) 149.dp else 390.dp)
			.clip(RoundedCornerShape(5.dp))
			.background(PsyColors.surface0),
		contentAlignment = Alignment.Center,
	) {
		if (image != null) {
			AsyncImage(
				url = image.getUrl(api, fillWidth = if (wide) 530 else 520, fillHeight = if (wide) 298 else 780),
				blurHash = image.blurHash,
				aspectRatio = if (wide) 16f / 9f else 2f / 3f,
				scaleType = ImageView.ScaleType.CENTER_CROP,
				modifier = Modifier.fillMaxSize(),
			)
		} else if (item.type == BaseItemKind.PERSON) {
			Image(imageVector = PsyIcons.user, contentDescription = null, colorFilter = ColorFilter.tint(PsyColors.overlay0), modifier = Modifier.size(64.dp))
		}
	}
}
