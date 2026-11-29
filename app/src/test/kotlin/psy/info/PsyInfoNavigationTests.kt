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
	test("music, live tv and photos keep the upstream details page") {
		listOf(BaseItemKind.MUSIC_ALBUM, BaseItemKind.MUSIC_ARTIST, BaseItemKind.AUDIO, BaseItemKind.PLAYLIST, BaseItemKind.PROGRAM, BaseItemKind.TV_CHANNEL, BaseItemKind.PHOTO).forEach {
			val i = item(it)
			infoTarget(i) shouldBe PsyInfoTarget.Upstream(i.id)
		}
	}
})
