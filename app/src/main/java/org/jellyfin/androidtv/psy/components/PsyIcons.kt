package org.jellyfin.androidtv.psy.components

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Lucide icons (ISC license) as stroke vectors on a 24×24 grid.
 */
object PsyIcons {
	val film by lazy {
		lucide(
			"film",
			"M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
			"M7 3v18", "M17 3v18", "M3 7.5h4", "M17 7.5h4", "M3 12h18", "M3 16.5h4", "M17 16.5h4",
		)
	}
	val tv by lazy { lucide("tv", "M4 7h16a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2z", "m17 2-5 5-5-5") }
	val folder by lazy {
		lucide("folder", "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z")
	}
	val search by lazy { lucide("search", "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14z", "m21 21-4.3-4.3") }
	val settings by lazy {
		lucide(
			"settings",
			"M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
			"M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z",
		)
	}
	val power by lazy { lucide("power", "M12 2v10", "M18.4 6.6a9 9 0 1 1-12.77.04") }
	val check by lazy { lucide("check", "M20 6 9 17l-5-5") }
	val menu by lazy { lucide("menu", "M4 6h16", "M4 12h16", "M4 18h16") }
	val play by lazy { lucide("play", "M6 3l14 9-14 9z") }
	val user by lazy { lucide("user", "M12 3a5 5 0 1 0 0 10a5 5 0 1 0 0-10z", "M20 21a8 8 0 0 0-16 0") }
	val stack by lazy { lucide("layers", "m12 2 10 5-10 5L2 7z", "m2 17 10 5 10-5", "m2 12 10 5 10-5") }
	val logOut by lazy { lucide("log-out", "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4", "m16 17 5-5-5-5", "M21 12H9") }
	val rotateCcw by lazy { lucide("rotate-ccw", "M3 12a9 9 0 1 0 9-9a9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5") }
	val clapperboard by lazy {
		lucide("clapperboard", "M20.2 6 3 11l-.9-2.4c-.3-1.1.3-2.2 1.3-2.5l13.5-4c1.1-.3 2.2.3 2.5 1.3Z", "m6.2 5.3 3.1 3.9", "m12.4 3.4 3.1 4", "M3 11h18v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2Z")
	}
	val music by lazy { lucide("music", "M9 18V5l12-2v13", "M6 15a3 3 0 1 0 0 6a3 3 0 1 0 0-6z", "M18 13a3 3 0 1 0 0 6a3 3 0 1 0 0-6z") }
	val pause by lazy { lucide("pause", "M7 4h3v16H7z", "M14 4h3v16h-3z") }
	val heart by lazy { lucide("heart", "M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7z") }
	val maximize by lazy { lucide("maximize", "M8 3H5a2 2 0 0 0-2 2v3", "M21 8V5a2 2 0 0 0-2-2h-3", "M3 16v3a2 2 0 0 0 2 2h3", "M16 21h3a2 2 0 0 0 2-2v-3") }
	val stop by lazy { lucide("square", "M6 6h12v12H6z") }
	val skipBack by lazy { lucide("skip-back", "M19 20 9 12l10-8z", "M5 19V5") }
	val skipForward by lazy { lucide("skip-forward", "m5 4 10 8-10 8z", "M19 5v14") }
	val rewind by lazy { lucide("rewind", "M11 19 2 12l9-7z", "M22 19l-9-7 9-7z") }
	val fastForward by lazy { lucide("fast-forward", "m13 19 9-7-9-7z", "M2 19l9-7-9-7z") }
	val shuffle by lazy {
		lucide("shuffle", "m18 14 4 4-4 4", "m18 2 4 4-4 4", "M2 18h1.97a4 4 0 0 0 3.3-1.7l5.46-8.6A4 4 0 0 1 16.03 6H22", "M2 6h1.97a4 4 0 0 1 3.3 1.7l.6.95", "M22 18h-5.97a4 4 0 0 1-3.3-1.7l-.6-.95")
	}
	val repeat by lazy { lucide("repeat", "m17 2 4 4-4 4", "M3 11v-1a4 4 0 0 1 4-4h14", "m7 22-4-4 4-4", "M21 13v1a4 4 0 0 1-4 4H3") }
	val bluetooth by lazy { lucide("bluetooth", "m7 7 10 10-5 5V2l5 5L7 17") }
	val lyrics by lazy { lucide("text", "M17 6H3", "M21 12H3", "M15 18H3") }
	val image by lazy {
		lucide("image", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M9 7a2 2 0 1 0 0 4a2 2 0 1 0 0-4z", "m21 15-3.09-3.09a2 2 0 0 0-2.82 0L6 21")
	}
	val volume by lazy { lucide("volume-2", "M11 5 6 9H2v6h4l5 4z", "M15.54 8.46a5 5 0 0 1 0 7.07", "M19.07 4.93a10 10 0 0 1 0 14.14") }
	// Media flag symbols (design "Flags", style A)
	val monitor by lazy { lucide("monitor", "M4 4h16a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z", "M8 21h8", "M12 17v4") }
	val sun by lazy { lucide("sun", "M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8z", "M12 2v2", "M12 20v2", "M4.93 4.93l1.41 1.41", "M17.66 17.66l1.41 1.41", "M2 12h2", "M20 12h2", "M6.34 17.66l-1.41 1.41", "M19.07 4.93l-1.41 1.41") }
	val filmStrip by lazy { lucide("film-strip", "M3 5h18v14H3z", "M7 5v14", "M17 5v14") }
	val speakers by lazy { lucide("speakers", "M4 5h6v6H4z", "M14 5h6v6h-6z", "M9 15h6v5H9z") }
	val waves by lazy { lucide("audio-waves", "M3 12h2", "M7 8v8", "M11 4v16", "M15 7v10", "M19 10v4") }
	val languages by lazy { lucide("languages", "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20z", "M2 12h20", "M12 2a15 15 0 0 1 0 20", "M12 2a15 15 0 0 0 0 20") }
	val info by lazy { lucide("info", "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20z", "M12 16v-4", "M12 8h.01") }

	private fun lucide(name: String, vararg paths: String): ImageVector {
		val builder = ImageVector.Builder(
			name = name,
			defaultWidth = 24.dp,
			defaultHeight = 24.dp,
			viewportWidth = 24f,
			viewportHeight = 24f,
		)
		for (path in paths) {
			builder.addPath(
				pathData = addPathNodes(path),
				fill = null,
				stroke = SolidColor(Color.White),
				strokeLineWidth = 2f,
				strokeLineCap = StrokeCap.Round,
				strokeLineJoin = StrokeJoin.Round,
			)
		}
		return builder.build()
	}
}
