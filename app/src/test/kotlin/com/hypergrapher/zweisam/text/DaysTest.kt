package com.hypergrapher.zweisam.text

import com.hypergrapher.zweisam.asr.Lang
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DaysTest {
    private val today = LocalDate.of(2026, 12, 30)

    private fun label(
        day: LocalDate,
        lang: Lang,
    ) = dayLabel(day, today, lang)

    @Test
    fun `days in both languages`() {
        assertEquals("Bugün", label(today, Lang.Turkish))
        assertEquals("Gestern", label(today.minusDays(1), Lang.German))
        assertEquals("Pazartesi, 28 Aralık", label(today.minusDays(2), Lang.Turkish))
        assertEquals("Montag, 28. Dezember", label(today.minusDays(2), Lang.German))
        assertEquals("Mittwoch, 31. Dezember 2025", label(LocalDate.of(2025, 12, 31), Lang.German))
    }
}
