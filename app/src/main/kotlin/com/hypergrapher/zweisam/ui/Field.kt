package com.hypergrapher.zweisam.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val shape = RoundedCornerShape(16.dp)

@Composable
fun EmailField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
) = Labelled(label) {
    val touches = remember { MutableInteractionSource() }
    BasicTextField(
        state,
        modifier.semantics {
            contentDescription = label
            contentType = ContentType.EmailAddress
        },
        textStyle = Zweisam.type.field.copy(color = Zweisam.colors.foreground),
        keyboardOptions =
            KeyboardOptions(
                KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                KeyboardType.Email,
                ImeAction.Next,
            ),
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = touches,
        cursorBrush = SolidColor(Zweisam.colors.primary),
        decorator = { text -> Frame(touches) { text() } },
    )
}

/** One line of at most [most] characters. The keyboard is told its [language], if it has one. */
@Composable
fun LineField(
    state: TextFieldState,
    label: String,
    language: String?,
    most: Int,
) = Labelled(label) {
    val touches = remember { MutableInteractionSource() }
    BasicTextField(
        state,
        Modifier.semantics { contentDescription = label },
        textStyle = Zweisam.type.field.copy(color = Zweisam.colors.foreground),
        inputTransformation = InputTransformation.maxLength(most),
        keyboardOptions =
            KeyboardOptions(
                KeyboardCapitalization.None,
                imeAction = ImeAction.Next,
                hintLocales = language?.let { LocaleList(it) },
            ),
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = touches,
        cursorBrush = SolidColor(Zweisam.colors.primary),
        decorator = { text -> Frame(touches) { text() } },
    )
}

/** With an eye that shows and hides what was typed. */
@Composable
fun PasswordField(
    state: TextFieldState,
    label: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) = Labelled(label) {
    val t = LocalCopy.current
    val touches = remember { MutableInteractionSource() }
    var shown by remember { mutableStateOf(false) }
    Box(contentAlignment = Alignment.CenterEnd) {
        BasicSecureTextField(
            state,
            modifier.semantics {
                contentDescription = label
                contentType = ContentType.Password
            },
            textStyle = Zweisam.type.field.copy(color = Zweisam.colors.foreground),
            keyboardOptions =
                KeyboardOptions(
                    KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    KeyboardType.Password,
                    ImeAction.Done,
                ),
            onKeyboardAction = KeyboardActionHandler { onDone() },
            interactionSource = touches,
            cursorBrush = SolidColor(Zweisam.colors.primary),
            decorator = { text -> Frame(touches, end = 38.dp) { text() } },
            textObfuscationMode = if (shown) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        )
        IconButton(
            if (shown) Icons.EyeCrossed else Icons.Eye,
            if (shown) t.hidePassword else t.showPassword,
            { shown = !shown },
            Modifier.padding(end = 2.dp),
            Zweisam.colors.mutedForeground,
        )
    }
}

/** A screen reader finds the label as the field's name, so it doesn't say it twice. */
@Composable
private fun Labelled(
    label: String,
    field: @Composable () -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
        label,
        Modifier.clearAndSetSemantics {},
        style = Zweisam.type.small.copy(fontWeight = FontWeight.SemiBold),
    )
    field()
}

@Composable
private fun Frame(
    touches: MutableInteractionSource,
    end: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    val focused by touches.collectIsFocusedAsState()
    val colors = Zweisam.colors
    Box(
        Modifier
            .fillMaxWidth()
            .ring(focused)
            .clip(shape)
            .background(colors.background)
            .border(1.dp, if (focused) colors.primary else colors.border, shape)
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .padding(end = end),
        contentAlignment = Alignment.CenterStart,
    ) { content() }
}

/** Three wide around the field, without moving anything. */
@Composable
private fun Modifier.ring(on: Boolean): Modifier {
    val color = Zweisam.colors.primaryTint
    return if (!on) {
        this
    } else {
        drawBehind {
            val wide = 3.dp.toPx()
            drawRoundRect(
                color,
                Offset(-wide, -wide),
                Size(size.width + 2 * wide, size.height + 2 * wide),
                CornerRadius(19.dp.toPx()),
            )
        }
    }
}
