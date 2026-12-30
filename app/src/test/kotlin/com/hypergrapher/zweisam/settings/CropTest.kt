package com.hypergrapher.zweisam.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** The web app's `crop.test.ts`. */
class CropTest {
    private val portrait = Sides(300, 600)
    private val middle = Crop(0.5f, 0.5f, 1f)

    @Test
    fun `the square stays inside the picture`() {
        assertEquals(middle, keepInside(portrait, middle))
        assertEquals(Crop(0.5f, 0.25f, 1f), keepInside(portrait, Crop(0f, 0f, 1f)))
        assertEquals(Crop(0.75f, 0.875f, 2f), keepInside(portrait, Crop(1f, 1f, 2f)))
        assertEquals(4f, keepInside(portrait, middle.copy(zoom = 99f)).zoom)
        assertEquals(150f, sideOf(portrait, 2f))
    }

    @Test
    fun `the picture follows the finger`() {
        // Half a square down shows what is half a square further up.
        assertEquals(Crop(0.5f, 0.25f, 1f), drag(portrait, middle, 0f, 0.5f))
        assertEquals(middle, drag(portrait, middle, 0.5f, 0f))
    }
}
