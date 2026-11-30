package org.jellyfin.androidtv.psy.trailer

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.androidtv.psy.login.PsyButton
import timber.log.Timber
import org.jellyfin.androidtv.psy.player.timeText
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import kotlin.time.Duration.Companion.seconds

/** Seconds the remote jumps with Left and Right. */
private const val SEEK_SECONDS = 10

/** YouTube player state "ended" (IFrame API). */
private const val YT_ENDED = 0

/** Callbacks from the trailer page; YouTube calls them on its own thread, the app gets them on the main thread. */
private class PsyTrailerBridge(
	private val onState: (Int) -> Unit,
	private val onError: (Int) -> Unit,
	private val onProgress: (Float, Float) -> Unit,
) {
	private val main = Handler(Looper.getMainLooper())

	@JavascriptInterface fun state(state: Int) = main.post { onState(state) }.let { }
	@JavascriptInterface fun error(code: Int) = main.post { onError(code) }.let { }
	@JavascriptInterface fun progress(position: Float, duration: Float) = main.post { onProgress(position, duration) }.let { }
}

/**
 * A YouTube trailer inside PsyFinity: YouTube's IFrame player in a WebView over the whole screen.
 * OK pauses, Left and Right jump 10 seconds, Back closes; title and bar show for a moment after each key.
 * When YouTube refuses a video, the next of [videoIds] plays; after the last a note says why and offers the
 * YouTube app ([onOpenInYouTube]) instead of switching to it on its own.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PsyTrailerDialog(videoIds: List<String>, title: String, onDismiss: () -> Unit, onOpenInYouTube: (String) -> Unit) {
	val context = LocalContext.current
	var index by remember { mutableIntStateOf(0) }
	var refusal by remember { mutableStateOf<PsyTrailerRefusal?>(null) }
	var position by remember { mutableFloatStateOf(0f) }
	var duration by remember { mutableFloatStateOf(0f) }
	var keys by remember { mutableIntStateOf(0) }
	var shown by remember { mutableStateOf(true) }
	LaunchedEffect(keys) {
		shown = true
		delay(4_000)
		shown = false
	}
	val overlayAlpha by animateFloatAsState(if (shown) 1f else 0f, tween(500), label = "overlay")

	val webView = remember {
		WebView(context).apply {
			// Fill the dialog: with the default wrap-content height the page lays out 0 px high and the video stays invisible.
			layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
			isFocusable = false
			isFocusableInTouchMode = false
			setBackgroundColor(android.graphics.Color.BLACK)
			settings.javaScriptEnabled = true
			settings.domStorageEnabled = true
			settings.mediaPlaybackRequiresUserGesture = false
			webChromeClient = WebChromeClient()
			// The page never leaves PsyFinity: without this, a jump to youtube.com (age check, "watch on YouTube")
			// would be handed to the YouTube app.
			webViewClient = object : WebViewClient() {
				override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
					Timber.i("Blocked trailer navigation to %s", request.url)
					return true
				}
			}
			addJavascriptInterface(
				PsyTrailerBridge(
					onState = { if (it == YT_ENDED) onDismiss() },
					onError = { code ->
						Timber.i("YouTube refused trailer %s with error %d", videoIds.getOrNull(index), code)
						if (index + 1 < videoIds.size) index++ else refusal = trailerRefusal(code)
					},
					onProgress = { p, d -> position = p; duration = d },
				),
				"PsyTrailer",
			)
		}
	}
	LaunchedEffect(index) {
		// YouTube wants to know who embeds it: the page runs under the app's id as https origin.
		val origin = "https://${context.packageName}"
		videoIds.getOrNull(index)?.let { webView.loadDataWithBaseURL(origin, trailerPage(it, origin), "text/html", "utf-8", null) }
	}
	DisposableEffect(webView) {
		onDispose {
			webView.stopLoading()
			webView.destroy()
		}
	}

	val focus = remember { FocusRequester() }
	LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

	Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
		Box(
			modifier = Modifier
				.fillMaxSize()
				.background(Color.Black)
				.focusRequester(focus)
				.focusable()
				.onPreviewKeyEvent { event ->
					// With the note on screen the keys belong to its buttons.
					if (event.type != KeyEventType.KeyDown || refusal != null) return@onPreviewKeyEvent false
					when (event.key) {
						Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause, Key.Spacebar -> webView.evaluateJavascript("psyToggle()", null)
						Key.DirectionLeft, Key.MediaRewind -> webView.evaluateJavascript("psySeek(-$SEEK_SECONDS)", null)
						Key.DirectionRight, Key.MediaFastForward -> webView.evaluateJavascript("psySeek($SEEK_SECONDS)", null)
						Key.DirectionUp, Key.DirectionDown -> Unit
						else -> return@onPreviewKeyEvent false
					}
					keys++
					true
				},
		) {
			AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())

			refusal?.let { reason ->
				val openFocus = remember { FocusRequester() }
				LaunchedEffect(Unit) { runCatching { openFocus.requestFocus() } }
				Column(
					modifier = Modifier
						.align(Alignment.Center)
						.width(560.dp)
						.clip(RoundedCornerShape(8.dp))
						.background(PsyColors.base)
						.padding(28.dp),
					verticalArrangement = Arrangement.spacedBy(14.dp),
				) {
					Text(tr("Trailer nicht abspielbar", "Trailer cannot play"), color = PsyColors.text, fontSize = 22.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold)
					Text(
						when (reason) {
							PsyTrailerRefusal.EMBEDDING -> tr("Der Anbieter lässt diesen Trailer nur in der YouTube-App laufen.", "The owner lets this trailer play only in the YouTube app.")
							PsyTrailerRefusal.GONE -> tr("Den Trailer gibt es bei YouTube nicht mehr.", "This trailer is no longer on YouTube.")
							PsyTrailerRefusal.OTHER -> tr("YouTube konnte den Trailer nicht abspielen.", "YouTube could not play this trailer.")
						},
						color = PsyColors.subtext0,
						fontSize = 15.sp,
					)
					Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
						if (reason != PsyTrailerRefusal.GONE) {
							PsyButton(tr("In YouTube öffnen", "Open in YouTube"), onClick = { onOpenInYouTube(videoIds[index]) }, primary = true, modifier = Modifier.focusRequester(openFocus))
							PsyButton(tr("Schließen", "Close"), onClick = onDismiss)
						} else {
							PsyButton(tr("Schließen", "Close"), onClick = onDismiss, primary = true, modifier = Modifier.focusRequester(openFocus))
						}
					}
				}
			}

			Column(
				modifier = Modifier
					.align(Alignment.BottomStart)
					.fillMaxWidth()
					.alpha(if (refusal != null) 0f else overlayAlpha)
					.background(Brush.verticalGradient(listOf(Color.Transparent, PsyColors.crust.copy(alpha = 0.9f))))
					.padding(start = 40.dp, end = 40.dp, top = 40.dp, bottom = 24.dp),
				verticalArrangement = Arrangement.spacedBy(10.dp),
			) {
				Text(title, color = PsyColors.text, fontSize = 24.sp, fontFamily = PsyType.display, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
				Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(PsyColors.surface1.copy(alpha = 0.8f))) {
					val share = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f
					Box(Modifier.fillMaxSize().drawBehind { drawRect(PsyColors.mauve, size = Size(size.width * share, size.height)) })
				}
				Row {
					Text("${timeText(position.toDouble().seconds)} / ${timeText(duration.toDouble().seconds)}", color = PsyColors.subtext0, fontSize = 15.sp, fontFamily = PsyType.display)
					Spacer(Modifier.weight(1f))
					Text(tr("OK: Pause · ◀ ▶: 10 Sekunden · Zurück: schließen", "OK: pause · ◀ ▶: 10 seconds · Back: close"), color = PsyColors.subtext0, fontSize = 13.sp)
				}
			}
		}
	}
}
