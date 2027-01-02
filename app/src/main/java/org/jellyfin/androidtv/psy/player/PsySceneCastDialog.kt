package org.jellyfin.androidtv.psy.player

import android.content.Context
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.info.PsyCastCard
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.imageApi
import org.jellyfin.sdk.model.api.ImageType

private val playbackKeys = setOf(KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)

/**
 * The actors of the running scene in a row at the bottom, where the chapters open too. The film keeps playing.
 * OK, back, up and down close it; [onPlaybackKey] gets the play and pause keys.
 */
object PsySceneCastDialog {
	fun show(context: Context, api: ApiClient, actors: List<PsySceneActor>, onPlaybackKey: (Int, KeyEvent) -> Unit) {
		val dialog = ComponentDialog(context, R.style.Theme_Jellyfin_Dialog)
		val view = ComposeView(context).apply {
			setContent { PsySceneCastRow(api, actors, onClose = dialog::dismiss) }
		}
		dialog.setContentView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
		dialog.setOnKeyListener { _, keyCode, event ->
			when (keyCode) {
				KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
					if (event.action == KeyEvent.ACTION_UP) dialog.dismiss()
					true
				}

				in playbackKeys -> {
					onPlaybackKey(keyCode, event)
					true
				}

				else -> false
			}
		}
		dialog.window?.apply {
			clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
			setGravity(Gravity.BOTTOM)
			decorView.setPadding(0, 0, 0, 0)
		}
		PsyPlayerDialog.show(dialog)
		dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
	}
}

@Composable
private fun PsySceneCastRow(api: ApiClient, actors: List<PsySceneActor>, onClose: () -> Unit) {
	val focus = remember { FocusRequester() }
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.height(if (actors.isEmpty()) 88.dp else 225.dp)
			.background(PsyColors.panel)
			.padding(top = 15.dp),
	) {
		Text(
			tr("Schauspieler der Szene", "Actors in this scene"),
			color = PsyColors.text,
			fontSize = 17.sp,
			fontFamily = PsyType.display,
			fontWeight = FontWeight.Medium,
			modifier = Modifier.padding(start = 48.dp, end = 48.dp, bottom = 10.dp),
		)
		if (actors.isEmpty()) {
			Text(
				tr("Niemand erkannt", "Nobody recognised"),
				color = PsyColors.subtext0,
				fontSize = 15.sp,
				modifier = Modifier
					.padding(horizontal = 48.dp)
					.focusRequester(focus)
					// Nothing to choose here, but OK closes the row as it does with actors.
					.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
			)
		} else {
			LazyRow(contentPadding = PaddingValues(horizontal = 48.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
				itemsIndexed(actors) { index, actor ->
					PsyCastCard(
						name = actor.name,
						role = actor.role,
						imageUrl = actor.id?.let { api.imageApi.getItemImageUrl(it, ImageType.PRIMARY, fillWidth = 220, fillHeight = 220) },
						modifier = if (index == 0) Modifier.focusRequester(focus) else Modifier,
						onClick = onClose,
					)
				}
			}
		}
	}
	LaunchedEffect(Unit) {
		withFrameNanos { }
		runCatching { focus.requestFocus() }
	}
}
