package org.jellyfin.androidtv.psy.player

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.longs.shouldBeBetween
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.shouldBe

private const val MINUTE = 60_000L
private const val MOVIE = 144 * MINUTE

class PsySeekTests : FunSpec({
	fun scrubber() = PsyScrubber(forwardMs = 30_000, backMs = 10_000)

	test("a press moves by the configured step in its direction") {
		scrubber().press(direction = 1, time = 0, position = 10 * MINUTE, max = MOVIE) shouldBe 10 * MINUTE + 30_000
		scrubber().press(direction = -1, time = 0, position = 10 * MINUTE, max = MOVIE) shouldBe 10 * MINUTE - 10_000
	}

	test("several presses add up, even while the player still reports the old position") {
		val scrubber = scrubber()
		repeat(4) { scrubber.press(direction = 1, time = it * 300L, position = 10 * MINUTE, max = MOVIE) }
		scrubber.target shouldBe 12 * MINUTE
	}

	test("the target stays between the start and the end") {
		scrubber().press(direction = -1, time = 0, position = 4_000, max = MOVIE) shouldBe 0
		scrubber().press(direction = 1, time = 0, position = MOVIE - 1_000, max = MOVIE) shouldBe MOVIE
	}

	test("holding starts slowly and gets faster") {
		val scrubber = scrubber()
		scrubber.press(direction = 1, time = 0, position = 0, max = MOVIE)
		val seconds = (1..6).map { second ->
			val before = scrubber.target!!
			for (time in (second - 1) * 1_000L + 100..second * 1_000L step 100) scrubber.hold(time)
			scrubber.target!! - before
		}
		seconds[0] shouldBe 30_000
		seconds.zipWithNext().forEach { (slower, faster) -> faster shouldBeGreaterThan slower - 1 }
		seconds.last() shouldBe 600_000
	}

	test("the distance depends on the time held, not on how often the remote repeats the key") {
		fun held(interval: Long) = scrubber().run {
			press(direction = 1, time = 0, position = 0, max = MOVIE)
			for (time in interval..3_000L step interval) hold(time)
			target!!
		}
		val slow = held(200)
		held(50).shouldBeBetween(slow - 20_000, slow + 20_000)
	}

	test("short videos scroll more slowly") {
		holdSpeed(heldMs = 10_000, durationMs = 20 * MINUTE) shouldBe 120
		holdSpeed(heldMs = 10_000, durationMs = MOVIE) shouldBe 600
		holdSpeed(heldMs = 10_000, durationMs = MINUTE) shouldBe 30
	}

	test("releasing tells a held key from a short press, taking the target ends the search") {
		val scrubber = scrubber()
		scrubber.press(direction = 1, time = 0, position = 0, max = MOVIE)
		scrubber.held shouldBe false
		scrubber.hold(500)
		scrubber.held shouldBe true
		scrubber.take() shouldBe scrubber().run {
			press(direction = 1, time = 0, position = 0, max = MOVIE)
			hold(500)
		}
		scrubber.target shouldBe null
		scrubber.take() shouldBe null
	}

	val chapters = listOf(0L, 5 * MINUTE, 12 * MINUTE)

	test("next chapter, and nothing after the last one") {
		chapterTarget(chapters, position = 6 * MINUTE, direction = 1) shouldBe 12 * MINUTE
		chapterTarget(chapters, position = 5 * MINUTE, direction = 1) shouldBe 12 * MINUTE
		chapterTarget(chapters, position = 13 * MINUTE, direction = 1) shouldBe null
	}

	test("previous goes to the start of the chapter first, then to the one before") {
		chapterTarget(chapters, position = 6 * MINUTE, direction = -1) shouldBe 5 * MINUTE
		chapterTarget(chapters, position = 5 * MINUTE + 2_000, direction = -1) shouldBe 0
		chapterTarget(chapters, position = 1_000, direction = -1) shouldBe 0
	}

	test("a jump during a stream rebuild is kept, the last one wins") {
		val queue = PsySeekQueue()
		queue.start(1_000) shouldBe true
		queue.start(2_000) shouldBe false
		queue.start(3_000) shouldBe false
		queue.finish() shouldBe 3_000
		queue.start(3_000) shouldBe true
		queue.finish() shouldBe -1
		queue.start(4_000) shouldBe true
		queue.start(5_000)
		queue.reset()
		queue.start(6_000) shouldBe true
	}
})
