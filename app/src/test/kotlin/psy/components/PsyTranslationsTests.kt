package org.jellyfin.androidtv.psy.components

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.psy.home.PsyHomeTexts
import java.io.File

/**
 * Writes build/psy-i18n/template.tsv with every English text of the Psy screens, and for every
 * language file in src/main/assets/psy-i18n a list of the texts it does not have yet
 * (build/psy-i18n/<code>-missing.tsv). Missing texts show in English, so they never fail the build.
 */
class PsyTranslationsTests : FunSpec({
	test("English texts are read from tr(…) and count(…) in the source") {
		englishTexts("""tr("Abspielen", "Play")""") shouldBe listOf("Play")
		englishTexts("""tr("Gewünscht: ${'$'}{line.title}", "Wished: ${'$'}{line.title}")""") shouldBe listOf("Wished: {}")
		englishTexts("""tr("a ${'$'}{if (x) "b" else "c"}", "d ${'$'}{if (x) "e" else "f"}")""") shouldBe listOf("d {}")
		englishTexts("""count(n, "Film", "Filme", "movie", "movies")""") shouldBe listOf("movie", "movies")
		englishTexts("""tr(german, english)""") shouldBe emptyList()
		englishTexts("""str("a", "b")""") shouldBe emptyList()
	}

	test("the template has every text of the Psy screens") {
		val source = File("src/main/java")
		val keys = (
			source.walkTopDown().filter { it.extension == "kt" }.flatMap { englishTexts(it.readText()) } + homeTexts()
		).distinct().sorted().toList()

		keys shouldContain "Play"
		keys shouldContain "{} min left"

		val out = File("build/psy-i18n").apply { mkdirs() }
		File(out, "template.tsv").writeText(TEMPLATE_HEAD + keys.joinToString("") { "$it\t\n" })
		File("src/main/assets/psy-i18n").listFiles { f -> f.extension == "tsv" }.orEmpty().forEach { file ->
			val have = file.readLines().filter { '\t' in it }.map { it.substringBefore('\t').trim() }.toSet()
			File(out, "${file.nameWithoutExtension}-missing.tsv").writeText(keys.filter { it !in have }.joinToString("") { "$it\t\n" })
		}
	}
})

private const val TEMPLATE_HEAD = "# English text<TAB>translation. {} is a value put in (number, title); use {} or {1}, {2} in the translation.\n"

/** The home texts are plain English, not tr(…): rendered with sample numbers, every number becomes {}. */
private fun homeTexts(): List<String> {
	val e = PsyHomeTexts.English
	val samples = listOf(1, 7)
	return buildList {
		add(e.movie); add(e.musicVideo); add(e.video); add(e.today); add(e.yesterday)
		samples.forEach { n ->
			add(e.remaining(n.toLong())); add(e.newEpisodes(n)); add(e.daysAgo(n.toLong()))
			add(e.showSummary(n)); add(e.fileSummary(n))
			samples.forEach { m -> add(e.movieSummary(n, m - 1)); add(e.musicSummary(n, m)) }
		}
	}.map { it.replace(Regex("""\d+"""), "{}") }
}

/** English texts of tr(de, en) and count(n, deOne, deMany, enOne, enMany) calls with literal arguments. */
internal fun englishTexts(code: String): List<String> = buildList {
	for (call in Regex("""(?<![\w.])(tr|count)\(""").findAll(code)) {
		val args = literalArgs(code, call.range.last + 1)
		when (call.groupValues[1]) {
			"tr" -> if (args.size >= 2 && args[0] != null && args[1] != null) add(catalogKey(args[1]!!))
			"count" -> if (args.size >= 5) listOfNotNull(args[3], args[4]).forEach { add(catalogKey(it)) }
		}
	}
}

/** The arguments of a call up to its closing parenthesis: the raw text of string literals, null for anything else. */
private fun literalArgs(code: String, start: Int): List<String?> {
	val args = mutableListOf<String?>()
	var i = start
	var depth = 0
	var current: String? = null
	var other = false
	while (i < code.length) {
		val c = code[i]
		when {
			c == '"' -> {
				val end = stringEnd(code, i)
				if (depth == 0) if (current == null && !other) current = code.substring(i + 1, end) else other = true
				i = end + 1
				continue
			}
			c == '(' || c == '[' || c == '{' -> { depth++; other = true }
			(c == ')' || c == ']' || c == '}') && depth > 0 -> depth--
			c == ')' -> { args += if (other) null else current; return args }
			c == ',' && depth == 0 -> { args += if (other) null else current; current = null; other = false }
			!c.isWhitespace() -> other = true
		}
		i++
	}
	return args
}

/** Index of the quote that closes the string literal opening at [open], skipping escapes and ${…}. */
private fun stringEnd(code: String, open: Int): Int {
	var i = open + 1
	while (i < code.length) {
		when {
			code[i] == '\\' -> i++
			code[i] == '$' && i + 1 < code.length && code[i + 1] == '{' -> {
				var depth = 0
				i++
				while (i < code.length) {
					if (code[i] == '"') i = stringEnd(code, i)
					else if (code[i] == '{') depth++
					else if (code[i] == '}') { depth--; if (depth == 0) break }
					i++
				}
			}
			code[i] == '"' -> return i
		}
		i++
	}
	return code.length - 1
}
