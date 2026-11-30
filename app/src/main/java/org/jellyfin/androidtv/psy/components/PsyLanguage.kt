package org.jellyfin.androidtv.psy.components

import android.content.Context
import android.content.res.Configuration
import timber.log.Timber
import java.util.Locale

/**
 * Language of the Psy screens. German and English are written into the code (tr with a German and an English text);
 * every further language is one file `assets/psy-i18n/<code>.tsv` that translates the English texts
 * (see docs/translations.md). The choice in Settings wins; "system" follows the device when there
 * are texts for its language, else English.
 */
object PsyLanguage {
	/** Language code in use ("de", "en", "fr" …); German by default (tests, first frame). */
	@Volatile
	var code: String = "de"
		private set

	/** Texts of a further language; null for German and English. */
	@Volatile
	private var catalog: PsyCatalog? = null

	val german: Boolean get() = code == "de"

	/** Locale for language names ("Deutsch" / "German") and decimals ("7,4" / "7.4"). */
	val locale: Locale get() = Locale.forLanguageTag(code)

	fun set(code: String, catalog: PsyCatalog? = null) {
		this.catalog = if (code in BUILT_IN) null else catalog
		this.code = code
	}

	internal fun translate(en: String): String = catalog?.translate(en) ?: en

	/** The choice from Settings: "" follows the device. */
	fun choice(context: Context): String = prefs(context).getString(KEY_CHOICE, "").orEmpty()

	fun setChoice(context: Context, choice: String) {
		prefs(context).edit().putString(KEY_CHOICE, choice).commit()
	}

	/** German, English and every language with a file in assets/psy-i18n. */
	fun available(context: Context): List<String> = BUILT_IN + catalogCodes(context).filter { it !in BUILT_IN }.sorted()

	/** Picks the language for this device and loads its texts; called at start and when the device language changes. */
	fun apply(context: Context, configuration: Configuration = context.resources.configuration) {
		val system = systemLanguage(configuration)
		val chosen = resolveLanguage(choice(context), system, available(context))
		set(chosen, if (chosen in BUILT_IN) null else loadCatalog(context, chosen))
	}

	/**
	 * A context in the chosen language, so the texts that come from Android resources follow the
	 * choice too. Used by the application and every activity in attachBaseContext.
	 */
	fun wrap(base: Context): Context {
		val choice = choice(base)
		if (choice.isEmpty()) return base
		// Keep the region of the device: English on a German device still has the 24-hour clock.
		val region = android.content.res.Resources.getSystem().configuration.locales[0]?.country.orEmpty()
		val locale = runCatching { Locale.Builder().setLanguage(choice).setRegion(region).build() }.getOrDefault(Locale.forLanguageTag(choice))
		Locale.setDefault(locale)
		val configuration = Configuration(base.resources.configuration).apply { setLocale(locale) }
		return base.createConfigurationContext(configuration)
	}

	/** The device language, before any choice of ours is put on top. */
	private fun systemLanguage(configuration: Configuration): String? =
		android.content.res.Resources.getSystem().configuration.locales[0]?.language ?: configuration.locales[0]?.language

	private fun catalogCodes(context: Context): List<String> =
		runCatching { context.assets.list(CATALOG_DIR).orEmpty().filter { it.endsWith(".tsv") }.map { it.removeSuffix(".tsv") } }
			.getOrDefault(emptyList())

	private fun loadCatalog(context: Context, code: String): PsyCatalog? = runCatching {
		context.assets.open("$CATALOG_DIR/$code.tsv").bufferedReader().use { PsyCatalog.parse(it.readText()) }
	}.onFailure { Timber.w(it, "Language file for %s not readable", code) }.getOrNull()

	private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

	private val BUILT_IN = listOf("de", "en")
	private const val CATALOG_DIR = "psy-i18n"
	private const val PREFS = "psy_language"
	private const val KEY_CHOICE = "language"
}

