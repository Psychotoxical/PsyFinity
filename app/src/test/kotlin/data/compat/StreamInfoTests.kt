package org.jellyfin.androidtv.data.compat

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod

class StreamInfoTests : FunSpec({
	fun stream(index: Int, type: MediaStreamType, method: SubtitleDeliveryMethod? = null) = mockk<MediaStream> {
		every { this@mockk.index } returns index
		every { this@mockk.type } returns type
		every { deliveryMethod } returns method
	}

	fun info(default: Int?, vararg streams: MediaStream) = StreamInfo().apply {
		mediaSource = mockk<MediaSourceInfo> {
			every { defaultSubtitleStreamIndex } returns default
			every { mediaStreams } returns streams.toList()
		}
	}

	test("the default subtitle is found by its stream number, not by its place in the list") {
		info(
			7,
			stream(0, MediaStreamType.VIDEO),
			stream(3, MediaStreamType.SUBTITLE, SubtitleDeliveryMethod.ENCODE),
			stream(7, MediaStreamType.SUBTITLE, SubtitleDeliveryMethod.EXTERNAL),
		).subtitleDeliveryMethod shouldBe SubtitleDeliveryMethod.EXTERNAL
	}

	test("a missing subtitle stream or media source means no subtitles") {
		info(7, stream(0, MediaStreamType.VIDEO)).subtitleDeliveryMethod shouldBe SubtitleDeliveryMethod.DROP
		info(null).subtitleDeliveryMethod shouldBe SubtitleDeliveryMethod.DROP
		StreamInfo().subtitleDeliveryMethod shouldBe SubtitleDeliveryMethod.DROP
	}
})
