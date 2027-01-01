package org.jellyfin.androidtv.util

import kotlinx.coroutines.CancellationException

/** [runCatching] for suspending work: a cancelled coroutine stays cancelled instead of looking like a failed request. */
@Suppress("TooGenericExceptionCaught")
inline fun <T> runCatchingRequest(block: () -> T): Result<T> = try {
	Result.success(block())
} catch (error: CancellationException) {
	throw error
} catch (error: Exception) {
	Result.failure(error)
}
