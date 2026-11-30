package org.jellyfin.androidtv.psy.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.BuildConfig
import timber.log.Timber
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Where the update flow stands; one shared state for the home dialog and Settings → About. */
sealed interface PsyUpdateState {
	data object Idle : PsyUpdateState
	data object Checking : PsyUpdateState
	data object UpToDate : PsyUpdateState
	data class Available(val release: PsyRelease) : PsyUpdateState
	data class Downloading(val release: PsyRelease, val progress: Float) : PsyUpdateState
	data class Installing(val release: PsyRelease) : PsyUpdateState
	data class Failed(val release: PsyRelease?) : PsyUpdateState
}

private const val LATEST_URL = "https://api.github.com/repos/Psychotoxical/PsyFinity/releases/latest"
private const val TIMEOUT_MS = 15_000

/**
 * Looks for a newer PsyFinity on GitHub, downloads PsyFinity.apk and hands it to the system installer.
 * The installer asks once whether PsyFinity may install apps; after that an update is two presses of OK.
 */
class PsyUpdater(private val context: Context) {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
	private val _state = MutableStateFlow<PsyUpdateState>(PsyUpdateState.Idle)
	val state: StateFlow<PsyUpdateState> = _state.asStateFlow()
	private var job: Job? = null

	/** The version of this app; a debug build ("…-dev") never offers an update. */
	val currentVersion: String = BuildConfig.VERSION_NAME

	/** Updates replace this app only: the test build has its own app id and stays as it is. */
	val enabled = updatesEnabled(currentVersion) && !context.packageName.endsWith(".debug")

	/** Set when "Later" was pressed on the home dialog: it stays away until the app starts again. */
	var dismissed = false

	fun check() {
		if (!enabled || job?.isActive == true) return
		job = scope.launch {
			_state.value = PsyUpdateState.Checking
			_state.value = try {
				val release = withContext(Dispatchers.IO) { fetchLatest() }
				if (release != null && isNewer(release.version, currentVersion)) PsyUpdateState.Available(release) else PsyUpdateState.UpToDate
			} catch (error: Exception) {
				Timber.w(error, "Update check failed")
				PsyUpdateState.Idle
			}
		}
	}

