package com.hypergrapher.zweisam.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.OutlineButton
import com.hypergrapher.zweisam.ui.Page
import com.hypergrapher.zweisam.ui.PrimaryButton
import com.hypergrapher.zweisam.ui.Zweisam

private val KNOB = 13.dp

/** Move and zoom the chosen photo, then save it. */
@Composable
fun PhotoPage(
    picture: Bitmap,
    uploading: Boolean,
    onSave: (Crop) -> Unit,
    onBack: () -> Unit,
) {
    val t = LocalCopy.current
    val size = remember(picture) { Sides(picture.width, picture.height) }
    // In an upright photo the face is mostly in the upper half.
    var crop by remember(picture) { mutableStateOf(keepInside(size, Crop(0.5f, 0.4f, 1f))) }
    Page(t.adjustPhoto, onBack) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Circle(picture, crop, t.adjustPhoto) { x, y, closer ->
                crop = drag(size, keepInside(size, crop.copy(zoom = crop.zoom * closer)), x, y)
            }
        }
        Column {
            Text(t.zoom, style = Zweisam.type.small.copy(fontWeight = FontWeight.SemiBold))
            Zoom(crop.zoom, t.zoom) { crop = keepInside(size, crop.copy(zoom = it)) }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            OutlineButton(t.cancel, onBack)
            PrimaryButton(t.save, { onSave(crop) }, Modifier.weight(1f), busy = uploading)
        }
    }
}

/** A round knob on a plain line, as in the web app. */
@Composable
private fun Zoom(
    zoom: Float,
    name: String,
    onZoom: (Float) -> Unit,
) {
    val set by rememberUpdatedState(onZoom)
    val line = Zweisam.colors.muted
    val knob = Zweisam.colors.primary

    fun at(
        x: Float,
        width: Int,
        radius: Float,
    ) = set(1 + ((x - radius) / (width - 2 * radius)).coerceIn(0f, 1f) * (MAX_ZOOM - 1))
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                contentDescription = name
                progressBarRangeInfo = ProgressBarRangeInfo(zoom, 1f..MAX_ZOOM)
                setProgress {
                    set(it)
                    true
                }
            }.pointerInput(Unit) { detectTapGestures { at(it.x, size.width, KNOB.toPx()) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ -> at(change.position.x, size.width, KNOB.toPx()) }
            },
    ) {
        val radius = KNOB.toPx()
        val x = radius + (zoom - 1) / (MAX_ZOOM - 1) * (size.width - 2 * radius)
        val left = Offset(radius, center.y)
        drawLine(line, left, Offset(size.width - radius, center.y), 6.dp.toPx(), StrokeCap.Round)
        drawLine(knob, left, Offset(x, center.y), 6.dp.toPx(), StrokeCap.Round)
        drawCircle(knob, radius, Offset(x, center.y))
    }
}

/** What will be seen is bright and round, around it the rest of the square is dimmed. */
@Composable
private fun Circle(
    picture: Bitmap,
    crop: Crop,
    name: String,
    onMove: (x: Float, y: Float, closer: Float) -> Unit,
) {
    val image = remember(picture) { picture.asImageBitmap() }
    val move by rememberUpdatedState(onMove)
    val ring = Zweisam.colors.primary
    val dim = Zweisam.colors.background.copy(alpha = 0.7f)
    Canvas(
        Modifier
            .widthIn(max = 300.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics { contentDescription = name }
            .pointerInput(picture) {
                detectTransformGestures { _, pan, zoom, _ ->
                    move(pan.x / this.size.width, pan.y / this.size.width, zoom)
                }
            },
    ) {
        val side = sideOf(Sides(picture.width, picture.height), crop.zoom)
        val from =
            IntOffset(
                (crop.x * picture.width - side / 2).toInt(),
                (crop.y * picture.height - side / 2).toInt(),
            )
        drawImage(
            image,
            from,
            IntSize(side.toInt(), side.toInt()),
            dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()),
            filterQuality = FilterQuality.Medium,
        )
        val circle = Path().apply { addOval(Rect(Offset.Zero, Size(this@Canvas.size.width, this@Canvas.size.height))) }
        clipPath(circle, ClipOp.Difference) { drawRect(dim) }
        drawCircle(ring, radius = this.size.width / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
    }
}
