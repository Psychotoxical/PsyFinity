package org.jellyfin.androidtv.psy.library

import java.text.Normalizer

/** Everything that does not start with A–Z: digits, signs, other scripts. */
const val PSY_LETTER_OTHER = '#'

val psyLetters: List<Char> = listOf(PSY_LETTER_OTHER) + ('A'..'Z')

/** The letter a title sits under. Expects the server's sort name, where leading articles are already gone. */
fun letterOf(sortName: String?): Char {
	val first = Normalizer.normalize(sortName.orEmpty().trim(), Normalizer.Form.NFD).firstOrNull()?.uppercaseChar()
	return if (first != null && first in 'A'..'Z') first else PSY_LETTER_OTHER
}

/** Index of the first line per letter, for the whole list in its order; letters without lines are missing. */
fun letterIndex(letters: List<Char>): Map<Char, Int> = buildMap {
	letters.forEachIndexed { index, letter -> if (letter !in this) put(letter, index) }
}

/** The next letter with lines in direction [step] (1 or -1); stays on [current] at the end. */
fun nextLetter(current: Char, step: Int, used: Set<Char>): Char {
	var position = psyLetters.indexOf(current) + step
	while (position in psyLetters.indices) {
		if (psyLetters[position] in used) return psyLetters[position]
		position += step
	}
	return current
}

/** Letters fit movies and series sorted by title; in any other order a letter has no place in the list. */
fun offersLetters(level: PsyLibraryLevel, sort: PsyLibrarySort): Boolean =
	sort == PsyLibrarySort.TITLE && (level is PsyLibraryLevel.Movies || level is PsyLibraryLevel.Shows)

/** Right opens the letters where nothing lies to the right: always in lists, from the last card of a grid line. Rows scroll sideways. */
fun rightOpensLetters(view: PsyLibraryView, index: Int, count: Int): Boolean = when {
	view.row -> false
	else -> index % view.columns == view.columns - 1 || index == count - 1
}
