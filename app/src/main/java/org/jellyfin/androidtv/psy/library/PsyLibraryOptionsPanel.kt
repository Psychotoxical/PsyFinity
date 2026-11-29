package org.jellyfin.androidtv.psy.library

import org.jellyfin.androidtv.psy.components.tr
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.psy.components.PsyListRow
import org.jellyfin.androidtv.psy.player.PsyMiniPlayer
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.sdk.model.api.SortOrder

/** Side menu "Optionen": slides in from the left over the dimmed list. OK changes a value, Back or right closes. */
@Composable
fun PsyLibraryOptionsPanel(
	open: Boolean,
	level: PsyLibraryLevel,
	sort: PsyLibrarySort,
	order: SortOrder,
	filter: PsyLibraryFilter,
	onChange: (PsyLibrarySort, SortOrder, PsyLibraryFilter) -> Unit,
	onSearch: () -> Unit,
	onClose: () -> Unit,
	/** Music libraries: switch to the next area (Interpreten → Alben → Titel); null elsewhere. */
	onArea: (() -> Unit)? = null,
	/** Movies and shows: the Estuary view and the step to the next one; null where only the list exists. */
	view: PsyLibraryView? = null,
	onView: (() -> Unit)? = null,
) {
	BackHandler(enabled = open, onBack = onClose)

	AnimatedVisibility(visible = open, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
		Box(Modifier.fillMaxSize().background(PsyColors.crust.copy(alpha = 0.5f)))
	}
	AnimatedVisibility(
		visible = open,
		enter = slideInHorizontally(tween(300)) { -it },
		exit = slideOutHorizontally(tween(300)) { -it },
	) {
		val firstFocus = remember { FocusRequester() }
		LaunchedEffect(Unit) {
			withFrameNanos { }
			runCatching { firstFocus.requestFocus() }
		}
		val options = sortOptions(level)
		val firstRow = firstOptionsRow(hasView = view != null && onView != null, hasArea = onArea != null && areaLabel(level) != null, hasSort = options.isNotEmpty())
		fun Modifier.firstIf(row: PsyOptionsRow) = if (row == firstRow) focusRequester(firstFocus) else this
		Column(
			modifier = Modifier
				.width(260.dp)
				.fillMaxHeight()
				.background(PsyColors.mantle.copy(alpha = 0.99f))
				.padding(top = 30.dp, start = 12.dp, end = 12.dp)
				// Bubbling, not preview: the buttons of the "Läuft gerade" block move right themselves first.
				.onKeyEvent {
					if (it.type == KeyEventType.KeyDown && it.key == Key.DirectionRight) {
						onClose()
						true
					} else false
				},
			verticalArrangement = Arrangement.spacedBy(3.dp),
		) {
			Text(tr("Ansicht", "View"), color = PsyColors.mauve, fontSize = 13.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))
			if (view != null && onView != null) {
				PsyListRow(
					headline = tr("Ansicht", "View"),
					supporting = view.label,
					onClick = onView,
					modifier = Modifier.fillMaxWidth().firstIf(PsyOptionsRow.VIEW),
				)
			}
			val area = areaLabel(level)
			if (onArea != null && area != null) {
				PsyListRow(
					headline = tr("Bereich", "Area"),
					supporting = area,
					onClick = onArea,
					modifier = Modifier.fillMaxWidth().firstIf(PsyOptionsRow.AREA),
				)
			}
			if (options.isNotEmpty()) {
				PsyListRow(
					headline = tr("Sortieren nach", "Sort by"),
					supporting = sort.label,
					onClick = {
						val next = options[(options.indexOf(sort) + 1).mod(options.size)]
						onChange(next, next.order, filter)
					},
					modifier = Modifier.fillMaxWidth().firstIf(PsyOptionsRow.SORT),
				)
				PsyListRow(
					headline = tr("Reihenfolge", "Order"),
					supporting = orderLabel(order),
					onClick = { onChange(sort, reversedOrder(order), filter) },
					modifier = Modifier.fillMaxWidth(),
				)
				PsyListRow(
					headline = tr("Anzeigen", "Show"),
					supporting = playedFilterLabel(filter.played),
					onClick = { onChange(sort, order, filter.copy(played = nextPlayedFilter(filter.played))) },
					modifier = Modifier.fillMaxWidth(),
				)
				PsyListRow(
					headline = tr("Nur Favoriten", "Favorites only"),
					supporting = if (filter.favoritesOnly) tr("An", "On") else tr("Aus", "Off"),
					onClick = { onChange(sort, order, filter.copy(favoritesOnly = !filter.favoritesOnly)) },
					modifier = Modifier.fillMaxWidth(),
				)
			}
			PsyListRow(
				headline = tr("Suche", "Search"),
				onClick = onSearch,
				modifier = Modifier.fillMaxWidth().firstIf(PsyOptionsRow.SEARCH),
			)
			// Music keeps playing after leaving the album: pause and stop from any list (design 26).
			Spacer(Modifier.weight(1f))
			// The "Optionen" bar of the list lies over the bottom of the menu.
			PsyMiniPlayer(modifier = Modifier.padding(bottom = 52.dp), onStopped = { runCatching { firstFocus.requestFocus() } })
		}
	}
}

/** Rows of the side menu that can take the focus first, top to bottom. */
enum class PsyOptionsRow { VIEW, AREA, SORT, SEARCH }

/** The topmost row that is shown gets the focus when the menu opens. */
fun firstOptionsRow(hasView: Boolean, hasArea: Boolean, hasSort: Boolean): PsyOptionsRow = when {
	hasView -> PsyOptionsRow.VIEW
	hasArea -> PsyOptionsRow.AREA
	hasSort -> PsyOptionsRow.SORT
	else -> PsyOptionsRow.SEARCH
}
