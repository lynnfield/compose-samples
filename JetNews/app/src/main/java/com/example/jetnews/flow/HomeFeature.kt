package com.example.jetnews.flow

import com.example.jetnews.flow.article.ArticleFeatureUiState
import com.example.jetnews.flow.article.ArticleUiState
import com.example.jetnews.flow.navigation.Screen
import com.genovich.components.Action
import com.genovich.components.combine
import com.genovich.components.emitSelfWhenHaveValue
import kotlinx.coroutines.flow.StateFlow

/**
 * Home, forever. If the app was on an article when its process died, that [restoredArticle] is
 * shown first and Home starts when it's closed (Back), as upstream.
 */
class HomeFeature(
    val restoredArticle: Action<String, Unit>,
    val home: Action<Unit, Nothing>
) : Action<Screen, Nothing>() {

    override suspend fun invoke(input: Screen): Nothing =
        run {
            val step1 = when (val branch = input) {
                is Screen.Article -> restoredArticle(branch.postId)
                is Screen.Home -> Unit
                is Screen.Interests -> Unit
            }
            val step2 = home(step1)
            step2
        }
}

/**
 * What [HomeFeature] wants on screen.
 */
sealed class HomeFeatureUiState {

    /**
     * Home (an article opened from Home is part of it).
     */
    class Home(val home: StateFlow<HomeUiState>) : HomeFeatureUiState()

    /**
     * The article restored after process death, before Home has started.
     */
    class RestoredArticle(val article: ArticleFeatureUiState<ArticleUiState>) : HomeFeatureUiState()
}

/**
 * [HomeFeature] wired with its projection: the restored article wins over Home.
 */
fun HomeFeature(
    restoredArticle: Pair<Action<String, Unit>, StateFlow<ArticleFeatureUiState<ArticleUiState>?>>,
    home: Pair<Action<Unit, Nothing>, StateFlow<HomeUiState?>>
): Pair<Action<Screen, Nothing>, StateFlow<HomeFeatureUiState?>> =
    HomeFeature(restoredArticle.first, home.first) to combine(
        flow = restoredArticle.second,
        flow2 = home.second.emitSelfWhenHaveValue(),
        transform = { article, homeFlow ->
            when {
                article != null -> HomeFeatureUiState.RestoredArticle(article)
                homeFlow != null -> HomeFeatureUiState.Home(homeFlow)
                else -> null
            }
        }
    )
