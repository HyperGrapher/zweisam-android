package com.hypergrapher.zweisam.signin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hypergrapher.zweisam.text.Copy
import com.hypergrapher.zweisam.ui.Brand
import com.hypergrapher.zweisam.ui.EmailField
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.PasswordField
import com.hypergrapher.zweisam.ui.PrimaryButton
import com.hypergrapher.zweisam.ui.ProblemNote
import com.hypergrapher.zweisam.ui.Zweisam
import kotlin.math.hypot

@Composable
fun SignInPage(
    viewModel: SignInViewModel,
    addressMissing: Boolean,
    onLogoHeld: () -> Unit,
) {
    val autofill = LocalAutofillManager.current
    SignInScreen(
        viewModel.state,
        viewModel.email,
        viewModel.password,
        onSignIn = {
            // The phone may offer to keep them.
            autofill?.commit()
            viewModel.signIn()
        },
        compact = WindowInsets.ime.getBottom(LocalDensity.current) > 0,
        addressMissing = addressMissing,
        onLogoHeld = onLogoHeld,
    )
}

/** [compact] is for the little room above an open keyboard. */
@Composable
fun SignInScreen(
    state: SignInState,
    email: TextFieldState,
    password: TextFieldState,
    onSignIn: () -> Unit,
    compact: Boolean = false,
    addressMissing: Boolean = false,
    onLogoHeld: () -> Unit = {},
) {
    val t = LocalCopy.current
    val shake = remember { Animatable(0f) }
    val passwordFocus = remember { FocusRequester() }
    LaunchedEffect(state.wrongTries) {
        if (state.wrongTries == 0) return@LaunchedEffect
        passwordFocus.requestFocus()
        shake.animateTo(
            0f,
            keyframes {
                durationMillis = 380
                -7f at 76
                6f at 152
                -4f at 228
                2f at 304
            },
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize().glow().safeDrawingPadding(), Alignment.Center) {
        val room = maxHeight
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                Modifier
                    .heightIn(min = room)
                    .align(Alignment.Center)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                    .padding(horizontal = 22.dp, vertical = if (compact) 12.dp else 24.dp),
                Arrangement.spacedBy(if (compact) 12.dp else 16.dp, Alignment.CenterVertically),
            ) {
                if (!compact) Brand(36.dp, talking = state.busy, onHeld = onLogoHeld)
                Column {
                    Text(
                        t.signInTitle,
                        Modifier.semantics { heading() },
                        style =
                            Zweisam.type.signInTitle.let {
                                if (compact) it.copy(fontSize = 24.sp, lineHeight = 26.4.sp) else it
                            },
                    )
                    val text = if (addressMissing) t.webAddressMissing else state.problem?.let { problemText(t, it) }
                    FoldingNote(text)
                }
                EmailField(email, t.email)
                PasswordField(password, t.password, onSignIn, Modifier.focusRequester(passwordFocus))
                Spacer(Modifier.height(if (compact) 0.dp else 12.dp))
                PrimaryButton(
                    if (state.busy) t.signingIn else t.signIn,
                    onSignIn,
                    Modifier.fillMaxWidth(),
                    enabled = !state.locked && !addressMissing,
                    busy = state.busy,
                )
            }
        }
    }
}

private fun problemText(
    t: Copy,
    problem: SignInProblem,
) = when (problem) {
    SignInProblem.Wrong -> t.signInWrong
    SignInProblem.Locked -> t.signInLocked
    SignInProblem.Failed -> t.failed
}

/** Keeps its text while it folds away. */
@Composable
private fun FoldingNote(text: String?) {
    var last by remember { mutableStateOf(text) }
    if (text != null) last = text
    AnimatedVisibility(visible = text != null) {
        Box(Modifier.padding(top = 16.dp)) { ProblemNote(last.orEmpty()) }
    }
}

/** Both colours, very soft, from two corners. */
@Composable
private fun Modifier.glow(): Modifier {
    val colors = Zweisam.colors
    return drawBehind {
        drawRect(colors.background)
        val reach = 0.58f * hypot(size.width, size.height)
        for ((color, corner) in listOf(
            colors.turquoisePale to Offset.Zero,
            colors.tulipPale to Offset(size.width, size.height),
        )) {
            drawRect(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), corner, reach))
        }
    }
}
