package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

class PsyListKeyTests : FunSpec({
	test("the same track twice in a playlist gets two list keys") {
		val track = UUID.randomUUID()
		val level = PsyLibraryLevel.PlaylistTracks(UUID.randomUUID())
		val first = libraryLine(BaseItemDto(id = track, type = BaseItemKind.AUDIO, name = "Lied A", playlistItemId = "p1"), level)
		val second = libraryLine(BaseItemDto(id = track, type = BaseItemKind.AUDIO, name = "Lied A", playlistItemId = "p2"), level)
		first.listKey shouldNotBe second.listKey
	}

	test("outside playlists the item id is the key") {
		val id = UUID.randomUUID()
		libraryLine(BaseItemDto(id = id, type = BaseItemKind.MOVIE, name = "Film A"), PsyLibraryLevel.Movies(UUID.randomUUID())).listKey shouldBe id
	}
})
