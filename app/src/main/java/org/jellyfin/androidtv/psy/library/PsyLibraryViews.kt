package org.jellyfin.androidtv.psy.library

import org.jellyfin.androidtv.psy.components.PsyLanguage
import org.jellyfin.androidtv.psy.components.tr
import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.psy.components.PsyIcons
import org.jellyfin.androidtv.psy.components.PsyListRow
import org.jellyfin.androidtv.psy.components.PsyPanel
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.util.apiclient.JellyfinImage
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemBackdropImages
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.ImageType
import org.koin.compose.koinInject
import java.util.Locale

/** What every view does with a line; the screen owns focus, opening and the context menu. */
class PsyViewActions(
	val requester: (Int) -> FocusRequester,
	val onFocus: (Int) -> Unit,
	val onClick: (PsyLibraryLine) -> Unit,
	val onLongClick: (PsyLibraryLine) -> Unit,
	val onKey: (KeyEvent, Int, PsyLibraryLine) -> Boolean,
)

private const val TICKS_PER_MINUTE = 600_000_000L

/** The seven Estuary views besides the list (designs 15–21). [shown] is the focused item with its details. */
@Composable
fun PsyLibraryViewContent(
	view: PsyLibraryView,
	level: PsyLibraryLevel,
	lines: List<PsyLibraryLine>,
	focused: Int,
	shown: BaseItemDto?,
	listState: LazyListState,
	gridState: LazyGridState,
	actions: PsyViewActions,
	modifier: Modifier = Modifier,
) {
	val focusedLine = lines.getOrNull(focused)
	val panel = shown?.let { leftPanel(it, level, null) }
	when (view) {
		PsyLibraryView.LIST -> Unit
		PsyLibraryView.WIDE_LIST -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			PsyPanel(Modifier.width(280.dp).fillMaxHeight().clearAndSetSemantics { }, RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)) {
				focusedLine?.let { PsyViewPoster(it.item, Modifier.align(Alignment.Center).width(225.dp)) }
			}
			PsyPanel(Modifier.weight(1f).fillMaxHeight(), RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)) {
				LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(4.dp)) {
					itemsIndexed(lines, key = { _, line -> line.listKey }) { index, line ->
						PsyViewRow(line, index, actions) { isFocused ->
							val color = if (isFocused) PsyColors.mantle else PsyColors.subtext0
							line.item.runTimeTicks?.takeIf { it > 0 }?.let { Text("${Math.round(it.toDouble() / TICKS_PER_MINUTE)} min", color = color, fontSize = 12.sp, modifier = Modifier.width(60.dp), textAlign = TextAlign.End) }
							line.item.communityRating?.let { Text("★ " + String.format(PsyLanguage.locale, "%.1f", it), color = color, fontSize = 12.sp, modifier = Modifier.width(50.dp), textAlign = TextAlign.End) }
							line.trailing?.let { Text(it, color = color, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(start = 8.dp)) }
						}
					}
				}
			}
		}
		PsyLibraryView.INFO_WALL -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
			PsyPanel(Modifier.width(260.dp).fillMaxHeight().clearAndSetSemantics { }, RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)) {
				panel?.let { PsyViewText(it, Modifier.padding(horizontal = 18.dp, vertical = 11.dp), plotLines = 14) }
			}
			PsyViewGrid(view, lines, gridState, actions, cardWidth = 120.dp, Modifier.weight(1f).fillMaxHeight())
		}
		PsyLibraryView.WALL -> PsyViewGrid(view, lines, gridState, actions, cardWidth = 128.dp, modifier.padding(horizontal = 18.dp))
		PsyLibraryView.POSTER -> Row(modifier.padding(start = 30.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
			Box(Modifier.width(250.dp).fillMaxHeight().clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
				focusedLine?.let { PsyViewPoster(it.item, Modifier.fillMaxWidth()) }
			}
			Column(Modifier.weight(1f).fillMaxHeight()) {
				LazyRow(
					state = listState,
					modifier = Modifier.fillMaxWidth().height(205.dp),
					contentPadding = PaddingValues(start = 6.dp, end = 30.dp),
					horizontalArrangement = Arrangement.spacedBy(13.dp),
					verticalAlignment = Alignment.CenterVertically,
				) {
					itemsIndexed(lines, key = { _, line -> line.listKey }) { index, line ->
						PsyViewCard(line, index, actions, Modifier.width(115.dp).aspectRatio(2f / 3f)) { PsyViewPoster(line.item, Modifier.fillMaxSize(), framed = false) }
					}
				}
				panel?.let { PsyViewText(it, Modifier.padding(top = 14.dp, end = 40.dp).clearAndSetSemantics { }, plotLines = 7, big = true) }
			}
		}
		PsyLibraryView.SHIFT -> Column(modifier) {
			Row(Modifier.fillMaxWidth().height(110.dp).padding(horizontal = 30.dp).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(30.dp)) {
				Column(Modifier.weight(1f)) {
					panel?.let {
						Text(it.title, color = PsyColors.text, fontSize = 18.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
						if (it.meta.isNotEmpty()) Text(it.meta.joinToString(" · "), color = PsyColors.subtext0, fontSize = 12.sp, maxLines = 1)
					}
				}
				Text(panel?.body.orEmpty(), color = PsyColors.text, fontSize = 12.5.sp, lineHeight = 17.sp, maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
			}
			LazyRow(
				state = listState,
				modifier = Modifier.fillMaxWidth().weight(1f),
				contentPadding = PaddingValues(horizontal = 30.dp),
				horizontalArrangement = Arrangement.spacedBy(18.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				itemsIndexed(lines, key = { _, line -> line.listKey }) { index, line ->
					PsyShiftItem(line, index, actions)
				}
			}
		}
		PsyLibraryView.FANART -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			PsyPanel(Modifier.width(300.dp).fillMaxHeight(), RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)) {
				LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(4.dp)) {
					itemsIndexed(lines, key = { _, line -> line.listKey }) { index, line ->
						PsyViewRow(line, index, actions) { isFocused ->
							line.trailing?.let { Text(it, color = if (isFocused) PsyColors.mantle else PsyColors.subtext0, fontSize = 12.sp, maxLines = 1) }
						}
					}
				}
			}
			PsyPanel(Modifier.weight(1f).fillMaxHeight().clearAndSetSemantics { }, RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)) {
				Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
					// Fanart at most 60 % of the panel, so title, data and plot stay readable below it.
					Box(Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(5.dp)).background(PsyColors.surface0)) {
						val backdrop = shown?.itemBackdropImages?.firstOrNull() ?: shown?.itemImages?.get(ImageType.THUMB)
						backdrop?.let { PsyViewImage(it, 960, 540, 16f / 9f) }
					}
					panel?.let { PsyViewText(it.copy(tagline = null), Modifier, plotLines = 5) }
				}
			}
		}
		PsyLibraryView.BANNER -> LazyVerticalGrid(
			columns = GridCells.Fixed(2),
			state = gridState,
			modifier = modifier.padding(horizontal = 30.dp),
			contentPadding = PaddingValues(vertical = 8.dp),
			horizontalArrangement = Arrangement.spacedBy(18.dp),
			verticalArrangement = Arrangement.spacedBy(14.dp),
		) {
			itemsIndexed(lines, key = { _, line -> line.listKey }) { index, line ->
				PsyViewCard(line, index, actions, Modifier.fillMaxWidth().height(92.dp)) { isFocused -> PsyBanner(line, isFocused) }
			}
		}
	}
}

