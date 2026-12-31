package com.hypergrapher.zweisam.backend

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReturnTest {
    @Test
    fun `only coming back after a while counts`() =
        runTest {
            val inFront = MutableStateFlow(true)
            var back = 0
            backgroundScope.launch { afterAway(inFront, { testScheduler.currentTime }) { back++ } }
            runCurrent()

            for (away in listOf(AWAY_MS / 2, AWAY_MS * 2)) {
                inFront.value = false
                runCurrent()
                advanceTimeBy(away)
                inFront.value = true
                runCurrent()
            }
            assertEquals(1, back)
        }
}
