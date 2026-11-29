package org.jellyfin.androidtv.psy.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.psy.library.PsyMark
import org.jellyfin.androidtv.psy.library.PsyMarkKind
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import org.koin.compose.koinInject

/** Wordmarks drawn in entwurf/flags/psyfinity-wordmarks.vectorcraft, by [PsyMark.drawable]. Listed here so resource shrinking keeps them. */
private val wordmarks = mapOf(
	"audio_aac" to R.drawable.psy_flag_audio_aac,
	"audio_ac3" to R.drawable.psy_flag_audio_ac3,
	"audio_atmos" to R.drawable.psy_flag_audio_atmos,
	"audio_dts" to R.drawable.psy_flag_audio_dts,
	"audio_dts_hd_hra" to R.drawable.psy_flag_audio_dts_hd_hra,
	"audio_dts_hd_ma" to R.drawable.psy_flag_audio_dts_hd_ma,
	"audio_dtsx" to R.drawable.psy_flag_audio_dtsx,
	"audio_eac3" to R.drawable.psy_flag_audio_eac3,
	"audio_flac" to R.drawable.psy_flag_audio_flac,
	"audio_mp2" to R.drawable.psy_flag_audio_mp2,
	"audio_mp3" to R.drawable.psy_flag_audio_mp3,
	"audio_opus" to R.drawable.psy_flag_audio_opus,
	"audio_pcm" to R.drawable.psy_flag_audio_pcm,
	"audio_truehd" to R.drawable.psy_flag_audio_truehd,
	"audio_vorbis" to R.drawable.psy_flag_audio_vorbis,
	"channels_1_0" to R.drawable.psy_flag_channels_1_0,
	"channels_2_0" to R.drawable.psy_flag_channels_2_0,
	"channels_5_1" to R.drawable.psy_flag_channels_5_1,
	"channels_6_1" to R.drawable.psy_flag_channels_6_1,
	"channels_7_1" to R.drawable.psy_flag_channels_7_1,
	"hdr_dolby_vision" to R.drawable.psy_flag_hdr_dolby_vision,
	"hdr_hdr10" to R.drawable.psy_flag_hdr_hdr10,
	"hdr_hdr10_plus" to R.drawable.psy_flag_hdr_hdr10_plus,
	"hdr_hlg" to R.drawable.psy_flag_hdr_hlg,
	"res_1080" to R.drawable.psy_flag_res_1080,
	"res_4k" to R.drawable.psy_flag_res_4k,
	"res_720" to R.drawable.psy_flag_res_720,
	"res_8k" to R.drawable.psy_flag_res_8k,
	"res_sd" to R.drawable.psy_flag_res_sd,
	"video_av1" to R.drawable.psy_flag_video_av1,
	"video_h264" to R.drawable.psy_flag_video_h264,
	"video_hevc" to R.drawable.psy_flag_video_hevc,
	"video_mpeg2" to R.drawable.psy_flag_video_mpeg2,
	"video_vc1" to R.drawable.psy_flag_video_vc1,
	"video_vp9" to R.drawable.psy_flag_video_vp9,
)

/** The footer marks in the style chosen in the settings: wordmarks or symbol and text (design "Flags"). */
@Composable
fun PsyMarks(marks: List<PsyMark>, height: Dp = 20.dp) {
	val wordmarkStyle = koinInject<UserPreferences>()[UserPreferences.flagWordmarks]
	Row(horizontalArrangement = Arrangement.spacedBy(if (wordmarkStyle) 12.dp else 7.dp), verticalAlignment = Alignment.CenterVertically) {
		marks.forEach { mark ->
			val drawable = mark.drawable?.let(wordmarks::get)
			when {
				wordmarkStyle && drawable != null -> Image(painter = painterResource(drawable), contentDescription = mark.text, modifier = Modifier.height(height))
				mark.kind == PsyMarkKind.LANGUAGES -> PsyFlag(mark.text)
				else -> PsySymbolMark(mark, height)
			}
		}
	}
}

private fun iconOf(kind: PsyMarkKind): ImageVector = when (kind) {
	PsyMarkKind.RESOLUTION -> PsyIcons.monitor
	PsyMarkKind.HDR -> PsyIcons.sun
	PsyMarkKind.VIDEO -> PsyIcons.filmStrip
	PsyMarkKind.AUDIO -> PsyIcons.volume
	PsyMarkKind.OBJECT_AUDIO -> PsyIcons.waves
	PsyMarkKind.CHANNELS -> PsyIcons.speakers
	PsyMarkKind.LANGUAGES -> PsyIcons.languages
}

/** Style A: symbol segment on the left, the value in Space Grotesk; mauve for 4K, HDR and lossless. */
@Composable
private fun PsySymbolMark(mark: PsyMark, height: Dp) {
	val shape = RoundedCornerShape(4.dp)
	val accent = if (mark.highlighted) PsyColors.mauve else PsyColors.surface1
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.height(height)
			.clip(shape)
			.border(1.dp, accent, shape)
			.background(PsyColors.base.copy(alpha = 0.85f)),
	) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			modifier = Modifier.height(height).background(if (mark.highlighted) PsyColors.mauve else PsyColors.surface0).padding(horizontal = 4.dp),
		) {
			Image(
				imageVector = iconOf(mark.kind),
				contentDescription = null,
				colorFilter = ColorFilter.tint(if (mark.highlighted) PsyColors.crust else PsyColors.text),
				modifier = Modifier.size(height * 0.62f),
			)
		}
		Text(
			text = mark.text.uppercase(PsyLanguage.locale),
			color = if (mark.highlighted) PsyColors.mauve else PsyColors.text,
			fontSize = (height.value * 0.5f).sp,
			fontFamily = PsyType.display,
			fontWeight = FontWeight.Bold,
			maxLines = 1,
			modifier = Modifier.padding(horizontal = 6.dp),
		)
	}
}
