package org.jellyfin.androidtv.psy.log

import android.util.Log
import timber.log.Timber

private const val ADDRESS = "<address>"

private val replacements = listOf(
	Regex("""\b(?:https?|wss?)://[^\s"'<>]+""", RegexOption.IGNORE_CASE) to ADDRESS,
	Regex("""\b(api_?key|secret|(?:access_?)?token)=[^&\s"']+""", RegexOption.IGNORE_CASE) to "$1=<hidden>",
	Regex("""\b(resolve host )"[^"]+"""", RegexOption.IGNORE_CASE) to "$1$ADDRESS",
	Regex("""\b(connect to |hostname )\S*[./:]\S*""", RegexOption.IGNORE_CASE) to "$1$ADDRESS",
	Regex("""\b\d{1,3}(?:\.\d{1,3}){3}(?::\d+)?\b""") to ADDRESS,
)

/** Takes addresses and keys out of a log text; network errors carry them in their message. */
fun redactLog(text: String): String = replacements.fold(text) { current, (pattern, replacement) -> pattern.replace(current, replacement) }

/** Writes to the system log without addresses and keys. Details below "info" only in development builds. */
class PsyLogTree(private val verbose: Boolean) : Timber.DebugTree() {
	public override fun isLoggable(tag: String?, priority: Int): Boolean = verbose || priority >= Log.INFO

	// The message already ends with the stack trace of a throwable.
	override fun log(priority: Int, tag: String?, message: String, t: Throwable?) = super.log(priority, tag, redactLog(message), t)
}
