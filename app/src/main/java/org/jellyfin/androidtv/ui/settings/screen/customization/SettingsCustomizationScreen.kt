package org.jellyfin.androidtv.ui.settings.screen.customization

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.integration.LeanbackChannelWorker
import org.jellyfin.androidtv.preference.UserPreferences
import org.jellyfin.androidtv.ui.base.Icon
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.form.Checkbox
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.base.list.ListSection
import org.jellyfin.androidtv.ui.navigation.LocalRouter
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.androidtv.ui.settings.Routes
import org.jellyfin.androidtv.ui.settings.compat.rememberPreference
import org.jellyfin.androidtv.ui.settings.composable.SettingsColumn
import org.koin.compose.koinInject

@Composable
fun SettingsCustomizationScreen() {
	val context = LocalContext.current
	val router = LocalRouter.current
	val userPreferences = koinInject<UserPreferences>()
	val workManager = koinInject<WorkManager>()
	val leanbackChannelWorkerAvailable = remember(context) { LeanbackChannelWorker.isAvailable(context) }

	SettingsColumn {
		item {
			ListSection(
				overlineContent = { Text(stringResource(R.string.settings).uppercase()) },
				headingContent = { Text(stringResource(R.string.pref_customization)) },
			)
		}

		// PsyFinity: no theme choice, PsyFinity always uses the Psy palette.

		item {
			var clockBehavior by rememberPreference(userPreferences, UserPreferences.clockBehavior)

			ListButton(
				headingContent = { Text(stringResource(R.string.pref_clock_display)) },
				captionContent = { Text(stringResource(clockBehavior.nameRes)) },
				onClick = { router.push(Routes.CUSTOMIZATION_CLOCK) },
				modifier = Modifier.focusKey(Routes.CUSTOMIZATION_CLOCK)
			)
		}

		// PsyFinity: lists always show the watched tick.

		item {
			var backdropBehavior by rememberPreference(userPreferences, UserPreferences.backdropBehavior)

			ListButton(
				headingContent = { Text(stringResource(R.string.lbl_show_backdrop)) },
				captionContent = { Text(stringResource(backdropBehavior.nameRes)) },
				onClick = { router.push(Routes.CUSTOMIZATION_BACKDROP) },
				modifier = Modifier.focusKey(Routes.CUSTOMIZATION_BACKDROP)
			)
		}

		item {
			var plotAutoScroll by rememberPreference(userPreferences, UserPreferences.plotAutoScroll)

			ListButton(
				headingContent = { Text(stringResource(R.string.pref_plot_autoscroll)) },
				trailingContent = { Checkbox(checked = plotAutoScroll) },
				captionContent = { Text(stringResource(R.string.pref_plot_autoscroll_description)) },
				onClick = { plotAutoScroll = !plotAutoScroll },
				modifier = Modifier.focusKey("psy_plot_autoscroll")
			)
		}

		item {
			var mirrorLists by rememberPreference(userPreferences, UserPreferences.mirrorLists)

			ListButton(
				headingContent = { Text(stringResource(R.string.pref_mirror_lists)) },
				trailingContent = { Checkbox(checked = mirrorLists) },
				captionContent = { Text(stringResource(R.string.pref_mirror_lists_description)) },
				onClick = { mirrorLists = !mirrorLists },
				modifier = Modifier.focusKey("psy_mirror_lists")
			)
		}

		item {
			var flagWordmarks by rememberPreference(userPreferences, UserPreferences.flagWordmarks)

			ListButton(
				headingContent = { Text(stringResource(R.string.pref_flag_wordmarks)) },
				trailingContent = { Checkbox(checked = flagWordmarks) },
				captionContent = { Text(stringResource(R.string.pref_flag_wordmarks_description)) },
				onClick = { flagWordmarks = !flagWordmarks },
				modifier = Modifier.focusKey("psy_flag_wordmarks")
			)
		}

		// PsyFinity: episode images come from the Psy lists themselves.

		if (leanbackChannelWorkerAvailable) item {
			var tvProviderEnabled by rememberPreference(userPreferences, UserPreferences.tvProviderEnabled)

			ListButton(
				headingContent = { Text(stringResource(R.string.tv_provider_enabled)) },
				captionContent = { Text(stringResource(R.string.tv_provider_enabled_description)) },
				trailingContent = { Checkbox(checked = tvProviderEnabled) },
				onClick = {
					tvProviderEnabled = !tvProviderEnabled
					workManager.enqueue(OneTimeWorkRequestBuilder<LeanbackChannelWorker>().build())
				},
				modifier = Modifier.focusKey("leanback_channels_enabled")
			)
		}

		item { ListSection(headingContent = { Text(stringResource(R.string.pref_browsing)) }) }

		// PsyFinity: per-library grid settings do not apply to the list layout.

		item {
			ListButton(
				leadingContent = { Icon(painterResource(R.drawable.ic_house), contentDescription = null) },
				headingContent = { Text(stringResource(R.string.home_prefs)) },
				onClick = { router.push(Routes.HOME) },
				modifier = Modifier.focusKey(Routes.HOME)
			)
		}
	}
}