@Composable
private fun PsyViewGrid(view: PsyLibraryView, lines: List<PsyLibraryLine>, state: LazyGridState, actions: PsyViewActions, cardWidth: Dp, modifier: Modifier) {
	LazyVerticalGrid(
		columns = GridCells.Fixed(view.columns),
		state = state,
		modifier = modifier,
		contentPadding = PaddingValues(vertical = 10.dp, horizontal = 6.dp),
		horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
		verticalArrangement = Arrangement.spacedBy(16.dp),
	) {
		itemsIndexed(lines, key = { _, line -> line.listKey }) { index, line ->
			Box(contentAlignment = Alignment.Center) {
				PsyViewCard(line, index, actions, Modifier.width(cardWidth).aspectRatio(2f / 3f)) { PsyViewPoster(line.item, Modifier.fillMaxSize(), framed = false) }
			}
		}
	}
}

/** One list line as in the Estuary list, with view-specific trailing columns. */
@Composable
private fun PsyViewRow(line: PsyLibraryLine, index: Int, actions: PsyViewActions, trailing: @Composable (Boolean) -> Unit) {
	PsyListRow(
		headline = line.title,
		supporting = line.role,
		onClick = { actions.onClick(line) },
		onLongClick = { actions.onLongClick(line) },
		onFocus = { actions.onFocus(index) },
		modifier = Modifier.fillMaxWidth().focusRequester(actions.requester(index)).onPreviewKeyEvent { actions.onKey(it, index, line) },
		trailing = { isFocused -> Row(verticalAlignment = Alignment.CenterVertically) { trailing(isFocused) } },
	)
}

