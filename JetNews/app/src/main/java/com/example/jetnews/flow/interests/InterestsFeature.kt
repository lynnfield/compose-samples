package com.example.jetnews.flow.interests

import com.example.jetnews.data.interests.TopicSelection
import com.example.jetnews.flow.common.LoadAndShow
import com.example.jetnews.flow.common.RetryableUiState
import com.example.jetnews.flow.common.showChannel
import com.example.jetnews.flow.navigation.Screen
import com.genovich.components.Action
import com.genovich.components.OnDemandFeatureUiState
import com.genovich.components.OneOf
import com.genovich.components.Progress
import com.genovich.components.TryAgain
import com.genovich.components.UiState
import com.genovich.components.combine
import com.genovich.components.whileActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The open Interests screen: blank while loading (as in the base app), then the interests, or
 * the error with Retry.
 */
typealias InterestsUiState = RetryableUiState<UiState<InterestsState, TopicSelection>>

/**
 * The content of the Interests screen: load everything, then show it. If loading fails, show the
 * error and load again on Retry.
 */
fun InterestsContent(
    loadInterests: Action<Unit, OneOf<Interests, Throwable>>,
    getSelectedTopics: Action<Unit, Set<String>>,
    selectTopic: Action<TopicSelection, Unit>
): Pair<Action<Unit, Nothing>, StateFlow<InterestsUiState?>> = TryAgain(
    action = LoadAndShow(
        load = loadInterests to MutableStateFlow<Progress?>(null),
        show = ShowInterests(getSelectedTopics, showChannel(), selectTopic)
    ),
    showError = showChannel()
)

/**
 * The open Interests screen: runs [content] until [close] is answered (the drawer's Home item or
 * Back). One content instance is reused for every opening; it re-reads the selection each time.
 */
typealias OnDemandInterestsUiState =
    OnDemandFeatureUiState<UiState<Unit, Unit>, UiState<Unit, Unit>, InterestsUiState>

/**
 * Interests next to Home: opened at once when [input] is the restored Interests screen
 * ([restored]), then from the drawer whenever the user asks ([drawer]). Both are the library's
 * `OnDemandFeature`; their `open` and `close` ports save the screen.
 */
class InterestsFeature(
    val restored: Action<Unit, Unit>,
    val drawer: Action<Unit, Unit>
) : Action<Screen, Nothing>() {

    override suspend fun invoke(input: Screen): Nothing =
        run {
            val step1 = when (val branch = input) {
                is Screen.Interests -> restored(Unit)
                is Screen.Home -> Unit
                is Screen.Article -> Unit
            }
            val step2 = whileActive {
                drawer(Unit)
            }
            step2
        }
}

sealed class InterestsFeatureUiState {

    /**
     * Closed: the drawer's way to open Interests.
     */
    class Closed(val open: StateFlow<UiState<Unit, Unit>>) : InterestsFeatureUiState()

    /**
     * Open: the interests and the way back to Home.
     */
    class Open(
        val interests: StateFlow<InterestsUiState>,
        val close: StateFlow<UiState<Unit, Unit>>
    ) : InterestsFeatureUiState()
}

fun InterestsFeature(
    restored: Pair<Action<Unit, Unit>, StateFlow<OnDemandInterestsUiState?>>,
    drawer: Pair<Action<Unit, Unit>, StateFlow<OnDemandInterestsUiState?>>
): Pair<Action<Screen, Nothing>, StateFlow<InterestsFeatureUiState?>> =
    InterestsFeature(restored.first, drawer.first) to combine(
        flow = restored.second,
        flow2 = drawer.second,
        transform = { restoredState, drawerState ->
            when (val state = restoredState ?: drawerState) {
                is OnDemandFeatureUiState.Open -> InterestsFeatureUiState.Closed(state.flow)
                is OnDemandFeatureUiState.FeatureAndClose ->
                    InterestsFeatureUiState.Open(state.featureFlow, state.closeFlow)
                null -> null
            }
        }
    )
