package org.jellyfin.androidtv.auth.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jellyfin.androidtv.auth.store.AuthenticationPreferences
import org.jellyfin.androidtv.auth.store.AuthenticationStore
import org.jellyfin.androidtv.util.sdk.forUser
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.extensions.authenticateUserByName
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.model.DeviceInfo
import org.jellyfin.sdk.model.api.UserDto
import timber.log.Timber
import java.net.HttpURLConnection
import kotlin.time.Duration.Companion.seconds

enum class PasswordCheck {
	CONFIRMED,
	REJECTED,

	/** The password is right, but the account is no administrator. */
	NOT_ADMINISTRATOR,

	/** The server did not answer or could not check the password. */
	FAILED,
}

/** Turning off "always ask for credentials" opens the stored accounts to everybody, so it takes the password of a signed-in administrator. */
class CredentialPromptRepository(
	private val jellyfin: Jellyfin,
	private val sessionRepository: SessionRepository,
	private val authenticationStore: AuthenticationStore,
	private val authenticationPreferences: AuthenticationPreferences,
	private val defaultDeviceInfo: DeviceInfo,
) {
	/** Name of the account whose password is asked for. */
	val username: String?
		get() = sessionRepository.currentSession.value?.let { authenticationStore.getUser(it.serverId, it.userId)?.name }

	/** Whether the signed-in account is an administrator as the server says right now, null when it does not answer. */
	suspend fun isAdministrator(): Boolean? = withContext(Dispatchers.IO) {
		val session = sessionRepository.currentSession.value ?: return@withContext null
		val address = authenticationStore.getServer(session.serverId)?.address ?: return@withContext null
		val api = jellyfin.createApi(address, session.accessToken, deviceInfo = defaultDeviceInfo.forUser(session.userId))
		try {
			api.userApi.getCurrentUser().content.isAdministrator
		} catch (err: ApiClientException) {
			Timber.w(err, "Unable to ask for the rights of the account")
			null
		}
	}

	/** Stays switched on unless the server confirms [password] and that the account is an administrator; also when the caller is cancelled in the meantime. */
	suspend fun turnOff(password: String): PasswordCheck {
		val result = withContext(Dispatchers.IO) { check(password) }
		if (result == PasswordCheck.CONFIRMED) authenticationPreferences[AuthenticationPreferences.alwaysAuthenticate] = false
		return result
	}

	private suspend fun check(password: String): PasswordCheck {
		val session = sessionRepository.currentSession.value ?: return PasswordCheck.FAILED
		val address = authenticationStore.getServer(session.serverId)?.address ?: return PasswordCheck.FAILED
		val name = username ?: return PasswordCheck.FAILED

		// The server ends the login a device already has when it signs in again. A device of its own leaves the session in use alone.
		val api = jellyfin.createApi(address, deviceInfo = defaultDeviceInfo.forUser("$name+password-check"))
		val user = try {
			val result = api.userApi.authenticateUserByName(name, password).content
			result.accessToken?.let { api.signOut(it) }
			result.user
		} catch (err: ApiClientException) {
			Timber.w(err, "Unable to check the password")
			val rejected = err is InvalidStatusException && err.status == HttpURLConnection.HTTP_UNAUTHORIZED
			return if (rejected) PasswordCheck.REJECTED else PasswordCheck.FAILED
		}

		return when {
			user?.id != session.userId -> PasswordCheck.REJECTED
			user.isAdministrator -> PasswordCheck.CONFIRMED
			else -> PasswordCheck.NOT_ADMINISTRATOR
		}
	}

	private val UserDto.isAdministrator get() = policy?.isAdministrator == true

	/** The login was only needed for the check. */
	private suspend fun ApiClient.signOut(token: String) = withContext(NonCancellable) {
		update(accessToken = token)
		try {
			withTimeoutOrNull(SIGN_OUT_TIMEOUT) { sessionApi.reportSessionEnded() }
		} catch (err: ApiClientException) {
			Timber.w(err, "Unable to end the login of the password check")
		}
	}

	private companion object {
		val SIGN_OUT_TIMEOUT = 5.seconds
	}
}
