package com.hypergrapher.zweisam.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.R
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.text.Copy
import com.hypergrapher.zweisam.text.copyFor

/** One person's colours. Colour says who speaks: Burak is turquoise, Susi is indigo. */
@Immutable
data class Shades(
    /** For lines, icons and words on the dark background. */
    val color: Color,
    val tint: Color,
    /** Behind white text, from the upper left to the lower right. Calm, so a long bubble doesn't glare. */
    val from: Color,
    val to: Color,
    /** Their bubble on the other one's phone, and the field for the other language in it. */
    val bubble: Color,
    val field: Color,
) {
    val fill: Brush = Slanted(from, to)

    /** Brighter towards its end, so it is easy to see on a thin bar. */
    val bar: Brush = Brush.horizontalGradient(listOf(from, color))
}

/** The web app's `linear-gradient(150deg, …)`. */
private data class Slanted(
    val from: Color,
    val to: Color,
) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val half = Offset(0.25f, 0.433f) * (size.width * 0.5f + size.height * 0.866f)
        return LinearGradientShader(size.center - half, size.center + half, listOf(from, to))
    }
}

@Immutable
data class ZweisamColors(
    val background: Color,
    val foreground: Color,
    val card: Color,
    /** Over a card: menus and sheets. */
    val popover: Color,
    val muted: Color,
    val mutedForeground: Color,
    val border: Color,
    val destructive: Color,
    val destructiveTint: Color,
    val warnTint: Color,
    val warnInk: Color,
    val burak: Shades,
    val susi: Shades,
    /** On a colour that is as bright as [Shades.color]. */
    val onPrimary: Color,
    /** On [Shades.fill]. */
    val onFill: Color,
    val mine: Shades = burak,
    val partner: Shades = susi,
) {
    val primary get() = mine.color
    val primaryTint get() = mine.tint

    fun shades(person: Person) = if (person == Person.Burak) burak else susi

    fun of(person: Person) =
        when (person) {
            Person.Burak -> copy(mine = burak, partner = susi)
            Person.Susi -> copy(mine = susi, partner = burak)
        }
}

/** The app is always dark, whatever the phone says. Burak decided that on 30 December 2026. */
private val dark =
    ZweisamColors(
        background = Color(0xFF0C0F18),
        foreground = Color(0xFFEEF1F8),
        card = Color(0xFF171C29),
        popover = Color(0xFF1B2130),
        muted = Color(0xFF232A3A),
        mutedForeground = Color(0xFFA6B0C6),
        border = Color(0xFF2B3346),
        destructive = Color(0xFFFF9C8F),
        destructiveTint = Color(0xFF3A1C19),
        warnTint = Color(0xFF352A10),
        warnInk = Color(0xFFF5D58C),
        burak =
            Shades(
                color = Color(0xFF6CC3CB),
                tint = Color(0xFF14343B),
                from = Color(0xFF175760),
                to = Color(0xFF103F4D),
                bubble = Color(0xFF253341),
                field = Color(0xFF2C414F),
            ),
        susi =
            Shades(
                color = Color(0xFFADB3EA),
                tint = Color(0xFF272B4A),
                from = Color(0xFF444881),
                to = Color(0xFF2E3160),
                bubble = Color(0xFF2B3144),
                field = Color(0xFF383E55),
            ),
        onPrimary = Color(0xFF0C0F18),
        onFill = Color.White,
    )

/** The web's 650, between semibold and bold. */
val ButtonWeight = FontWeight(650)

@OptIn(ExperimentalTextApi::class)
private val figtree =
    FontFamily(
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, ButtonWeight, FontWeight.Bold).map {
            Font(R.font.figtree, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
        },
    )

/** The same numbers in `sp` as the web app's in `px`. */
@Immutable
data class ZweisamType(
    val body: TextStyle =
        TextStyle(
            fontFamily = figtree,
            fontSize = 16.sp,
            lineHeight = 23.2.sp,
            // As in a browser: the first and the last line are as high as the others.
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        ),
    val signInTitle: TextStyle = body.copy(fontSize = 28.sp, lineHeight = 30.8.sp, fontWeight = FontWeight.Bold),
    val brand: TextStyle = body.copy(fontSize = 21.sp, lineHeight = 30.45.sp, fontWeight = FontWeight.Bold),
    val title: TextStyle = body.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
    val pageTitle: TextStyle = body.copy(fontSize = 18.sp, lineHeight = 21.6.sp, fontWeight = FontWeight.Bold),
    val small: TextStyle = body.copy(fontSize = 15.sp, lineHeight = 21.75.sp),
    val field: TextStyle = body.copy(fontSize = 16.5.sp, lineHeight = 23.1.sp),
    val label: TextStyle = body.copy(fontSize = 14.sp, lineHeight = 20.3.sp, fontWeight = ButtonWeight),
    val button: TextStyle = body.copy(lineHeight = 19.2.sp, fontWeight = ButtonWeight),
)

private val LocalColors = staticCompositionLocalOf { dark }
private val LocalType = staticCompositionLocalOf { ZweisamType() }

/** The text in the person's language. */
val LocalCopy = staticCompositionLocalOf<Copy> { copyFor(Lang.Turkish) }

object Zweisam {
    val colors: ZweisamColors
        @Composable @ReadOnlyComposable
        get() = LocalColors.current

    val type: ZweisamType
        @Composable @ReadOnlyComposable
        get() = LocalType.current
}

@Composable
fun ZweisamTheme(
    lang: Lang = Lang.Turkish,
    person: Person = Person.Burak,
    content: @Composable () -> Unit,
) {
    val colors = dark.of(person)
    val type = ZweisamType()
    // Material gives behaviour and accessibility. These are for the few parts that ask it for a colour by themselves.
    val scheme =
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            background = colors.background,
            onBackground = colors.foreground,
            surface = colors.card,
            onSurface = colors.foreground,
            surfaceVariant = colors.muted,
            onSurfaceVariant = colors.mutedForeground,
            outline = colors.border,
            error = colors.destructive,
        )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalColors provides colors,
            LocalType provides type,
            LocalCopy provides copyFor(lang),
            LocalContentColor provides colors.foreground,
            LocalTextStyle provides type.body,
            content = content,
        )
    }
}
