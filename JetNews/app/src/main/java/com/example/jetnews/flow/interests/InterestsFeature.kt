package com.example.jetnews.flow.interests

import com.example.jetnews.data.interests.TopicSelection
import com.example.jetnews.flow.common.LoadAndShow
import com.example.jetnews.flow.common.RetryableUiState
import com.example.jetnews.flow.common.showChannel
import com.example.jetnews.flow.navigation.Screen
import com.genovich.components.Action
import com.genovich.components.OneOf
import com.genovich.components.Progress
import com.genovich.components.TryAgain
import com.genovich.components.UiState
import com.genovich.components.UiStateFlow
import com.genovich.components.combine
import com.genovich.components.emitSelfWhenHaveValue
import com.genovich.components.parallel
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
class InterestsScreen(
    val content: Action<Unit, Nothing>,
    val close: Action<Unit, Unit>
) : Action<Unit, Unit>() {

    override suspend fun invoke(input: Unit) =
        parallel(input, { content(it) }, { close(Unit) })
}

/**
 * [InterestsScreen] wired with its projection, present while both the content and [close] show
 * something.
 */
fun InterestsScreen(
    content: Pair<Action<Unit, Nothing>, StateFlow<InterestsUiState?>>,
    close: Pair<Action<Unit, Unit>, UiStateFlow<Unit, Unit>>
): Pair<Action<Unit, Unit>, StateFlow<InterestsFeatureUiState.Open?>> =
    InterestsScreen(content.first, close.first) to combine(
        flow = content.second.emitSelfWhenHaveValue(),
        flow2 = close.second.emitSelfWhenHaveValue(),
        transform = { interests, closeFlow ->
            if (interests != null && closeFlow != null) {
                InterestsFeatureUiState.Open(interests, closeFlow)
            } else {
                null
            }
        }
    )

/**
 * The Interests feature, forever: [interests] runs whenever [openInterests] is answered (the
 * drawer's Interests item). If the app was on Interests when its process died, it is open from the
 * start.
 */
class InterestsFeature(
    val openInterests: Action<Unit, Unit>,
    val interests: Action<Unit, Unit>
) : Action<Screen, Nothing>() {

    override suspend fun invoke(input: Screen): Nothing =
        run {
            val step1 = when (val branch = input) {
                is Screen.Interests -> interests(Unit)
                is Screen.Home -> Unit
                is Screen.Article -> Unit
            }
            val step2 = whileActive {
                run {
                    val step1 = openInterests(Unit)
                    val step2 = interests(step1)
                    step2
                }
            }
            step2
        }
}

/**
 * The Interests feature's UI state: waiting to be opened from the drawer, or open.
 */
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

/**
 * [InterestsFeature] wired with its projection: the open screen wins over the way to open it.
 */
fun InterestsFeature(
    openInterests: Pair<Action<Unit, Unit>, UiStateFlow<Unit, Unit>>,
    interests: Pair<Action<Unit, Unit>, StateFlow<InterestsFeatureUiState.Open?>>
): Pair<Action<Screen, Nothing>, StateFlow<InterestsFeatureUiState?>> =
    InterestsFeature(openInterests.first, interests.first) to combine(
        flow = openInterests.second.emitSelfWhenHaveValue(),
        flow2 = interests.second,
        transform = { open, screen ->
            screen ?: open?.let { InterestsFeatureUiState.Closed(it) }
        }
    )
