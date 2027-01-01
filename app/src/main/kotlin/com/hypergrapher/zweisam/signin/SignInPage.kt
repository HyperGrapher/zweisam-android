package com.hypergrapher.zweisam.signin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.hypergrapher.zweisam.ui.Wallpaper
import com.hypergrapher.zweisam.ui.Zweisam

@Composable
fun SignInPage(
    viewModel: SignInViewModel,
    addressMissing: Boolean,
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
    )
}

private val shape = RoundedCornerShape(28.dp)

/** [compact] is for the little room above an open keyboard. */
@Composable
fun SignInScreen(
    state: SignInState,
    email: TextFieldState,
    password: TextFieldState,
    onSignIn: () -> Unit,
    compact: Boolean = false,
    addressMissing: Boolean = false,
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
    Wallpaper {
        // Scrolls where the keyboard leaves too little room.
        Box(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()), Alignment.Center) {
            Column(
                Modifier
                    .padding(horizontal = 16.dp, vertical = if (compact) 8.dp else 16.dp)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                    .shadow(10.dp, shape)
                    .background(Zweisam.colors.card)
                    .padding(horizontal = 22.dp, vertical = if (compact) 14.dp else 28.dp),
                Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
            ) {
                if (!compact) Brand(36.dp, talking = state.busy)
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
