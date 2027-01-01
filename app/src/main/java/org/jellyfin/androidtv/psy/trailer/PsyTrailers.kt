package org.jellyfin.androidtv.psy.trailer

import androidx.compose.ui.input.key.Key
import org.jellyfin.sdk.model.api.BaseItemDto
import java.net.URI

/** Seconds the remote jumps with Left and Right. */
private const val SEEK_SECONDS = 10

private val idPattern = Regex("^[A-Za-z0-9_-]{11}$")

/** The video id of a YouTube link (watch, youtu.be, embed, shorts), or null for anything else. */
fun youtubeId(url: String): String? {
	val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
	val host = uri.host?.lowercase() ?: return null
	val path = uri.path.orEmpty().trim('/').split('/')
	val id = when {
		host == "youtu.be" -> path.firstOrNull()
		!host.endsWith("youtube.com") && !host.endsWith("youtube-nocookie.com") -> null
		path.firstOrNull() == "watch" -> uri.rawQuery?.split('&')?.firstNotNullOfOrNull { it.split('=', limit = 2).takeIf { p -> p[0] == "v" }?.getOrNull(1) }
		path.firstOrNull() in setOf("embed", "shorts", "live", "v") -> path.getOrNull(1)
		else -> null
	}
	return id?.takeIf(idPattern::matches)
}

/** The YouTube trailers of [item] in order, each once: when YouTube refuses one, the next gets its turn. */
fun youtubeTrailerIds(item: BaseItemDto): List<String> = item.remoteTrailers.orEmpty().mapNotNull { it.url?.let(::youtubeId) }.distinct()

/** Why YouTube did not play a trailer, from the error code of the IFrame player. */
enum class PsyTrailerRefusal { EMBEDDING, GONE, OTHER }

fun trailerRefusal(code: Int): PsyTrailerRefusal = when (code) {
	// 101 and 150: the owner allows the video only on YouTube; 152 and 153: YouTube refused the embedding itself.
	101, 150, 152, 153 -> PsyTrailerRefusal.EMBEDDING
	100 -> PsyTrailerRefusal.GONE
	else -> PsyTrailerRefusal.OTHER
}

/** What a key of the remote does in the trailer page; null for keys that are not for the trailer. */
fun trailerCommand(key: Key): String? = when (key) {
	Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlayPause, Key.Spacebar -> "psyToggle()"
	Key.MediaPlay -> "psyPlay()"
	Key.MediaPause -> "psyPause()"
	Key.DirectionLeft, Key.MediaRewind -> "psySeek(-$SEEK_SECONDS)"
	Key.DirectionRight, Key.MediaFastForward -> "psySeek($SEEK_SECONDS)"
	else -> null
}

/**
 * Page around YouTube's official IFrame player: fullscreen, autoplay, no YouTube controls (the remote drives it
 * through [PsyTrailerBridge]). Ending or an error calls back into the app.
 */
fun trailerPage(videoId: String, origin: String): String = """
	<!doctype html>
	<html><head><meta name="viewport" content="width=device-width,initial-scale=1">
	<style>html,body{margin:0;width:100%;height:100%;background:#000;overflow:hidden} #player{position:fixed;left:0;top:0;width:100vw;height:100vh;border:0}</style></head>
	<body><div id="player"></div>
	<script>
	var player;
	function onYouTubeIframeAPIReady() {
		player = new YT.Player('player', {
			videoId: '$videoId',
			width: '100%',
			height: '100%',
			playerVars: { autoplay: 1, controls: 0, rel: 0, playsinline: 1, iv_load_policy: 3, origin: '$origin' },
			events: {
				onReady: function (e) { e.target.playVideo(); },
				onStateChange: function (e) { PsyTrailer.state(e.data); },
				onError: function (e) { PsyTrailer.error(e.data); }
			}
		});
	}
	function psyToggle() { if (!player) return; if (player.getPlayerState() == 1) player.pauseVideo(); else player.playVideo(); }
	function psyPlay() { if (player) player.playVideo(); }
	function psyPause() { if (player) player.pauseVideo(); }
	function psySeek(s) { if (!player) return; player.seekTo(Math.max(0, player.getCurrentTime() + s), true); }
	function psyProgress() { if (!player || !player.getDuration) return; PsyTrailer.progress(player.getCurrentTime(), player.getDuration()); }
	setInterval(psyProgress, 500);
	</script>
	<script src="https://www.youtube.com/iframe_api"></script>
	</body></html>
""".trimIndent()
