package org.jellyfin.androidtv.integration

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.jellyfin.androidtv.integration.dream.showcaseFlow
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ShowcaseTests : FunSpec({
	test("a library whose pictures cannot be loaded is asked again after a while, not all the time") {
		runTest {
			var requests = 0
			val job = launch {
				showcaseFlow<Int, String>(30.seconds, 2.minutes, 3.seconds, load = {
					// Keeps a broken loop from running forever
					check(++requests < 100)
					listOf(1, 2)
				}, show = { null }).collect { }
			}
			advanceTimeBy(5.minutes)
			requests shouldBe 3
			job.cancel()
		}
	}

	test("pictures follow each other") {
		runTest {
			val shown = mutableListOf<String?>()
			val job = launch { showcaseFlow(30.seconds, 2.minutes, 3.seconds, load = { listOf(1, 2, 3) }, show = { if (it == 2) null else "$it" }).collect(shown::add) }
			advanceTimeBy(59.seconds)
			shown shouldBe listOf("1", "3")
			job.cancel()
		}
	}
})
