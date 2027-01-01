package org.jellyfin.androidtv.psy.seerr

import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.psy.components.PsyListRow
import org.jellyfin.androidtv.psy.components.PsyNewDot
import org.jellyfin.androidtv.psy.components.PsyPanel
import org.jellyfin.androidtv.psy.components.PsyTopBar
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.login.PsyButton
import org.jellyfin.androidtv.psy.login.PsyField
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.koin.compose.koinInject
import timber.log.Timber
import java.util.Locale

private fun areaLabel(area: PsyWishArea) = when (area) {
	PsyWishArea.SEARCH -> tr("Suchen", "Search")
	PsyWishArea.POPULAR -> tr("Beliebt", "Popular")
	PsyWishArea.MINE -> tr("Meine Wünsche", "My wishes")
	PsyWishArea.OPEN -> tr("Offen", "Open")
}

fun stateLabel(state: PsyWishState) = when (state) {
	PsyWishState.WISHABLE -> tr("Wünschen", "Wish")
	// Same words as Seerr: waiting for approval is "Ausstehend", approved and waiting for the file "Angefragt".
	PsyWishState.REQUESTED -> tr("Ausstehend", "Pending")
	PsyWishState.APPROVED -> tr("Angefragt", "Requested")
	PsyWishState.PARTLY -> tr("Teilweise", "Partly")
	PsyWishState.AVAILABLE -> tr("Vorhanden", "Available")
	PsyWishState.DECLINED -> tr("Abgelehnt", "Declined")
	PsyWishState.FAILED -> tr("Fehler", "Failed")
	PsyWishState.BLOCKED -> tr("Gesperrt", "Blocked")
	PsyWishState.GONE -> tr("Nicht mehr da", "Gone")
}

private fun stateColor(state: PsyWishState) = when (state) {
	PsyWishState.AVAILABLE -> PsyColors.green
	PsyWishState.PARTLY -> PsyColors.teal
	PsyWishState.REQUESTED -> PsyColors.yellow
	PsyWishState.APPROVED -> PsyColors.blue
	PsyWishState.DECLINED, PsyWishState.FAILED, PsyWishState.BLOCKED -> PsyColors.red
	PsyWishState.WISHABLE -> PsyColors.subtext0
	PsyWishState.GONE -> PsyColors.peach
}

private fun kindLabel(line: PsyWishLine) = listOfNotNull(if (line.isTv) tr("Serie", "Series") else tr("Film", "Movie"), line.year).joinToString(" · ")

