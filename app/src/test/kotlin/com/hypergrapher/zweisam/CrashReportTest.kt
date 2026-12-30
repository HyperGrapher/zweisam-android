package com.hypergrapher.zweisam

import com.hypergrapher.zweisam.crash.describe
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CrashReportTest {
    @Test
    fun `leaves out every message, also in causes`() {
        val text = describe(IllegalStateException("private one", RuntimeException("private two")))
        assertFalse(text, "private" in text)
        assertTrue(text, text.startsWith("java.lang.IllegalStateException\n  at com.hypergrapher.zweisam."))
        assertTrue(text, "\nCaused by: java.lang.RuntimeException\n" in text)
    }

    @Test
    fun `keeps the message of a linkage error`() {
        val text = describe(RuntimeException("private", NoSuchMethodError("No virtual method x()")))
        assertTrue(text, "Caused by: java.lang.NoSuchMethodError: No virtual method x()\n" in text)
        assertFalse(text, "private" in text)
    }
}
