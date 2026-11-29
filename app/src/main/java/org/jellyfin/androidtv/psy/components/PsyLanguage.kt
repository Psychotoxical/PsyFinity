package org.jellyfin.androidtv.psy.components

import android.content.res.Configuration
import java.util.Locale

/**
 * Language of the Psy screens: German on German devices, English everywhere else.
 * Set when the app starts and when the device language changes; German by default (tests, first frame).
 */
object PsyLanguage {
	@Volatile
	var german: Boolean = true

	fun isGerman(language: String?): Boolean = language == "de"

	/** Locale for language names ("Deutsch" / "German") and decimals ("7,4" / "7.4"). */
	val locale: Locale get() = if (german) Locale.GERMAN else Locale.ENGLISH

	fun update(configuration: Configuration) {
		german = isGerman(configuration.locales[0]?.language)
	}
}

/** The text for the current language: [de] on German devices, [en] otherwise. */
fun tr(de: String, en: String): String = if (PsyLanguage.german) de else en

/** "1 Film", "3 Filme" / "1 movie", "3 movies". */
fun count(n: Int, deOne: String, deMany: String, enOne: String, enMany: String): String =
	"$n " + if (PsyLanguage.german) (if (n == 1) deOne else deMany) else (if (n == 1) enOne else enMany)