/** The chosen language if there are texts for it, else the device language if there are, else English. */
fun resolveLanguage(choice: String?, system: String?, available: List<String>): String = when {
	!choice.isNullOrEmpty() && choice in available -> choice
	system != null && system in available -> system
	else -> "en"
}

/** "Deutsch", "English", "Français": every language named in itself. */
fun languageName(code: String): String {
	val locale = Locale.forLanguageTag(code)
	return locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
}

/**
 * Texts of a further language: one line per text, the English text, a tab, the translation.
 * `{}` stands for an inserted value (a number, a title); the translation takes them in order as `{}`
 * or by position as `{1}`, `{2}`. Lines starting with # and lines without a translation are skipped.
 */
class PsyCatalog private constructor(
	private val exact: Map<String, String>,
	private val patterns: List<Pair<Regex, String>>,
) {
	fun translate(en: String): String? {
		exact[en]?.let { return it }
		for ((regex, translation) in patterns) {
			val match = regex.matchEntire(en) ?: continue
			val values = match.groupValues.drop(1)
			var next = 0
			return PLACEHOLDER.replace(translation) { found ->
				val index = found.groupValues[1].toIntOrNull()?.minus(1) ?: next++
				values.getOrElse(index) { "" }
			}
		}
		return null
	}

	companion object {
		private val PLACEHOLDER = Regex("""\{(\d*)\}""")

		fun parse(text: String): PsyCatalog {
			val exact = mutableMapOf<String, String>()
			val patterns = mutableListOf<Pair<Regex, String>>()
			text.lineSequence()
				.map { it.trimEnd('\r') }
				.filter { it.isNotBlank() && !it.trimStart().startsWith("#") }
				.forEach { line ->
					val tab = line.indexOf('\t')
					if (tab < 0) return@forEach
					val key = line.substring(0, tab).trim()
					val translation = line.substring(tab + 1).trim()
					if (key.isEmpty() || translation.isEmpty()) return@forEach
					if ("{}" in key) {
						val regex = key.split("{}").joinToString("(.*?)") { Regex.escape(it) }
						patterns += Regex(regex) to translation
					} else {
						exact[key] = translation
					}
				}
			// The longest fixed text first, so "{} new episodes" wins over "{} episodes".
			return PsyCatalog(exact, patterns.sortedByDescending { it.first.pattern.replace("(.*?)", "").length })
		}
	}
}

/** The catalog key of an English text as written in the source: every `$value` and `${…}` becomes `{}`. */
fun catalogKey(source: String): String {
	val out = StringBuilder()
	var i = 0
	while (i < source.length) {
		val c = source[i]
		when {
			c == '\\' && i + 1 < source.length -> {
				out.append(
					when (val e = source[i + 1]) {
						'n' -> '\n'
						't' -> '\t'
						else -> e
					},
				)
				i += 2
			}
			c == '$' && i + 1 < source.length && source[i + 1] == '{' -> {
				var depth = 0
				var j = i + 1
				while (j < source.length) {
					if (source[j] == '{') depth++
					if (source[j] == '}') {
						depth--
						if (depth == 0) break
					}
					j++
				}
				out.append("{}")
				i = j + 1
			}
			c == '$' && i + 1 < source.length && (source[i + 1].isLetter() || source[i + 1] == '_') -> {
				var j = i + 1
				while (j < source.length && (source[j].isLetterOrDigit() || source[j] == '_')) j++
				out.append("{}")
				i = j
			}
			else -> {
				out.append(c)
				i++
			}
		}
	}
	return out.toString()
}

/** The text for the current language: [de] in German, [en] in English, the translation of [en] in any other. */
fun tr(de: String, en: String): String = when (PsyLanguage.code) {
	"de" -> de
	"en" -> en
	else -> PsyLanguage.translate(en)
}

/** "1 Film", "3 Filme" / "1 movie", "3 movies". */
fun count(n: Int, deOne: String, deMany: String, enOne: String, enMany: String): String =
	"$n " + if (n == 1) tr(deOne, enOne) else tr(deMany, enMany)
