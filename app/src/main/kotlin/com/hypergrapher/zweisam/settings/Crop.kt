package com.hypergrapher.zweisam.settings

/** The web app's `crop.ts`: which square of a picture is shown. [x] and [y] are its middle, 0 to 1. */
data class Crop(
    val x: Float,
    val y: Float,
    /** 1 shows as much as fits. */
    val zoom: Float,
)

const val MAX_ZOOM = 4f

data class Sides(
    val width: Int,
    val height: Int,
)

fun sideOf(
    size: Sides,
    zoom: Float,
) = minOf(size.width, size.height) / zoom

/** Never shows anything beside the picture. */
fun keepInside(
    size: Sides,
    crop: Crop,
): Crop {
    val zoom = crop.zoom.coerceIn(1f, MAX_ZOOM)
    val half = sideOf(size, zoom) / 2
    val edgeX = half / size.width
    val edgeY = half / size.height
    // Rounding can put the lower edge a hair above the upper one.
    return Crop(
        crop.x.coerceIn(edgeX, maxOf(edgeX, 1 - edgeX)),
        crop.y.coerceIn(edgeY, maxOf(edgeY, 1 - edgeY)),
        zoom,
    )
}

/** [x] and [y] are how far the finger went, as a part of the square's side. */
fun drag(
    size: Sides,
    crop: Crop,
    x: Float,
    y: Float,
): Crop {
    val side = sideOf(size, crop.zoom)
    return keepInside(size, crop.copy(x = crop.x - x * side / size.width, y = crop.y - y * side / size.height))
}
