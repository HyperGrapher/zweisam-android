package com.hypergrapher.zweisam

import com.hypergrapher.zweisam.asr.Attempt
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.asr.SpeedTest
import com.hypergrapher.zweisam.speech.SpeedState
import com.hypergrapher.zweisam.speech.results
import com.hypergrapher.zweisam.text.copyFor
import org.junit.Assert.assertEquals
import org.junit.Test

class ResultsTest {
    @Test
    fun `copies the numbers but not what was said`() {
        val times = listOf(4100.0, null, 2700.0, null, 1940.0, null)
        val state =
            SpeedState(
                SpeedState.Step.Done,
                SpeedTest.SETUPS.zip(times) { setup, ms -> Attempt(setup, ms, "Bazı festivaller") },
                SpeedState.Voice.Written("Özel bir cümle", 10, 850),
            )
        assertEquals(
            """
            Zweisam 1, SM-G935F, Android 8.0.0
            10 saniyelik konuşma için geçen süre:
            Çekirdekler: Hepsi / Hızlılar
            1: 4,1 sn / –
            2: 2,7 sn / –
            4: 1,9 sn / –
            “Bazı festivaller”
            Kendi sesimle 0:10, konuşma bittikten 0,9 sn sonra yazıldı
            """.trimIndent(),
            results(state, copyFor(Lang.Turkish), "Zweisam 1, SM-G935F, Android 8.0.0"),
        )
    }
}