/** Wishes (Seerr) in the list layout: info left, areas and list in the middle, poster right. */
@Composable
fun PsyWishesScreen(viewModel: PsyWishesViewModel) {
	val area by viewModel.area.collectAsState()
	val term by viewModel.term.collectAsState()
	val state by viewModel.state.collectAsState()
	val note by viewModel.note.collectAsState()
	val news by viewModel.news.collectAsState()
	val fresh by viewModel.fresh.collectAsState()
	val navigationRepository = koinInject<NavigationRepository>()
	val api = koinInject<ApiClient>()
	val scope = rememberCoroutineScope()

	val lines = (state as? PsyWishesState.Ready)?.lines.orEmpty()
	var focused by remember { mutableIntStateOf(viewModel.focusedRow) }
	LaunchedEffect(area, term) { if (viewModel.focusedRow < 0) focused = -1 }
	val focusedLine = lines.getOrNull(focused)

	var wishing by remember { mutableStateOf<PsyWishLine?>(null) }
	var deciding by remember { mutableStateOf<PsyWishLine?>(null) }
	var withdrawing by remember { mutableStateOf<PsyWishLine?>(null) }
	var asking by remember { mutableStateOf<PsyWishLine?>(null) }
	var goneNote by remember { mutableStateOf<PsyWishLine?>(null) }

	val areas = remember { viewModel.areas() }
	val areaFocus = remember { areas.associateWith { FocusRequester() } }
	val fieldFocus = remember { FocusRequester() }
	val rowFocus = remember { mutableMapOf<Int, FocusRequester>() }
	fun requester(index: Int) = rowFocus.getOrPut(index) { FocusRequester() }

	// First visit: the search field; back from an info page: the line that was open.
	val resumeTick by viewModel.resumeTick.collectAsState()
	LaunchedEffect(resumeTick) {
		withFrameNanos { }
		val back = viewModel.focusedRow
		runCatching {
			when {
				back >= 0 && back < lines.size -> requester(back).requestFocus()
				area == PsyWishArea.SEARCH -> fieldFocus.requestFocus()
				else -> areaFocus[area]?.requestFocus()
			}
		}
	}

	// Seerr does not always know the Jellyfin id of a title: then it is found by title and TMDB id.
	fun open(line: PsyWishLine) {
		val missing = tr("Nicht in der Bibliothek gefunden: ${line.title}", "Not found in the library: ${line.title}")
		scope.launch {
			try {
				val item = findInJellyfin(api, line)
				if (item != null) navigationRepository.navigate(Destinations.psyOpen(item)) else viewModel.say(missing)
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Item from Seerr not found in Jellyfin")
				viewModel.say(missing)
			}
		}
	}

	fun press(line: PsyWishLine) {
		when (lineAction(line.state, viewModel.approving, area, viewModel.manager, line.isTv)) {
			PsyWishAction.OPEN -> open(line)
			PsyWishAction.WISH, PsyWishAction.REWISH -> wishing = line
			PsyWishAction.DECIDE -> deciding = line
			PsyWishAction.WITHDRAW -> withdrawing = line
			PsyWishAction.MORE -> asking = line
			PsyWishAction.GONE_NOTE -> goneNote = line
			PsyWishAction.NONE -> Unit
		}
	}

	Box(modifier = Modifier.fillMaxSize()) {
		PsyTopBar(
			title = "${tr("Wünsche", "Wishes")} / ${areaLabel(area)}",
			subtitle = note ?: when (val s = state) {
				is PsyWishesState.Ready -> if (s.total == 1) tr("1 Eintrag", "1 entry") else tr("${s.total} Einträge", "${s.total} entries")
				PsyWishesState.Loading -> tr("Lädt …", "Loading …")
				else -> null
			},
		)

		Row(
			modifier = Modifier.fillMaxSize().padding(top = 65.dp, bottom = 12.dp),
			horizontalArrangement = Arrangement.spacedBy(10.dp),
		) {
			// Left: what the focused line is about
			PsyPanel(modifier = Modifier.width(300.dp).fillMaxHeight(), shape = RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)) {
				focusedLine?.let { line ->
					Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
						Text(line.title, color = PsyColors.text, fontSize = 22.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
						Text(kindLabel(line), color = PsyColors.mauve, fontSize = 14.sp, fontStyle = FontStyle.Italic)
						val meta = listOfNotNull(
							line.rating?.let { "★ " + String.format(Locale.getDefault(), "%.1f", it) },
							stateLabel(line.state).takeIf { line.state != PsyWishState.WISHABLE },
							line.requestedBy?.let { tr("von $it", "by $it") },
							line.seasons.takeIf { it.isNotEmpty() }?.let { tr("Staffel ${it.joinToString(", ")}", "Season ${it.joinToString(", ")}") },
						)
						if (meta.isNotEmpty()) Text(meta.joinToString("   "), color = PsyColors.subtext0, fontSize = 12.sp, maxLines = 2)
						line.overview?.let { Text(it, color = PsyColors.text, fontSize = 13.5.sp, lineHeight = 18.sp, maxLines = 15, overflow = TextOverflow.Ellipsis) }
					}
				}
			}

			// Middle: areas, the field while searching, the list
			PsyPanel(modifier = Modifier.width(345.dp).fillMaxHeight()) {
				Column(modifier = Modifier.fillMaxSize().padding(4.dp)) {
					// Up from the field or the list lands on the tab of the area shown; moving along the tabs shows each area.
					Row(
						horizontalArrangement = Arrangement.spacedBy(4.dp),
						modifier = Modifier.padding(bottom = 4.dp).focusRestorer(areaFocus.getValue(area)),
					) {
						areas.forEach { a ->
							PsyAreaTab(
								label = areaLabel(a),
								selected = a == area,
								news = when (a) {
									PsyWishArea.OPEN -> news.open.isNotEmpty()
									PsyWishArea.MINE -> news.mine.isNotEmpty()
									else -> false
								},
								onClick = { viewModel.setArea(a) },
								modifier = Modifier
									.focusRequester(areaFocus.getValue(a))
									.onFocusChanged { if (it.isFocused) viewModel.setArea(a) },
							)
						}
					}
					if (area == PsyWishArea.SEARCH) {
						// A plain box until OK: a focused text field would open the TV keyboard at once.
						PsyField(
							label = tr("Film oder Serie", "Movie or series"),
							value = term,
							onValueChange = viewModel::setTerm,
							imeAction = ImeAction.Search,
							downTarget = if (lines.isNotEmpty()) requester(0) else null,
							upTarget = areaFocus[area],
							modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp).focusRequester(fieldFocus),
						)
					}
					when (val s = state) {
						PsyWishesState.Idle -> PsyHint(tr("Mindestens zwei Zeichen eingeben", "Type at least two characters"))
						PsyWishesState.Loading -> Unit
						PsyWishesState.Empty -> PsyHint(if (area == PsyWishArea.SEARCH) tr("Nichts gefunden", "Nothing found") else tr("Keine Einträge", "No entries"))
						is PsyWishesState.Failed -> PsyHint(s.message)
						is PsyWishesState.Ready -> LazyColumn(modifier = Modifier.fillMaxSize().padding(top = 4.dp)) {
							itemsIndexed(lines, key = { index, line -> "${line.requestId ?: "t"}-${line.isTv}-${line.tmdbId}-$index" }) { index, line ->
								PsyListRow(
									headline = line.title,
									onClick = { press(line) },
									onFocus = {
										focused = index
										viewModel.onFocused(index)
									},
									modifier = Modifier
										.fillMaxWidth()
										.focusRequester(requester(index))
										.then(if (index == 0 && area != PsyWishArea.SEARCH) Modifier.focusProperties { up = areaFocus.getValue(area) } else Modifier),
									trailing = { isFocused ->
										Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
											if (line.requestId != null && line.requestId in fresh) PsyNewDot()
											if (line.is4k) Text("4K", color = if (isFocused) PsyColors.crust else PsyColors.mauve, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
											PsyStateChip(line.state, isFocused)
											Text(line.year ?: if (line.isTv) tr("Serie", "Series") else "", color = if (isFocused) PsyColors.mantle else PsyColors.subtext0, fontSize = 12.sp, maxLines = 1)
										}
									},
								)
							}
						}
					}
				}
			}

			// Right: poster from TMDB
			PsyPanel(modifier = Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)) {
				val url = posterUrl(focusedLine?.posterPath)
				if (url != null) {
					Box(modifier = Modifier.align(Alignment.Center).width(260.dp).height(390.dp).clip(RoundedCornerShape(5.dp)).background(PsyColors.surface0)) {
						AsyncImage(url = url, aspectRatio = 2f / 3f, scaleType = ImageView.ScaleType.CENTER_CROP, modifier = Modifier.fillMaxSize())
					}
				}
			}
		}
	}

	wishing?.let { line ->
		PsyWishDialog(
			line = line,
			loadSeasons = { viewModel.seasonsOf(line) },
			loadQuality = { viewModel.qualityOf(line) },
			onWish = { seasons, quality ->
				wishing = null
				viewModel.wish(line, seasons, quality)
			},
			onDismiss = { wishing = null },
		)
	}
	asking?.let { line ->
		PsyMoreDialog(
			line = line,
			withdraw = canWithdraw(line.state, viewModel.manager),
			onMore = {
				asking = null
				wishing = line
			},
			onWithdraw = {
				asking = null
				viewModel.withdraw(line)
			},
			onDismiss = { asking = null },
		)
	}
	goneNote?.let { line -> PsyGoneDialog(line = line, onDismiss = { goneNote = null }) }
	withdrawing?.let { line ->
		PsyWithdrawDialog(
			line = line,
			onWithdraw = {
				withdrawing = null
				viewModel.withdraw(line)
			},
			onDismiss = { withdrawing = null },
		)
	}
	deciding?.let { line ->
		PsyDecideDialog(
			line = line,
			onDecide = { approve ->
				deciding = null
				viewModel.decide(line, approve)
			},
			onDismiss = { deciding = null },
		)
	}
}

