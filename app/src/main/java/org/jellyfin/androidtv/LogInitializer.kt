package org.jellyfin.androidtv

import android.content.Context
import androidx.startup.Initializer
import org.jellyfin.androidtv.psy.log.PsyLogTree
import timber.log.Timber

class LogInitializer : Initializer<Unit> {
	override fun create(context: Context) {
		// Enable improved logging for leaking resources
		// https://wh0.github.io/2020/08/12/closeguard.html
		if (BuildConfig.DEBUG) {
			try {
				Class.forName("dalvik.system.CloseGuard")
					.getMethod("setEnabled", Boolean::class.javaPrimitiveType)
					.invoke(null, true)
			} catch (e: ReflectiveOperationException) {
				@Suppress("TooGenericExceptionThrown")
				throw RuntimeException(e)
			}
		}

		// Initialize the logging library
		Timber.plant(PsyLogTree(verbose = BuildConfig.DEBUG))
		Timber.i("Log tree planted")
	}

	override fun dependencies() = emptyList<Class<out Initializer<*>>>()
}
