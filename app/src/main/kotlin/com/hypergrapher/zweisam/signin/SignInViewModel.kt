package com.hypergrapher.zweisam.signin

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.backend.SignInAnswer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private const val PAUSE_MS = 15 * 60_000L

enum class SignInProblem { Wrong, Locked, Failed }

data class SignInState(
    val busy: Boolean = false,
    val problem: SignInProblem? = null,
    /** How often the password was wrong. Every time the form shakes once. */
    val wrongTries: Int = 0,
) {
    val locked get() = problem == SignInProblem.Locked
}

class SignInViewModel(
    private val ask: suspend (email: String, password: String) -> SignInAnswer,
    private val keep: suspend (Person, session: String) -> Unit,
) : ViewModel() {
    // In here and not in the page's saved state, which Android writes down outside the app.
    val email = TextFieldState()
    val password = TextFieldState()

    var state by mutableStateOf(SignInState())
        private set

    private var pause: Job? = null

    init {
        // The pause belongs to one email, so another one may try.
        viewModelScope.launch {
            snapshotFlow { email.text.toString() }.drop(1).collectLatest { unlock() }
        }
    }

    fun signIn() {
        val name = email.text.trim().toString()
        val secret = password.text.toString()
        if (state.busy || state.locked || name.isEmpty() || secret.isEmpty()) return
        state = state.copy(busy = true, problem = null)
        viewModelScope.launch {
            when (val answer = ask(name, secret)) {
                is SignInAnswer.Welcome -> welcome(answer)
                SignInAnswer.Wrong -> wrong()
                SignInAnswer.Locked -> locked()
                SignInAnswer.Failed -> show(SignInProblem.Failed)
            }
        }
    }

    private suspend fun welcome(answer: SignInAnswer.Welcome) {
        try {
            keep(answer.person, answer.session)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // No room on the phone, or its key store doesn't work.
            show(SignInProblem.Failed)
            return
        }
        password.clearText()
        state = SignInState()
    }

    private fun wrong() {
        // Marked, so that typing replaces it.
        password.edit { selection = TextRange(0, length) }
        state = state.copy(wrongTries = state.wrongTries + 1)
        show(SignInProblem.Wrong)
    }

    private fun locked() {
        show(SignInProblem.Locked)
        pause?.cancel()
        pause =
            viewModelScope.launch {
                delay(PAUSE_MS)
                unlock()
            }
    }

    private fun unlock() {
        if (state.locked) state = state.copy(problem = null)
    }

    private fun show(problem: SignInProblem) {
        state = state.copy(busy = false, problem = problem)
    }
}
