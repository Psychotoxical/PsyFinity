package org.jellyfin.androidtv.psy.library

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.androidtv.psy.home.PsyMenuKind
import org.jellyfin.androidtv.psy.home.buildMenu
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.NameGuidPair
import org.jellyfin.sdk.model.api.SortOrder
import java.util.UUID

class PsyMusicTests : FunSpec({
	val view = UUID.randomUUID()
	fun item(type: BaseItemKind, name: String = "Name A") = BaseItemDto(id = UUID.randomUUID(), type = type, name = name)

	test("music lines: artist, album with year, track with number and length") {
		val artist = libraryLine(item(BaseItemKind.MUSIC_ARTIST).copy(albumCount = 3), PsyLibraryLevel.Artists(view))
		artist.kind shouldBe PsyLineKind.ARTIST
		artist.trailing shouldBe "3 Alben"

		val album = libraryLine(item(BaseItemKind.MUSIC_ALBUM).copy(productionYear = 1994), PsyLibraryLevel.ArtistAlbums(UUID.randomUUID()))
		album.kind shouldBe PsyLineKind.ALBUM
		album.trailing shouldBe "1994"

		val track = libraryLine(item(BaseItemKind.AUDIO, "Lied A").copy(indexNumber = 3, runTimeTicks = 2_450_000_000L), PsyLibraryLevel.AlbumTracks(UUID.randomUUID()))
		track.kind shouldBe PsyLineKind.TRACK
		track.title shouldBe "3. Lied A"
		track.trailing shouldBe "4:05"
	}

	test("the album list names the artist, the song list names the artist under the title") {
		val album = libraryLine(item(BaseItemKind.MUSIC_ALBUM).copy(albumArtist = "Band A"), PsyLibraryLevel.Albums(view))
		album.trailing shouldBe "Band A"
		val song = libraryLine(item(BaseItemKind.AUDIO, "Lied A").copy(indexNumber = 3, artists = listOf("Band A"), runTimeTicks = 600_000_000L), PsyLibraryLevel.Songs(view))
		song.title shouldBe "Lied A"
		song.role shouldBe "Band A"
		song.trailing shouldBe "1:00"
	}

	test("artist opens its albums, album opens its tracks, a track opens nothing") {
		val artist = libraryLine(item(BaseItemKind.MUSIC_ARTIST), PsyLibraryLevel.Artists(view))
		childLevel(artist, PsyLibraryLevel.Artists(view)) shouldBe PsyLibraryLevel.ArtistAlbums(artist.item.id)
		val album = libraryLine(item(BaseItemKind.MUSIC_ALBUM), PsyLibraryLevel.Albums(view))
		childLevel(album, PsyLibraryLevel.Albums(view)) shouldBe PsyLibraryLevel.AlbumTracks(album.item.id)
		val track = libraryLine(item(BaseItemKind.AUDIO), PsyLibraryLevel.AlbumTracks(album.item.id))
		childLevel(track, PsyLibraryLevel.AlbumTracks(album.item.id)) shouldBe null
	}

	test("music levels survive the trip through fragment arguments") {
		listOf(
			PsyLibraryLevel.Genres(view),
			PsyLibraryLevel.GenreAlbums(view, UUID.randomUUID()),
			PsyLibraryLevel.Playlists(view),
			PsyLibraryLevel.PlaylistTracks(UUID.randomUUID()),
			PsyLibraryLevel.Artists(view),
			PsyLibraryLevel.ArtistAlbums(UUID.randomUUID()),
			PsyLibraryLevel.AlbumTracks(UUID.randomUUID()),
			PsyLibraryLevel.Albums(view),
			PsyLibraryLevel.Songs(view),
		).forEach { decodeLevel(encodeLevel(it)) shouldBe it }
	}

	test("queries: albums of an artist by year, tracks by disc and number") {
		val artist = UUID.randomUUID()
		val albums = libraryQuery(PsyLibraryLevel.ArtistAlbums(artist), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0)!!
		albums.includeItemTypes shouldBe listOf(BaseItemKind.MUSIC_ALBUM)
		albums.albumArtistIds shouldBe listOf(artist)
		albums.sortBy shouldBe listOf(ItemSortBy.PRODUCTION_YEAR, ItemSortBy.SORT_NAME)
		albums.sortOrder shouldBe listOf(SortOrder.DESCENDING, SortOrder.ASCENDING)

		val album = UUID.randomUUID()
		val tracks = libraryQuery(PsyLibraryLevel.AlbumTracks(album), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0)!!
		tracks.parentId shouldBe album
		tracks.includeItemTypes shouldBe listOf(BaseItemKind.AUDIO)
		tracks.sortBy shouldBe listOf(ItemSortBy.PARENT_INDEX_NUMBER, ItemSortBy.INDEX_NUMBER, ItemSortBy.SORT_NAME)

		val songs = libraryQuery(PsyLibraryLevel.Songs(view), PsyLibrarySort.ADDED, PsyLibraryFilter(), 0)!!
		songs.includeItemTypes shouldBe listOf(BaseItemKind.AUDIO)
		songs.recursive shouldBe true
		songs.sortBy shouldBe listOf(ItemSortBy.DATE_CREATED, ItemSortBy.SORT_NAME)

		libraryQuery(PsyLibraryLevel.Artists(view), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0) shouldBe null
		val artists = artistsQuery(view, 0, 100)
		artists.parentId shouldBe view
		artists.sortBy shouldBe listOf(ItemSortBy.SORT_NAME)
	}

	test("the music area cycles artists, albums, songs and keeps the library") {
		nextMusicArea(PsyLibraryLevel.Artists(view)) shouldBe PsyLibraryLevel.Albums(view)
		nextMusicArea(PsyLibraryLevel.Albums(view)) shouldBe PsyLibraryLevel.Songs(view)
		nextMusicArea(PsyLibraryLevel.Songs(view)) shouldBe PsyLibraryLevel.Genres(view)
		nextMusicArea(PsyLibraryLevel.Genres(view)) shouldBe PsyLibraryLevel.Playlists(view)
		nextMusicArea(PsyLibraryLevel.Playlists(view)) shouldBe PsyLibraryLevel.Artists(view)
		nextMusicArea(PsyLibraryLevel.ArtistAlbums(view)) shouldBe null
		musicAreaLabel(PsyLibraryLevel.Songs(view)) shouldBe "Titel"
	}

	test("genres open their albums, playlists their tracks in playlist order") {
		val genre = libraryLine(item(BaseItemKind.MUSIC_GENRE, "Genre A"), PsyLibraryLevel.Genres(view))
		genre.kind shouldBe PsyLineKind.GENRE
		childLevel(genre, PsyLibraryLevel.Genres(view)) shouldBe PsyLibraryLevel.GenreAlbums(view, genre.item.id)
		val playlist = libraryLine(item(BaseItemKind.PLAYLIST, "Liste A").copy(childCount = 12), PsyLibraryLevel.Playlists(view))
		playlist.kind shouldBe PsyLineKind.PLAYLIST
		playlist.trailing shouldBe "12 Titel"
		childLevel(playlist, PsyLibraryLevel.Playlists(view)) shouldBe PsyLibraryLevel.PlaylistTracks(playlist.item.id)

		val genreAlbums = libraryQuery(PsyLibraryLevel.GenreAlbums(view, genre.item.id), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0)!!
		genreAlbums.parentId shouldBe view
		genreAlbums.genreIds shouldBe listOf(genre.item.id)
		genreAlbums.includeItemTypes shouldBe listOf(BaseItemKind.MUSIC_ALBUM)

		val lists = libraryQuery(PsyLibraryLevel.Playlists(view), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0)!!
		lists.parentId shouldBe null
		lists.includeItemTypes shouldBe listOf(BaseItemKind.PLAYLIST)
		lists.mediaTypes shouldBe listOf(MediaType.AUDIO)

		val tracks = libraryQuery(PsyLibraryLevel.PlaylistTracks(playlist.item.id), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0)!!
		tracks.parentId shouldBe playlist.item.id
		tracks.sortBy shouldBe null

		// In a playlist the track keeps its name; the artist goes to the second line.
		val track = libraryLine(item(BaseItemKind.AUDIO, "Lied A").copy(indexNumber = 7, artists = listOf("Band A")), PsyLibraryLevel.PlaylistTracks(playlist.item.id))
		track.title shouldBe "Lied A"
		track.role shouldBe "Band A"

		libraryQuery(PsyLibraryLevel.Genres(view), PsyLibrarySort.TITLE, PsyLibraryFilter(), 0) shouldBe null
		genresQuery(view, 0, 100).parentId shouldBe view
	}

	test("lossless music shows bit depth and rate, lossy music its bitrate") {
		val flac = MediaStream(type = MediaStreamType.AUDIO, codec = "flac", bitDepth = 24, sampleRate = 96000, index = 0, isDefault = true, isForced = false, isExternal = false, isInterlaced = false, isHearingImpaired = false, isTextSubtitleStream = false, supportsExternalStream = false)
		musicAudioFlag(flac) shouldBe PsyMediaFlag("FLAC 24/96", true)
		musicAudioFlag(flac.copy(codec = "alac", bitDepth = 16, sampleRate = 44100)) shouldBe PsyMediaFlag("ALAC 16/44.1", true)
		musicAudioFlag(flac.copy(codec = "mp3", bitRate = 320_000, bitDepth = null)) shouldBe PsyMediaFlag("MP3 320 kbit/s", false)
	}

	test("music appears in the home menu and opens the artists") {
		val music = BaseItemDto(id = view, type = BaseItemKind.COLLECTION_FOLDER, name = "Musik", collectionType = CollectionType.MUSIC)
		val menu = buildMenu(listOf(music))
		menu.single().kind shouldBe PsyMenuKind.MUSIC
		menuDestinationLevel(menu.single()) shouldBe PsyLibraryLevel.Artists(view)
		userViewLevel(music) shouldBe PsyLibraryLevel.Artists(view)
	}

	test("left panel of an album: artist, year, number of tracks, length") {
		val album = item(BaseItemKind.MUSIC_ALBUM).copy(
			albumArtists = listOf(NameGuidPair(id = UUID.randomUUID(), name = "Band A")),
			albumArtist = "Band A",
			productionYear = 1994,
			childCount = 12,
			runTimeTicks = 3_000L * 10_000_000L,
		)
		val panel = leftPanel(album, PsyLibraryLevel.ArtistAlbums(UUID.randomUUID()), null)
		panel.tagline shouldBe "Band A"
		panel.meta shouldBe listOf("1994", "12 Titel", "50 min")
	}
})
