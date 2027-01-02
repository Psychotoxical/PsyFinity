package org.jellyfin.androidtv.psy.settings

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.Response
import org.jellyfin.sdk.api.operations.LocalizationApi
import org.jellyfin.sdk.api.operations.UserApi
import org.jellyfin.sdk.model.api.CultureDto
import org.jellyfin.sdk.model.api.UserConfiguration
import org.jellyfin.sdk.model.api.UserDto
import java.util.Collections
import java.util.concurrent.Executors

/** Android refuses network access on the main thread, and the settings call the repository from there. */
class PsyTrackLanguageRepositoryTests : FunSpec({
	test("Every request leaves the thread of the screen") {
		val threads = Collections.synchronizedList(mutableListOf<Thread>())
		var saved: UserConfiguration? = null
		val stored = mockk<UserConfiguration>()
		val changed = mockk<UserConfiguration>()
		val users = mockk<UserApi> {
			coEvery { getCurrentUser() } coAnswers {
				threads += Thread.currentThread()
				Response(mockk<UserDto> { every { configuration } returns stored }, 200, emptyMap())
			}
			coEvery { updateUserConfiguration(any(), any()) } coAnswers {
				threads += Thread.currentThread()
				saved = secondArg()
				Response(Unit, 204, emptyMap())
			}
		}
		val localization = mockk<LocalizationApi> {
			coEvery { getCultures() } coAnswers {
				threads += Thread.currentThread()
				Response(emptyList<CultureDto>(), 200, emptyMap())
			}
		}
		val api = mockk<ApiClient> {
			every { getOrCreateApi(UserApi::class, any()) } returns users
			every { getOrCreateApi(LocalizationApi::class, any()) } returns localization
		}
		val repository = PsyTrackLanguageRepository(api)

		Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { screen ->
			val screenThread = withContext(screen) {
				repository.load() shouldBe stored
				repository.cultures() shouldBe emptyList()
				repository.change { before -> if (before === stored) changed else before }
				Thread.currentThread()
			}
			threads.size shouldBe 4
			threads shouldNotContain screenThread
		}
		saved shouldBe changed
	}
})
