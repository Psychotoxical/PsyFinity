package org.jellyfin.androidtv.psy.info

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.psy.library.PsyLibraryLevel
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

class PsyInfoNavigationTests : FunSpec({
	fun item(type: BaseItemKind, seriesId: UUID? = null) =
		BaseItemDto(id = UUID.randomUUID(), type = type, name = "Name A", seriesId = seriesId, seriesName = "Serie A")

	test("movies, episodes and files open the info page") {
		listOf(BaseItemKind.MOVIE, BaseItemKind.EPISODE, BaseItemKind.VIDEO, BaseItemKind.MUSIC_VIDEO).forEach {
			val i = item(it)
			infoTarget(i) shouldBe PsyInfoTarget.Info(i.id)
		}
	}

	test("a series opens its seasons, a season its episodes") {
		val series = item(BaseItemKind.SERIES)
		infoTarget(series) shouldBe PsyInfoTarget.List(PsyLibraryLevel.Seasons(series.id), "Serien", "Name A")
		val seriesId = UUID.randomUUID()
		val season = item(BaseItemKind.SEASON, seriesId)
		infoTarget(season) shouldBe PsyInfoTarget.List(PsyLibraryLevel.Episodes(seriesId, season.id), "Name A", "Serie A")
	}

	test("a collection opens its movies, a person the actor page") {
		val boxSet = item(BaseItemKind.BOX_SET)
		infoTarget(boxSet) shouldBe PsyInfoTarget.List(PsyLibraryLevel.Collection(boxSet.id), "Filme", "Name A")
		val person = item(BaseItemKind.PERSON)
		infoTarget(person) shouldBe PsyInfoTarget.List(PsyLibraryLevel.Person(person.id), "Schauspieler", "Name A")
	}
	test("an artist opens its albums, an album its tracks, a track the tracks of its album") {
		val artist = item(BaseItemKind.MUSIC_ARTIST)
		infoTarget(artist) shouldBe PsyInfoTarget.List(PsyLibraryLevel.ArtistAlbums(artist.id), "Musik", "Name A")
		val album = item(BaseItemKind.MUSIC_ALBUM).copy(albumArtist = "Band A")
		infoTarget(album) shouldBe PsyInfoTarget.List(PsyLibraryLevel.AlbumTracks(album.id), "Band A", "Name A")
		val albumId = UUID.randomUUID()
		val track = item(BaseItemKind.AUDIO).copy(albumId = albumId, album = "Album A", albumArtist = "Band A")
		infoTarget(track) shouldBe PsyInfoTarget.List(PsyLibraryLevel.AlbumTracks(albumId), "Band A", "Album A")
		val loose = item(BaseItemKind.AUDIO)
		infoTarget(loose) shouldBe PsyInfoTarget.Upstream(loose.id)
	}

	test("playlists, live tv and photos keep the upstream details page") {
		listOf(BaseItemKind.PLAYLIST, BaseItemKind.PROGRAM, BaseItemKind.TV_CHANNEL, BaseItemKind.PHOTO).forEach {
			val i = item(it)
			infoTarget(i) shouldBe PsyInfoTarget.Upstream(i.id)
		}
	}
})
