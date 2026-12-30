package com.hypergrapher.zweisam.text

import com.hypergrapher.zweisam.asr.Lang
import org.junit.Assert.assertEquals
import org.junit.Test

/** The ones of the web app's `copy.test.ts` that the compiler doesn't already do. */
class CopyTest {
    private val tr = copyFor(Lang.Turkish)
    private val de = copyFor(Lang.German)

    @Test
    fun counting() {
        assertEquals("3 bölümden 2'si çevrildi", tr.parts(2, 3))
        assertEquals("4 bölümden 0'ı çevrildi", tr.parts(0, 4))
        assertEquals("2 von 3 Abschnitten übersetzt", de.parts(2, 3))
        assertEquals("1 Wort", de.words(1))
        assertEquals("1.370 Wörter", de.words(1370))
        assertEquals("DeepL hakkı: 500.000 karakterin 12.340'ı kullanıldı", tr.quota(12_340, 500_000))
        assertEquals("2:10 sürenin 1:40'ı yazıldı", tr.written("1:40", "2:10"))
    }
}
