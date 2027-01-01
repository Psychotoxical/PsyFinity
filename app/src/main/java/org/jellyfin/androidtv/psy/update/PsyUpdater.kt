package org.jellyfin.androidtv.psy.update

import android.app.Activity
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
import java.io.IOException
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
	/** Without a [release] the check itself failed. */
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
				val release = withContext(Dispatchers.IO) { fetchRelease(LATEST_URL, currentVersion) }
				if (isNewer(release.version, currentVersion)) PsyUpdateState.Available(release) else PsyUpdateState.UpToDate
			} catch (error: Exception) {
				Timber.w(error, "Update check failed")
				PsyUpdateState.Failed(null)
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

	/**
	 * True when the new version may open PsyFinity again after the update. Since Android 10 that needs
	 * "Display over other apps"; without it the update still works, the app just stays closed.
	 */
	fun canRestart(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context)

	/** The system page "Display over other apps" for PsyFinity. */
	fun openRestartPermission() {
		context.startActivity(
			Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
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
			} finally {
				// The installer has its own copy
				withContext(Dispatchers.IO) { apkFile.delete() }
			}
		}
	}

	/** The installer answered: done, cancelled by the user (back to the offer) or failed (say so, offer again). */
	internal fun onInstallFinished(status: Int) {
		val release = (state.value as? PsyUpdateState.Installing)?.release
		_state.value = when {
			status == PackageInstaller.STATUS_SUCCESS || release == null -> PsyUpdateState.Idle
			status == PackageInstaller.STATUS_FAILURE_ABORTED -> PsyUpdateState.Available(release)
			else -> PsyUpdateState.Failed(release)
		}
	}

	private val apkFile get() = File(File(context.cacheDir, "updates"), PSY_APK_NAME)

	private fun download(release: PsyRelease, onProgress: (Float) -> Unit): File {
		val file = apkFile.apply { parentFile?.mkdirs() }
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
		installer.handOver(params) { id, session ->
			session.openWrite(PSY_APK_NAME, 0, apk.length()).use { out ->
				apk.inputStream().use { it.copyTo(out) }
				session.fsync(out)
			}
			// An activity, not a broadcast: Android stops this app for the install, and only a start that the
			// system itself sends may open the new version again (a receiver is blocked as a background start).
			val intent = Intent(context, PsyInstallStatusActivity::class.java)
			val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
			val options = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
				ActivityOptions.makeBasic()
					.setPendingIntentCreatorBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
					.toBundle()
			} else {
				null
			}
			session.commit(PendingIntent.getActivity(context, id, intent, flags, options).intentSender)
		}
	}
}

/** The newest release on GitHub. Fails when GitHub refuses or the release has no APK (yet). */
internal fun fetchRelease(url: String, currentVersion: String): PsyRelease {
	val connection = URL(url).openConnection() as HttpURLConnection
	connection.connectTimeout = TIMEOUT_MS
	connection.readTimeout = TIMEOUT_MS
	connection.setRequestProperty("Accept", "application/vnd.github+json")
	connection.setRequestProperty("User-Agent", "PsyFinity/$currentVersion")
	return try {
		if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("GitHub answered ${connection.responseCode}")
		parseRelease(connection.inputStream.bufferedReader().use { it.readText() }) ?: throw IOException("The release has no $PSY_APK_NAME")
	} finally {
		connection.disconnect()
	}
}

/** Fills an install session with [block], which also commits it. When that fails, nothing of it stays on the device. */
@Suppress("TooGenericExceptionCaught")
internal fun PackageInstaller.handOver(params: PackageInstaller.SessionParams, block: (Int, PackageInstaller.Session) -> Unit) {
	val id = createSession(params)
	try {
		openSession(id).use { block(id, it) }
	} catch (error: Exception) {
		runCatching { abandonSession(id) }
		throw error
	}
}

/**
 * Answers from the system installer, as an invisible activity: it asks the user to confirm,
 * opens PsyFinity again after a successful update, or reports a failure.
 */
class PsyInstallStatusActivity : Activity() {
	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		handle(intent)
		finish()
	}

	private fun handle(intent: Intent) {
		val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
		Timber.i("Update install status %d", status)
		when (status) {
			PackageInstaller.STATUS_PENDING_USER_ACTION -> {
				@Suppress("DEPRECATION")
				val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
				startActivity(confirm)
			}
			PackageInstaller.STATUS_SUCCESS -> startActivity(
				Intent(this, org.jellyfin.androidtv.ui.startup.StartupActivity::class.java)
					.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
			)
			else -> {
				Timber.w("Update install ended: %s", intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
				org.koin.java.KoinJavaComponent.get<PsyUpdater>(PsyUpdater::class.java).onInstallFinished(status)
			}
		}
	}
}
