package org.jellyfin.androidtv.psy.components

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jellyfin.androidtv.psy.theme.PsyColors
import org.jellyfin.androidtv.psy.theme.PsyType
import org.jellyfin.androidtv.ui.base.Text
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Top bar: wordmark, breadcrumb with subtitle, clock on the right. */
@Composable
fun PsyTopBar(
	title: String?,
	subtitle: String?,
	modifier: Modifier = Modifier,
	showWordmark: Boolean = true,
) {
	Row(
		modifier = modifier
			.fillMaxWidth()
			.padding(start = 24.dp, end = 24.dp, top = 14.dp),
		horizontalArrangement = Arrangement.spacedBy(14.dp),
		verticalAlignment = Alignment.Top,
	) {
		if (showWordmark) PsyWordmark(modifier = Modifier.padding(top = 2.dp))
		if (title != null) {
			Column {
				Text(title, color = PsyColors.text, fontSize = 20.sp, fontFamily = PsyType.display, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
				if (subtitle != null) Text(subtitle, color = PsyColors.subtext0, fontSize = 12.sp, fontFamily = PsyType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
			}
		}
		Spacer(Modifier.weight(1f))
		PsyClock()
	}
}

@Composable
fun PsyClock(modifier: Modifier = Modifier) {
	val context = LocalContext.current
	val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
	val formatter = remember(pattern) { DateTimeFormatter.ofPattern(pattern) }
	var now by remember { mutableStateOf(LocalTime.now()) }
	LaunchedEffect(Unit) {
		while (true) {
			now = LocalTime.now()
			delay(((60 - now.second) * 1000L).coerceAtLeast(1000L))
		}
	}
	Text(
		text = now.format(formatter),
		color = PsyColors.text,
		fontSize = 29.sp,
		fontFamily = PsyType.display,
		fontWeight = FontWeight.Medium,
		modifier = modifier,
	)
}
