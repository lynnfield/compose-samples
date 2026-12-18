package com.example.jetnews.flow.navigation

import com.genovich.components.Action
import kotlinx.coroutines.flow.StateFlow

/**
 * Runs [screen] and remembers it as the screen the user is on while it is open: [remember] before
 * it starts, [rememberHome] after it closes (Article and Interests both close back to Home).
 */
class RememberScreen<Input>(
    val remember: Action<Input, Unit>,
    val screen: Action<Input, Unit>,
    val rememberHome: Action<Unit, Unit>
) : Action<Input, Unit>() {

    override suspend fun invoke(input: Input): Unit =
        run {
            val step1 = remember(input)
            val step2 = input
            val step3 = screen(step2)
            val step4 = rememberHome(step3)
            step4
        }
}

/**
 * [RememberScreen] wired with the projection of the screen it wraps.
 */
fun <Input, ScreenUiState : Any> RememberScreen(
    remember: Action<Input, Unit>,
    screen: Pair<Action<Input, Unit>, StateFlow<ScreenUiState?>>,
    rememberHome: Action<Unit, Unit>
): Pair<Action<Input, Unit>, StateFlow<ScreenUiState?>> =
    RememberScreen(remember, screen.first, rememberHome) to screen.second
