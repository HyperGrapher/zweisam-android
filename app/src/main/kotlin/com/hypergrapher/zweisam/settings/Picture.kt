package com.hypergrapher.zweisam.settings

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Enough to zoom in, and small enough to move smoothly on an old phone. */
private const val WORKING_SIZE = 1280

/** Sharp enough for the settings page on a phone with a fine screen. */
const val PHOTO_SIZE = 320

private const val QUALITY = 88

/** The most `avatars:upload` takes. A picture of this size is far below it. */
const val MAX_PHOTO_BYTES = 300_000

/** Reads a picture of the phone, the right way up and in a handy size. Throws [IOException] if it can't. */
fun readPicture(
    files: ContentResolver,
    uri: Uri,
): Bitmap {
    fun <T> open(read: (java.io.InputStream) -> T): T =
        (files.openInputStream(uri) ?: throw IOException("No picture")).use(read)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    // A photo of 12 megapixels would not fit in the memory twice.
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= WORKING_SIZE) sample *= 2
    val exif = open { ExifInterface(it) }
    val decoded =
        open { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: throw IOException("No picture")
    return upright(decoded, exif.rotationDegrees, exif.isFlipped)
}

/** Turned and mirrored as the camera noted it, at most [WORKING_SIZE] wide or high, on white. */
internal fun upright(
    picture: Bitmap,
    degrees: Int,
    flipped: Boolean,
): Bitmap {
    val scale = minOf(1f, WORKING_SIZE.toFloat() / maxOf(picture.width, picture.height))
    val turn =
        Matrix().apply {
            // As `ExifInterface` means it: first mirrored, then turned.
            if (flipped) postScale(-1f, 1f)
            postRotate(degrees.toFloat())
            postScale(scale, scale)
        }
    val area = RectF(0f, 0f, picture.width.toFloat(), picture.height.toFloat())
    turn.mapRect(area)
    turn.postTranslate(-area.left, -area.top)
    val result =
        createBitmap(area.width().toInt().coerceAtLeast(1), area.height().toInt().coerceAtLeast(1))
    Canvas(result).apply {
        drawColor(Color.WHITE) // behind transparent pictures
        drawBitmap(picture, turn, Paint(Paint.FILTER_BITMAP_FLAG))
    }
    return result
}

/** The chosen square. Drawing it again also leaves out where and when the photo was taken. */
fun toJpeg(
    picture: Bitmap,
    crop: Crop,
): ByteArray {
    val size = Sides(picture.width, picture.height)
    val side = sideOf(size, crop.zoom)
    val left = (crop.x * picture.width - side / 2).toInt()
    val top = (crop.y * picture.height - side / 2).toInt()
    val square = createBitmap(PHOTO_SIZE, PHOTO_SIZE)
    Canvas(square).drawBitmap(
        picture,
        Rect(left, top, left + side.toInt(), top + side.toInt()),
        Rect(0, 0, PHOTO_SIZE, PHOTO_SIZE),
        Paint(Paint.FILTER_BITMAP_FLAG),
    )
    val out = ByteArrayOutputStream()
    if (!square.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)) throw IOException("No picture")
    return out.toByteArray().also { if (it.size > MAX_PHOTO_BYTES) throw IOException("Too big") }
}
