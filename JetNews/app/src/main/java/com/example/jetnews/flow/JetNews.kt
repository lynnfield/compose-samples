package com.example.jetnews.flow

import com.example.jetnews.flow.article.ArticleUiState
import com.example.jetnews.flow.article.CloseArticleUiState
import com.example.jetnews.flow.common.RetryableUiState
import com.example.jetnews.flow.home.ShowHomeUiState
import com.example.jetnews.flow.interests.InterestsFeatureUiState
import com.example.jetnews.flow.interests.InterestsUiState
import com.example.jetnews.flow.navigation.Screen
import com.genovich.components.Action
import com.genovich.components.UiState
import com.genovich.components.combine
import com.genovich.components.parallel
import kotlinx.coroutines.flow.StateFlow

/**
 * The whole app: Home runs forever, and next to it the Interests feature can be opened from the
 * drawer and closed again, as many times as the user likes. Both start on the screen the user was
 * on when the app's process died ([restoreScreen]; Home on a fresh start).
 */
class JetNews(
    val restoreScreen: Action<Unit, Screen>,
    val home: Action<Screen, Nothing>,
    val interests: Action<Screen, Nothing>
) : Action<Unit, Nothing>() {

    override suspend fun invoke(input: Unit): Nothing =
        run {
            val step1 = restoreScreen(input)
            val step2 = parallel(
                step1,
                { home(it) },
                { interests(it) }
            )
            step2
        }
}

/**
 * Home: loading, then the posts (or an open article), or the error with Retry.
 */
typealias HomeUiState = RetryableUiState<ShowHomeUiState<ArticleUiState>>

/**
 * What the app shows. The UI renders exactly one case.
 */
sealed class JetNewsUiState {

    /**
     * Home (or an article opened from it), with the drawer's way to open Interests.
     */
    class Home(
        val home: StateFlow<HomeUiState>,
        val openInterests: StateFlow<UiState<Unit, Unit>>
    ) : JetNewsUiState()

    /**
     * The article the app was on when its process died, with Back to Home.
     */
    class Article(
        val article: StateFlow<ArticleUiState>,
        val close: StateFlow<CloseArticleUiState>
    ) : JetNewsUiState()

    /**
     * Interests, `null` while they load, with the way back to Home (the drawer's Home item or Back).
     */
    class Interests(
        val interests: StateFlow<InterestsUiState>?,
        val close: StateFlow<UiState<Unit, Unit>>
    ) : JetNewsUiState()
}

/**
 * [JetNews] wired with its projection: open Interests win over a restored article, which wins
 * over Home.
 */
fun JetNews(
    restoreScreen: Action<Unit, Screen>,
    home: Pair<Action<Screen, Nothing>, StateFlow<HomeFeatureUiState?>>,
    interests: Pair<Action<Screen, Nothing>, StateFlow<InterestsFeatureUiState?>>
): Pair<Action<Unit, Nothing>, StateFlow<JetNewsUiState?>> =
    JetNews(restoreScreen, home.first, interests.first) to combine(
        flow = home.second,
        flow2 = interests.second,
        transform = { homeFeature, feature ->
            when (feature) {
                is InterestsFeatureUiState.Open ->
                    JetNewsUiState.Interests(feature.interests, feature.close)
                is InterestsFeatureUiState.Closed -> when (homeFeature) {
                    is HomeFeatureUiState.RestoredArticle ->
                        JetNewsUiState.Article(homeFeature.article.article, homeFeature.article.close)
                    is HomeFeatureUiState.Home -> JetNewsUiState.Home(homeFeature.home, feature.open)
                    null -> null
                }
                null -> null
            }
        }
    )
