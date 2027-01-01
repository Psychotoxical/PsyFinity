package org.jellyfin.playback.core

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldNotContain
import org.jellyfin.playback.core.queue.order.ShuffleOrderIndexProvider

class ShuffleOrderTests : FunSpec({
	test("every other title comes up once, the current one does not") {
		// Repeated, since a wrong pick only shows up by chance
		repeat(50) {
			val order = ShuffleOrderIndexProvider()
			order.provideIndices(20, 10, emptyList(), 3) shouldContainExactlyInAnyOrder ((0..9) - 3)
		}
	}

	test("looking further ahead keeps what was announced") {
		repeat(50) {
			val order = ShuffleOrderIndexProvider()
			val first = order.provideIndices(1, 10, emptyList(), 0).toList()
			order.provideIndices(1, 10, emptyList(), 0).toList() shouldContainExactly first
			order.provideIndices(5, 10, emptyList(), 0).take(1) shouldContainExactly first
		}
	}

	test("an announced title that is played early does not come again") {
		val order = ShuffleOrderIndexProvider()
		val chosen = order.provideIndices(5, 6, emptyList(), 0).last()
		order.provideIndices(5, 6, listOf(0), chosen) shouldNotContain chosen
	}

	test("the same title in the history several times does not end the shuffle") {
		ShuffleOrderIndexProvider().provideIndices(5, 5, List(5) { 0 }, 0) shouldContainExactlyInAnyOrder listOf(1, 2, 3, 4)
	}
})
