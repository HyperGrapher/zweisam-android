package com.hypergrapher.zweisam.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import com.hypergrapher.zweisam.Person

/** The picture, or the first letter until there is one. */
@Composable
fun Avatar(
    person: Person,
    size: Dp,
    url: String?,
    modifier: Modifier = Modifier,
) = Box(
    modifier
        .size(size)
        .clip(CircleShape)
        .background(if (person == Person.Burak) Zweisam.colors.turquoise else Zweisam.colors.tulip)
        .clearAndSetSemantics {},
    Alignment.Center,
) {
    // The letter keeps its size in the circle, whatever the font size of the phone.
    val letter = with(LocalDensity.current) { (size * 0.45f).toSp() }
    Text(
        if (person == Person.Burak) "B" else "S",
        color = Zweisam.colors.onPrimary,
        style = Zweisam.type.body.copy(fontSize = letter, lineHeight = letter, fontWeight = FontWeight.Bold),
    )
    if (url != null) AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}
