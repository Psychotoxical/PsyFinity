package org.jellyfin.androidtv.psy.player

import android.content.Context
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.playback.core.PlaybackManager
import org.jellyfin.playback.core.mediastream.MediaStreamFailure
import org.jellyfin.playback.core.queue.metadata

fun musicFailureMessage(failure: MediaStreamFailure): String = when {
	failure.unreachable -> tr("Der Server antwortet nicht. Mit Wiedergabe erneut versuchen.", "The server is not responding. Press play to try again.")
	else -> failure.entry.metadata.title.orEmpty().let { tr("„$it“ lässt sich nicht abspielen", "“$it” cannot be played") }
}

/** Shows a message when a title of the queue could not be started. */
fun PlaybackManager.showFailures(context: Context, scope: CoroutineScope) {
	var shown: Toast? = null
	streamFailures.onEach { failure ->
		// Several titles in a row would otherwise queue up their messages
		shown?.cancel()
		shown = Toast.makeText(context, musicFailureMessage(failure), Toast.LENGTH_LONG).also { it.show() }
	}.launchIn(scope)
}