	/** True when Android lets PsyFinity start the installer; otherwise [openInstallPermission] first. */
	fun canInstall(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

	/** The system page "Install unknown apps" for PsyFinity. */
	fun openInstallPermission() {
		context.startActivity(
			Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
				.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
		)
	}

	fun update(release: PsyRelease) {
		if (job?.isActive == true) return
		job = scope.launch {
			_state.value = PsyUpdateState.Downloading(release, 0f)
			try {
				val apk = withContext(Dispatchers.IO) { download(release) { _state.value = PsyUpdateState.Downloading(release, it) } }
				_state.value = PsyUpdateState.Installing(release)
				withContext(Dispatchers.IO) { install(apk) }
			} catch (error: Exception) {
				Timber.w(error, "Update failed")
				_state.value = PsyUpdateState.Failed(release)
			}
		}
	}

	/** The installer answered: done, cancelled by the user (back to the offer) or failed (say so, offer again). */
	internal fun onInstallFinished(status: Int) {
		if (status != PackageInstaller.STATUS_SUCCESS) markRestartAfterUpdate(context, false)
		val release = (state.value as? PsyUpdateState.Installing)?.release
		_state.value = when {
			status == PackageInstaller.STATUS_SUCCESS || release == null -> PsyUpdateState.Idle
			status == PackageInstaller.STATUS_FAILURE_ABORTED -> PsyUpdateState.Available(release)
			else -> PsyUpdateState.Failed(release)
		}
	}

	private fun fetchLatest(): PsyRelease? {
		val connection = URL(LATEST_URL).openConnection() as HttpURLConnection
		connection.connectTimeout = TIMEOUT_MS
		connection.readTimeout = TIMEOUT_MS
		connection.setRequestProperty("Accept", "application/vnd.github+json")
		connection.setRequestProperty("User-Agent", "PsyFinity/$currentVersion")
		return try {
			if (connection.responseCode != HttpURLConnection.HTTP_OK) null
			else parseRelease(connection.inputStream.bufferedReader().use { it.readText() })
		} finally {
			connection.disconnect()
		}
	}

	private fun download(release: PsyRelease, onProgress: (Float) -> Unit): File {
		val dir = File(context.cacheDir, "updates").apply { mkdirs() }
		val file = File(dir, PSY_APK_NAME)
		val connection = URL(release.apkUrl).openConnection() as HttpURLConnection
		connection.connectTimeout = TIMEOUT_MS
		connection.readTimeout = TIMEOUT_MS
		connection.setRequestProperty("User-Agent", "PsyFinity/$currentVersion")
		try {
			val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
			connection.inputStream.use { input ->
				file.outputStream().use { output ->
					val buffer = ByteArray(64 * 1024)
					var done = 0L
					var lastReport = 0L
					while (true) {
						val n = input.read(buffer)
						if (n < 0) break
						output.write(buffer, 0, n)
						done += n
						if (total > 0 && done - lastReport > 256 * 1024) {
							lastReport = done
							onProgress((done.toFloat() / total).coerceIn(0f, 1f))
						}
					}
				}
			}
		} finally {
			connection.disconnect()
		}
		onProgress(1f)
		return file
	}

	private fun install(apk: File) {
		val installer = context.packageManager.packageInstaller
		val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
			setAppPackageName(context.packageName)
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
		}
		val id = installer.createSession(params)
		installer.openSession(id).use { session ->
			session.openWrite(PSY_APK_NAME, 0, apk.length()).use { out ->
				apk.inputStream().use { it.copyTo(out) }
				session.fsync(out)
			}
			// The installer stops this app; the new version starts it again (PsyUpdatedReceiver).
			markRestartAfterUpdate(context, true)
			val intent = Intent(context, PsyUpdateReceiver::class.java)
			val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
			session.commit(PendingIntent.getBroadcast(context, id, intent, flags).intentSender)
		}
	}
}

/** Answers from the system installer: it asks the user to confirm, or reports success or failure. */
class PsyUpdateReceiver : BroadcastReceiver() {
	override fun onReceive(context: Context, intent: Intent) {
		val updater = org.koin.java.KoinJavaComponent.get<PsyUpdater>(PsyUpdater::class.java)
		when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
			PackageInstaller.STATUS_PENDING_USER_ACTION -> {
				@Suppress("DEPRECATION")
				val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
				context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
			}
			else -> {
				val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
				if (status != PackageInstaller.STATUS_SUCCESS) Timber.w("Update install ended: %s", intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
				updater.onInstallFinished(status)
			}
		}
	}
}

private const val UPDATE_PREFS = "psy_update"
private const val KEY_RESTART = "restart_after_update"

private fun markRestartAfterUpdate(context: Context, restart: Boolean) {
	context.getSharedPreferences(UPDATE_PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_RESTART, restart).commit()
}

/**
 * Android stops PsyFinity while it installs the new version over itself. The new version gets
 * MY_PACKAGE_REPLACED and opens the app again, but only after an update PsyFinity started itself.
 */
class PsyUpdatedReceiver : BroadcastReceiver() {
	override fun onReceive(context: Context, intent: Intent) {
		if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
		val prefs = context.getSharedPreferences(UPDATE_PREFS, Context.MODE_PRIVATE)
		if (!prefs.getBoolean(KEY_RESTART, false)) return
		markRestartAfterUpdate(context, false)
		Timber.i("Updated, starting again")
		context.startActivity(
			Intent(context, org.jellyfin.androidtv.ui.startup.StartupActivity::class.java)
				.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
		)
	}
}
