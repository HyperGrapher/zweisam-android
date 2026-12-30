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
import androidx.compose.ui.graphics.Color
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

/** Colour says who speaks: Burak is turquoise, Susi is tulip red. */
@Immutable
data class ZweisamColors(
    val background: Color,
    val foreground: Color,
    val card: Color,
    val muted: Color,
    val mutedForeground: Color,
    val border: Color,
    val destructive: Color,
    val destructiveTint: Color,
    val warnTint: Color,
    val warnInk: Color,
    val turquoise: Color,
    val turquoisePale: Color,
    val tulip: Color,
    val tulipPale: Color,
    val onPrimary: Color,
    /** Deeper than the person's colour, for their own bubbles: a long one mustn't glare in the dark. */
    val turquoiseDeep: Color,
    val tulipDeep: Color,
    val onDeep: Color,
    /** The person's own colour, and the other person's pale one. */
    val primary: Color = turquoise,
    val primaryTint: Color = turquoisePale,
    val partnerTint: Color = tulipPale,
    val own: Color = turquoiseDeep,
) {
    fun of(person: Person) =
        when (person) {
            Person.Burak -> {
                copy(
                    primary = turquoise,
                    primaryTint = turquoisePale,
                    partnerTint = tulipPale,
                    own = turquoiseDeep,
                )
            }

            Person.Susi -> {
                copy(primary = tulip, primaryTint = tulipPale, partnerTint = turquoisePale, own = tulipDeep)
            }
        }
}

/** The app is always dark, whatever the phone says. Burak decided that on 30 December 2026. */
private val dark =
    ZweisamColors(
        background = Color(0xFF0F151B),
        foreground = Color(0xFFEDF2F6),
        card = Color(0xFF182029),
        muted = Color(0xFF1F2933),
        mutedForeground = Color(0xFFA5B2BE),
        border = Color(0xFF2C3844),
        destructive = Color(0xFFFF9C8F),
        destructiveTint = Color(0xFF3A1C19),
        warnTint = Color(0xFF352A10),
        warnInk = Color(0xFFF5D58C),
        turquoise = Color(0xFF5CC4CE),
        turquoisePale = Color(0xFF143A40),
        tulip = Color(0xFFFF8F7D),
        tulipPale = Color(0xFF4A231D),
        onPrimary = Color(0xFF0F151B),
        turquoiseDeep = Color(0xFF17656F),
        tulipDeep = Color(0xFF9E3A2D),
        onDeep = Color(0xFFF4F9FA),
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
