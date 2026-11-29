package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import java.util.UUID

class PsyLibraryOptionsTests : FunSpec({
	val id = UUID.randomUUID()

	test("sort options per level") {
		sortOptions(PsyLibraryLevel.Movies(id)) shouldBe listOf(
			PsyLibrarySort.TITLE, PsyLibrarySort.ADDED, PsyLibrarySort.PREMIERE, PsyLibrarySort.RATING,
			PsyLibrarySort.OFFICIAL_RATING, PsyLibrarySort.PLAYED, PsyLibrarySort.RUNTIME,
		)
		sortOptions(PsyLibraryLevel.Shows(id)) shouldBe listOf(PsyLibrarySort.TITLE, PsyLibrarySort.SHOW_ADDED, PsyLibrarySort.PREMIERE, PsyLibrarySort.RATING)
		sortOptions(PsyLibraryLevel.Files(id)) shouldBe listOf(PsyLibrarySort.TITLE, PsyLibrarySort.ADDED)
		sortOptions(PsyLibraryLevel.Collection(id)) shouldBe emptyList()
		sortOptions(PsyLibraryLevel.Seasons(id)) shouldBe emptyList()
	}

	test("the played filter cycles all → unwatched → watched → all") {
		nextPlayedFilter(null) shouldBe false
		nextPlayedFilter(false) shouldBe true
		nextPlayedFilter(true) shouldBe null
		playedFilterLabel(null) shouldBe "Alle"
		playedFilterLabel(false) shouldBe "Ungesehen"
		playedFilterLabel(true) shouldBe "Gesehen"
	}

	test("stored sort is found again, unknown falls back to title") {
		sortFromStored(ItemSortBy.DATE_CREATED, PsyLibraryLevel.Movies(id)) shouldBe PsyLibrarySort.ADDED
		sortFromStored(ItemSortBy.DATE_LAST_CONTENT_ADDED, PsyLibraryLevel.Shows(id)) shouldBe PsyLibrarySort.SHOW_ADDED
		sortFromStored(ItemSortBy.ALBUM, PsyLibraryLevel.Movies(id)) shouldBe PsyLibrarySort.TITLE
		sortFromStored(ItemSortBy.RUNTIME, PsyLibraryLevel.Files(id)) shouldBe PsyLibrarySort.TITLE
	}

	test("stored played filter text round trips") {
		listOf(null, false, true).forEach { playedFromStored(playedToStored(it), unwatchedOnly = false) shouldBe it }
		// Upstream's "unwatched only" switch counts when nothing of our own is stored yet
		playedFromStored("", unwatchedOnly = true) shouldBe false
	}

	test("reversing the order flips ascending and descending, and the query uses it") {
		reversedOrder(SortOrder.ASCENDING) shouldBe SortOrder.DESCENDING
		reversedOrder(SortOrder.DESCENDING) shouldBe SortOrder.ASCENDING
		libraryQuery(PsyLibraryLevel.Movies(id), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0, order = SortOrder.DESCENDING)!!
			.sortOrder shouldBe listOf(SortOrder.DESCENDING)
	}
	test("a stored sort this level does not offer falls back to its own direction too") {
		// Upstream stored "Random, descending": Titel, but A → Z, not Z → A.
		orderFromStored(ItemSortBy.RANDOM, SortOrder.DESCENDING, PsyLibrarySort.TITLE) shouldBe SortOrder.ASCENDING
		orderFromStored(ItemSortBy.SORT_NAME, SortOrder.DESCENDING, PsyLibrarySort.TITLE) shouldBe SortOrder.DESCENDING
	}
})
