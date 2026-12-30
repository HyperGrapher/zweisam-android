package com.hypergrapher.zweisam.settings

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.core.graphics.createBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** A camera notes how it was held instead of turning the picture. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PictureTest {
    /** Wide, red on the left and blue on the right. */
    private val picture =
        createBitmap(400, 200).apply {
            for (x in 0 until width) for (y in 0 until height) setPixel(x, y, if (x < 200) Color.RED else Color.BLUE)
        }

    private fun Bitmap.at(
        x: Float,
        y: Float,
    ) = getPixel((x * width).toInt(), (y * height).toInt())

    @Test
    fun `it is turned the right way up`() {
        upright(picture, 0, false).run {
            assertEquals(400 to 200, width to height)
            assertEquals(Color.RED, at(0.2f, 0.5f))
        }
        upright(picture, 90, false).run {
            assertEquals(200 to 400, width to height)
            assertEquals(Color.RED, at(0.5f, 0.2f))
        }
        assertEquals(Color.BLUE, upright(picture, 180, false).at(0.2f, 0.5f))
        assertEquals(Color.BLUE, upright(picture, 270, false).at(0.5f, 0.2f))
        assertEquals(Color.BLUE, upright(picture, 0, true).at(0.2f, 0.5f))
    }

    @Test
    fun `a big one is made handy, and what is uploaded is a small square`() {
        val handy = upright(createBitmap(2016, 1512), 0, false)
        assertEquals(1280 to 960, handy.width to handy.height)
        val jpeg = toJpeg(handy, Crop(0.5f, 0.5f, 1f))
        assertTrue(jpeg.size <= MAX_PHOTO_BYTES)
        val back = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
        assertEquals(PHOTO_SIZE to PHOTO_SIZE, back.width to back.height)
    }
}
