package com.example.jetnews.flow.navigation

import com.genovich.components.Action
import kotlinx.coroutines.flow.StateFlow

/**
 * Runs [action], then [remember] (where the user is now), and gives [action]'s result: how a
 * library block's `open` or `close` port also saves the screen.
 */
class ThenRemember<Input, Output>(
    val action: Action<Input, Output>,
    val remember: Action<Unit, Unit>
) : Action<Input, Output>() {

    override suspend fun invoke(input: Input): Output =
        run {
            val step1 = action(input)
            val step2 = remember(Unit)
            val step3 = step1
            step3
        }
}

fun <Input, Output, UiState : Any> ThenRemember(
    action: Pair<Action<Input, Output>, StateFlow<UiState?>>,
    remember: Action<Unit, Unit>
): Pair<Action<Input, Output>, StateFlow<UiState?>> =
    ThenRemember(action.first, remember) to action.second