@Composable
private fun PsyHint(text: String) {
	Text(text, color = PsyColors.subtext0, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
}

@Composable
private fun PsyAreaTab(label: String, selected: Boolean, news: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.height(32.dp)
			.clip(RoundedCornerShape(5.dp))
			.background(if (focused) PsyColors.mauve else if (selected) PsyColors.surface1 else PsyColors.surface0.copy(alpha = 0.6f))
			.clickable(interactionSource = interactionSource, indication = null, role = Role.Tab, onClick = onClick)
			.padding(horizontal = 10.dp),
	) {
		Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
			Text(label, color = if (focused) PsyColors.crust else if (selected) PsyColors.mauve else PsyColors.subtext0, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
			if (news) PsyNewDot(size = 7.dp)
		}
	}
}

@Composable
private fun PsyStateChip(state: PsyWishState, focused: Boolean) {
	val color = if (focused) PsyColors.crust else stateColor(state)
	Text(
		stateLabel(state),
		color = color,
		fontSize = 11.sp,
		maxLines = 1,
		modifier = Modifier
			.border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
			.padding(horizontal = 6.dp, vertical = 1.dp),
	)
}

/** Movie: confirm. Series: pick the seasons; those on the server or asked for already are shown but cannot be picked. */
@Composable
private fun PsyWishDialog(
	line: PsyWishLine,
	loadSeasons: suspend () -> PsySeasonStates,
	loadQuality: suspend () -> List<PsyQualityVariant>,
	onWish: (List<Int>, PsyWishQuality) -> Unit,
	onDismiss: () -> Unit,
) {
	// Quality: only what Seerr offers this user (servers, 4K, profiles); nothing shown when there is nothing to pick.
	var variants by remember { mutableStateOf<List<PsyQualityVariant>>(emptyList()) }
	var variantIndex by remember { mutableIntStateOf(0) }
	var profileId by remember { mutableStateOf<Int?>(null) }
	// Until the choices are there, OK would wish for the default quality unasked.
	var qualityLoading by remember { mutableStateOf(true) }
	var qualityFailed by remember { mutableStateOf(false) }
	LaunchedEffect(line) {
		try {
			variants = loadQuality()
			profileId = variants.firstOrNull()?.let(::defaultProfile)
		} catch (error: CancellationException) {
			throw error
		} catch (error: Exception) {
			Timber.w(error, "Quality choices failed")
			qualityFailed = true
		}
		qualityLoading = false
	}
	val variant = variants.getOrNull(variantIndex)
	var seasons by remember { mutableStateOf<PsySeasonStates?>(null) }
	val known = seasons?.of(variant?.is4k == true)
	var picked by remember { mutableStateOf(setOf<Int>()) }
	var failed by remember { mutableStateOf(false) }
	LaunchedEffect(line) {
		if (!line.isTv) return@LaunchedEffect
		try {
			seasons = loadSeasons()
		} catch (error: CancellationException) {
			throw error
		} catch (error: Exception) {
			Timber.w(error, "Seasons failed")
			failed = true
		}
	}
	val wishable = known.orEmpty().filterValues { it == PsyWishState.WISHABLE }.keys
	LaunchedEffect(wishable) { picked = wishable }
	val mainFocus = remember { FocusRequester() }

	Dialog(onDismissRequest = onDismiss) {
		Column(
			verticalArrangement = Arrangement.spacedBy(12.dp),
			modifier = Modifier.width(460.dp).clip(RoundedCornerShape(8.dp)).background(PsyColors.mantle).padding(horizontal = 24.dp, vertical = 20.dp),
		) {
			val again = line.state == PsyWishState.GONE
			Text(if (again) tr("${line.title} neu wünschen", "Wish for ${line.title} again") else tr("${line.title} wünschen", "Wish for ${line.title}"), color = PsyColors.text, fontSize = 20.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
			if (again) {
				Text(
					tr(
						"Nicht mehr in Jellyfin, Seerr führt den Titel aber noch als vorhanden. Neu wünschen löscht ihn dort samt allen bisherigen Wünschen, auch denen von anderen.",
						"No longer in Jellyfin, but Seerr still lists it as available. Wishing again deletes it there with all earlier wishes, also those of others.",
					),
					color = PsyColors.subtext0,
					fontSize = 13.sp,
				)
			}
			if (line.isTv) {
				when {
					failed -> Text(tr("Staffeln ließen sich nicht laden.", "Could not load the seasons."), color = PsyColors.red, fontSize = 13.sp)
					known == null -> Text(tr("Lädt Staffeln …", "Loading seasons …"), color = PsyColors.subtext0, fontSize = 13.sp)
					else -> {
						Text(tr("Welche Staffeln? Grün ist schon da, gelb und blau sind schon gewünscht.", "Which seasons? Green is there already, yellow and blue are wished already."), color = PsyColors.subtext0, fontSize = 13.sp)
						FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
							known.forEach { (number, seasonState) ->
								PsySeasonChip(
									number = number,
									state = seasonState,
									picked = number in picked,
									onClick = { picked = if (number in picked) picked - number else picked + number },
								)
							}
						}
					}
				}
			} else if (!again) {
				Text(tr("Der Wunsch geht an Seerr, der Admin genehmigt ihn.", "The wish goes to Seerr, the admin approves it."), color = PsyColors.subtext0, fontSize = 13.sp)
			}
			when {
				qualityLoading -> Text(tr("Lädt Qualität …", "Loading quality …"), color = PsyColors.subtext0, fontSize = 13.sp)
				qualityFailed -> Text(tr("Qualität ließ sich nicht laden, Seerr nimmt den Standard.", "Could not load the quality choices, Seerr uses its default."), color = PsyColors.subtext0, fontSize = 13.sp)
			}
			if (variants.size > 1 || variant?.profiles?.isNotEmpty() == true) {
				Text(tr("Qualität", "Quality"), color = PsyColors.subtext0, fontSize = 13.sp)
				FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
					if (variants.size > 1) {
						variants.forEachIndexed { index, choice ->
							PsyChoiceChip(
								label = if (choice.is4k) "4K" else tr("Normal", "Normal"),
								picked = index == variantIndex,
								onClick = {
									variantIndex = index
									profileId = defaultProfile(choice)
								},
							)
						}
					}
					variant?.profiles?.forEach { profile ->
						PsyChoiceChip(label = profile.name, picked = profile.id == profileId, onClick = { profileId = profile.id })
					}
				}
			}
			Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
				val chosen = picked.intersect(wishable)
				val ready = !qualityLoading && (!line.isTv || chosen.isNotEmpty())
				PsyButton(
					if (again) tr("Neu wünschen", "Wish again") else tr("Wünschen", "Wish"),
					onClick = { if (ready) onWish(chosen.sorted(), variant?.let { qualityFor(it, profileId) } ?: PsyWishQuality()) },
					primary = true,
					enabled = ready,
					modifier = Modifier.focusRequester(mainFocus),
				)
				PsyButton(tr("Abbrechen", "Cancel"), onClick = onDismiss)
			}
		}
	}
	LaunchedEffect(!qualityLoading && (seasons != null || !line.isTv)) { runCatching { mainFocus.requestFocus() } }
}

