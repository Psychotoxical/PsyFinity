package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemSortBy
import java.util.UUID

class PsyFolderTests : FunSpec({
	val view = UUID.randomUUID()

	test("a file library switches between all files and its folders") {
		nextArea(PsyLibraryLevel.Files(view)) shouldBe PsyLibraryLevel.Folder(view, view)
		nextArea(PsyLibraryLevel.Folder(view, view)) shouldBe PsyLibraryLevel.Files(view)
		areaLabel(PsyLibraryLevel.Files(view)) shouldBe "Alle Dateien"
		areaLabel(PsyLibraryLevel.Folder(view, view)) shouldBe "Ordner"
		// Below the library root the area cannot change.
		nextArea(PsyLibraryLevel.Folder(view, UUID.randomUUID())) shouldBe null
	}

	test("folders open the next folder, files play") {
		val folder = libraryLine(BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.FOLDER, name = "Band A", childCount = 3), PsyLibraryLevel.Folder(view, view))
		folder.kind shouldBe PsyLineKind.FOLDER
		folder.trailing shouldBe "3 Einträge"
		childLevel(folder, PsyLibraryLevel.Folder(view, view)) shouldBe PsyLibraryLevel.Folder(view, folder.item.id)

		val video = libraryLine(BaseItemDto(id = UUID.randomUUID(), type = BaseItemKind.MUSIC_VIDEO, name = "Lied A.mkv", runTimeTicks = 2_450_000_000L), PsyLibraryLevel.Folder(view, folder.item.id))
		video.kind shouldBe PsyLineKind.FILE
		video.title shouldBe "Lied A"
		childLevel(video, PsyLibraryLevel.Folder(view, folder.item.id)) shouldBe null
	}

	test("a folder lists its own items only, by name") {
		val folder = UUID.randomUUID()
		val query = libraryQuery(PsyLibraryLevel.Folder(view, folder), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0)!!
		query.parentId shouldBe folder
		query.recursive shouldBe false
		query.includeItemTypes shouldBe null
		query.sortBy shouldBe listOf(ItemSortBy.IS_FOLDER, ItemSortBy.SORT_NAME)
	}

	test("folder levels survive the trip through fragment arguments") {
		val level = PsyLibraryLevel.Folder(view, UUID.randomUUID())
		decodeLevel(encodeLevel(level)) shouldBe level
	}
})