/** A focusable card: mauve frame and a slight zoom when focused (Estuary), watched mark and progress on top. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PsyViewCard(line: PsyLibraryLine, index: Int, actions: PsyViewActions, modifier: Modifier, content: @Composable BoxScope.(Boolean) -> Unit) {
	val interaction = remember { MutableInteractionSource() }
	val isFocused by interaction.collectIsFocusedAsState()
	LaunchedEffect(isFocused) { if (isFocused) actions.onFocus(index) }
	Box(
		modifier = modifier
			.scale(if (isFocused) 1.06f else 1f)
			.focusRequester(actions.requester(index))
			.onPreviewKeyEvent { actions.onKey(it, index, line) }
			.border(if (isFocused) 3.dp else 0.dp, if (isFocused) PsyColors.mauve else PsyColors.mantle.copy(alpha = 0f), RoundedCornerShape(6.dp))
			.clip(RoundedCornerShape(6.dp))
			.background(PsyColors.surface0)
			.combinedClickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = { actions.onClick(line) }, onLongClick = { actions.onLongClick(line) }),
	) {
		content(isFocused)
		if (line.watched) {
			Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(16.dp).clip(CircleShape).background(PsyColors.green), contentAlignment = Alignment.Center) {
				Image(imageVector = PsyIcons.check, contentDescription = null, colorFilter = ColorFilter.tint(PsyColors.crust), modifier = Modifier.size(11.dp))
			}
		}
		line.progress?.let { p ->
			Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp).background(PsyColors.crust.copy(alpha = 0.6f))) {
				Box(Modifier.fillMaxWidth(p).fillMaxHeight().background(PsyColors.mauve))
			}
		}
	}
}

@Composable
private fun PsyShiftItem(line: PsyLibraryLine, index: Int, actions: PsyViewActions) {
	Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
		PsyViewCard(line, index, actions, Modifier.width(150.dp).aspectRatio(2f / 3f)) {
			PsyViewPoster(line.item, Modifier.fillMaxSize(), framed = false)
		}
		Text(
			line.title,
			color = PsyColors.text,
			fontSize = 13.sp,
			maxLines = 2,
			textAlign = TextAlign.Center,
			overflow = TextOverflow.Ellipsis,
			modifier = Modifier.width(155.dp).clearAndSetSemantics { },
		)
	}
}

@Composable
private fun PsyBanner(line: PsyLibraryLine, focused: Boolean) {
	val banner = line.item.itemImages[ImageType.BANNER]
	Box(Modifier.fillMaxSize()) {
		if (banner != null) PsyViewImage(banner, 900, 165, 1000f / 185f)
		else Text(line.title, color = PsyColors.text, fontSize = 24.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 18.dp))
		if (focused) {
			Row(
				Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(PsyColors.crust.copy(alpha = 0.8f)).padding(horizontal = 12.dp, vertical = 4.dp),
				horizontalArrangement = Arrangement.spacedBy(12.dp),
			) {
				Text(line.title, color = PsyColors.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
				line.item.communityRating?.let { Text("★ " + String.format(PsyLanguage.locale, "%.1f", it), color = PsyColors.text, fontSize = 12.sp) }
				line.trailing?.let { Text(tr("$it gesehen", "$it watched"), color = PsyColors.subtext0, fontSize = 12.sp) }
			}
		}
	}
}

@Composable
private fun PsyViewPoster(item: BaseItemDto, modifier: Modifier, framed: Boolean = true) {
	Box(modifier.aspectRatio(2f / 3f).then(if (framed) Modifier.clip(RoundedCornerShape(5.dp)).background(PsyColors.surface0) else Modifier), contentAlignment = Alignment.Center) {
		val image = item.itemImages[ImageType.PRIMARY]
		if (image != null) PsyViewImage(image, 400, 600, 2f / 3f)
		else Text(item.name.orEmpty(), color = PsyColors.text, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(8.dp))
	}
}

@Composable
private fun BoxScope.PsyViewImage(image: JellyfinImage, width: Int, height: Int, ratio: Float) {
	val api = koinInject<ApiClient>()
	AsyncImage(
		url = image.getUrl(api, fillWidth = width, fillHeight = height),
		blurHash = image.blurHash,
		aspectRatio = ratio,
		scaleType = ImageView.ScaleType.CENTER_CROP,
		modifier = Modifier.matchParentSize(),
	)
}

@Composable
private fun PsyViewText(panel: PsyLeftPanel, modifier: Modifier, plotLines: Int, big: Boolean = false) {
	Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
		Text(panel.title, color = PsyColors.text, fontSize = if (big) 24.sp else 20.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
		panel.tagline?.let { Text(it, color = PsyColors.mauve, fontSize = 14.sp, fontStyle = FontStyle.Italic, maxLines = 2, overflow = TextOverflow.Ellipsis) }
		if (panel.meta.isNotEmpty()) Text(panel.meta.joinToString("   "), color = PsyColors.subtext0, fontSize = 12.sp, maxLines = 1)
		panel.body?.let { Text(it, color = PsyColors.text, fontSize = 13.5.sp, lineHeight = 18.sp, maxLines = plotLines, overflow = TextOverflow.Ellipsis) }
	}
}