@Composable
private fun PsyChoiceChip(label: String, picked: Boolean, onClick: () -> Unit) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.height(34.dp)
			.clip(RoundedCornerShape(5.dp))
			.background(if (focused) PsyColors.mauve else if (picked) PsyColors.surface1 else PsyColors.surface0)
			.clickable(interactionSource = interactionSource, indication = null, role = Role.RadioButton, onClick = onClick)
			.padding(horizontal = 12.dp),
	) {
		Text(label + if (picked) " •" else "", color = if (focused) PsyColors.crust else if (picked) PsyColors.mauve else PsyColors.subtext0, fontSize = 13.sp, fontWeight = FontWeight.Medium)
	}
}

@Composable
private fun PsySeasonChip(number: Int, state: PsyWishState, picked: Boolean, onClick: () -> Unit) {
	val interactionSource = remember { MutableInteractionSource() }
	val focused by interactionSource.collectIsFocusedAsState()
	val pickable = state == PsyWishState.WISHABLE
	val textColor = when {
		focused -> PsyColors.crust
		!pickable -> stateColor(state)
		picked -> PsyColors.mauve
		else -> PsyColors.subtext0
	}
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.height(34.dp)
			.clip(RoundedCornerShape(5.dp))
			.background(if (focused) PsyColors.mauve else if (picked) PsyColors.surface1 else PsyColors.surface0)
			.clickable(interactionSource = interactionSource, indication = null, enabled = pickable, role = Role.Checkbox, onClick = onClick)
			.padding(horizontal = 12.dp),
	) {
		val mark = when {
			!pickable -> " ✓"
			picked -> " •"
			else -> ""
		}
		Text(tr("Staffel $number$mark", "Season $number$mark"), color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
	}
}

