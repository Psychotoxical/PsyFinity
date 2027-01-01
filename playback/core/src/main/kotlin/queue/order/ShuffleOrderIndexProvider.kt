package org.jellyfin.playback.core.queue.order

internal class ShuffleOrderIndexProvider : OrderIndexProvider {
	private val nextIndices = mutableListOf<Int>()

	override fun reset() = nextIndices.clear()

	override fun provideIndices(
		amount: Int,
		size: Int,
		playedIndices: Collection<Int>,
		currentIndex: Int,
	): Collection<Int> {
		// A planned entry can be played early by choosing it in the queue
		nextIndices.removeAll { it == currentIndex || it in playedIndices || it >= size }

		if (nextIndices.size < amount) {
			(0 until size)
				.filterNot { it == currentIndex || it in playedIndices || it in nextIndices }
				.shuffled()
				.take(amount - nextIndices.size)
				.let(nextIndices::addAll)
		}

		return nextIndices.take(amount)
	}

	override fun notifyRemoved(index: Int) {
		nextIndices.removeAll { it == index }
		nextIndices.replaceAll { if (it > index) it - 1 else it }
	}

	override fun useNextIndex() {
		nextIndices.removeAt(0)
	}
}
