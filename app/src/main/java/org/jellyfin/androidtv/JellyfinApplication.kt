package org.jellyfin.androidtv

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import org.jellyfin.androidtv.psy.components.PsyLanguage
import org.jellyfin.androidtv.telemetry.TelemetryService

class JellyfinApplication : Application() {
	override fun attachBaseContext(base: Context?) {
		super.attachBaseContext(base)
		TelemetryService.init(this)
	}

	override fun onCreate() {
		super.onCreate()
		PsyLanguage.update(resources.configuration)
	}

	override fun onConfigurationChanged(newConfig: Configuration) {
		super.onConfigurationChanged(newConfig)
		PsyLanguage.update(newConfig)
	}
}