@Composable
private fun PsyDecideDialog(line: PsyWishLine, onDecide: (Boolean) -> Unit, onDismiss: () -> Unit) {
	val mainFocus = remember { FocusRequester() }
	Dialog(onDismissRequest = onDismiss) {
		Column(
			verticalArrangement = Arrangement.spacedBy(12.dp),
			modifier = Modifier.width(460.dp).clip(RoundedCornerShape(8.dp)).background(PsyColors.mantle).padding(horizontal = 24.dp, vertical = 20.dp),
		) {
			Text(line.title, color = PsyColors.text, fontSize = 20.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
			val who = line.requestedBy?.let { tr("Gewünscht von $it", "Wished by $it") } ?: tr("Offener Wunsch", "Open wish")
			val what = line.seasons.takeIf { it.isNotEmpty() }?.let { tr(" · Staffel ${it.joinToString(", ")}", " · Season ${it.joinToString(", ")}") }.orEmpty()
			Text(who + what, color = PsyColors.subtext0, fontSize = 13.sp)
			Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
				PsyButton(tr("Genehmigen", "Approve"), onClick = { onDecide(true) }, primary = true, modifier = Modifier.focusRequester(mainFocus))
				PsyButton(tr("Ablehnen", "Decline"), onClick = { onDecide(false) })
				PsyButton(tr("Zurück", "Back"), onClick = onDismiss)
			}
		}
	}
	LaunchedEffect(Unit) { runCatching { mainFocus.requestFocus() } }
}

/** Own series wish: wish more seasons, or take the wish back where Seerr allows it. */
@Composable
private fun PsyMoreDialog(line: PsyWishLine, withdraw: Boolean, onMore: () -> Unit, onWithdraw: () -> Unit, onDismiss: () -> Unit) {
	val mainFocus = remember { FocusRequester() }
	Dialog(onDismissRequest = onDismiss) {
		Column(
			verticalArrangement = Arrangement.spacedBy(12.dp),
			modifier = Modifier.width(460.dp).clip(RoundedCornerShape(8.dp)).background(PsyColors.mantle).padding(horizontal = 24.dp, vertical = 20.dp),
		) {
			Text(line.title, color = PsyColors.text, fontSize = 20.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
			val what = line.seasons.takeIf { it.isNotEmpty() }?.let { tr("Staffel ${it.joinToString(", ")}", "Season ${it.joinToString(", ")}") }
			Text(tr("Gewünscht: ", "Wished: ") + listOfNotNull(what, stateLabel(line.state)).joinToString(" · "), color = PsyColors.subtext0, fontSize = 13.sp)
			FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
				PsyButton(tr("Staffeln dazuwünschen", "Wish more seasons"), onClick = onMore, primary = true, modifier = Modifier.focusRequester(mainFocus))
				if (withdraw) PsyButton(tr("Zurückziehen", "Take back"), onClick = onWithdraw)
				PsyButton(tr("Abbrechen", "Cancel"), onClick = onDismiss)
			}
		}
	}
	LaunchedEffect(Unit) { runCatching { mainFocus.requestFocus() } }
}

/** Gone from Jellyfin, for users who may not reset it in Seerr. */
@Composable
private fun PsyGoneDialog(line: PsyWishLine, onDismiss: () -> Unit) {
	val mainFocus = remember { FocusRequester() }
	Dialog(onDismissRequest = onDismiss) {
		Column(
			verticalArrangement = Arrangement.spacedBy(12.dp),
			modifier = Modifier.width(460.dp).clip(RoundedCornerShape(8.dp)).background(PsyColors.mantle).padding(horizontal = 24.dp, vertical = 20.dp),
		) {
			Text(line.title, color = PsyColors.text, fontSize = 20.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
			Text(
				tr(
					"Nicht mehr in Jellyfin. Seerr gleicht das einmal am Tag ab (meist um 5 Uhr). Danach kannst du den Titel neu wünschen.",
					"No longer in Jellyfin. Seerr checks this once a day (usually at 5 am). After that you can wish for it again.",
				),
				color = PsyColors.subtext0,
				fontSize = 13.sp,
			)
			Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
				PsyButton("OK", onClick = onDismiss, primary = true, modifier = Modifier.focusRequester(mainFocus))
			}
		}
	}
	LaunchedEffect(Unit) { runCatching { mainFocus.requestFocus() } }
}

@Composable
private fun PsyWithdrawDialog(line: PsyWishLine, onWithdraw: () -> Unit, onDismiss: () -> Unit) {
	val mainFocus = remember { FocusRequester() }
	Dialog(onDismissRequest = onDismiss) {
		Column(
			verticalArrangement = Arrangement.spacedBy(12.dp),
			modifier = Modifier.width(460.dp).clip(RoundedCornerShape(8.dp)).background(PsyColors.mantle).padding(horizontal = 24.dp, vertical = 20.dp),
		) {
			Text(line.title, color = PsyColors.text, fontSize = 20.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
			Text(tr("Wunsch zurückziehen?", "Take this wish back?"), color = PsyColors.subtext0, fontSize = 13.sp)
			Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
				PsyButton(tr("Zurückziehen", "Take back"), onClick = onWithdraw, primary = true, modifier = Modifier.focusRequester(mainFocus))
				PsyButton(tr("Abbrechen", "Cancel"), onClick = onDismiss)
			}
		}
	}
	LaunchedEffect(Unit) { runCatching { mainFocus.requestFocus() } }
}
