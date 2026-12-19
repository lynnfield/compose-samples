package com.example.jetnews.flow

import com.example.jetnews.data.favorites.FavoritesStore
import com.example.jetnews.data.favorites.GetFavorites
import com.example.jetnews.data.favorites.IsFavorite
import com.example.jetnews.data.favorites.ToggleFavorite
import com.example.jetnews.data.interests.GetSelectedTopics
import com.example.jetnews.data.interests.InterestsRepository
import com.example.jetnews.data.interests.SelectTopic
import com.example.jetnews.data.interests.SelectedTopicsStore
import com.example.jetnews.data.interests.TopicSelection
import com.example.jetnews.data.posts.LoadPost
import com.example.jetnews.data.posts.LoadPosts
import com.example.jetnews.data.posts.PostsRepository
import com.example.jetnews.flow.article.ArticleContent
import com.example.jetnews.flow.article.ArticleFeature
import com.example.jetnews.flow.article.ArticleFeatureUiState
import com.example.jetnews.flow.article.ArticleUiState
import com.example.jetnews.flow.common.LoadAndShow
import com.example.jetnews.flow.common.Refresh
import com.example.jetnews.flow.common.showChannel
import com.example.jetnews.flow.home.ShowHome
import com.example.jetnews.flow.interests.Interests
import com.example.jetnews.flow.interests.InterestsContent
import com.example.jetnews.flow.interests.InterestsFeature
import com.example.jetnews.flow.interests.InterestsFeatureUiState
import com.example.jetnews.flow.interests.LoadInterests
import com.example.jetnews.flow.navigation.RememberScreen
import com.example.jetnews.flow.navigation.Screen
import com.example.jetnews.flow.navigation.ThenRemember
import com.example.jetnews.model.Post
import com.example.jetnews.platform.RestoreScreen
import com.example.jetnews.platform.SaveScreen
import com.genovich.components.Action
import com.genovich.components.OnDemandFeature
import com.genovich.components.OneOf
import com.genovich.components.Progress
import com.genovich.components.Publish
import com.genovich.components.ShowProgress
import com.genovich.components.TryAgain
import com.genovich.components.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Builds the whole app. Every port has a default, so a caller (or a test) only passes what it
 * wants to replace. The stores are declared once here and passed by name to every function
 * that needs them, so the whole app shares one instance of each.
 */
fun JetNewsAssembly(
    postsRepository: PostsRepository,
    interestsRepository: InterestsRepository,
    sharePost: Action<Post, Unit>,
    favoritesStore: FavoritesStore = FavoritesStore(),
    selectedTopicsStore: SelectedTopicsStore = SelectedTopicsStore(),
    getFavorites: Action<Unit, Set<String>> = GetFavorites(favoritesStore),
    isFavorite: Action<String, Boolean> = IsFavorite(favoritesStore),
    toggleFavorite: Action<String, Unit> = ToggleFavorite(favoritesStore),
    getSelectedTopics: Action<Unit, Set<String>> = GetSelectedTopics(selectedTopicsStore),
    selectTopic: Action<TopicSelection, Unit> = SelectTopic(selectedTopicsStore),
    loadPosts: Action<Unit, OneOf<List<Post>, Throwable>> = LoadPosts(postsRepository),
    loadPost: Action<String, OneOf<Post, Throwable>> = LoadPost(postsRepository),
    loadInterests: Action<Unit, OneOf<Interests, Throwable>> = LoadInterests(interestsRepository),
    savedScreen: MutableStateFlow<String?> = MutableStateFlow(null),
    restoreScreen: Action<Unit, Screen> = RestoreScreen { savedScreen.value },
    saveScreen: Action<Screen, Unit> = SaveScreen { savedScreen.value = it },
    rememberHome: Action<Unit, Unit> = Action { saveScreen(Screen.Home) },
    rememberArticle: Action<String, Unit> = Action { saveScreen(Screen.Article(it)) },
    rememberInterests: Action<Unit, Unit> = Action { saveScreen(Screen.Interests) },
    article: () -> Pair<Action<String, Unit>, StateFlow<ArticleFeatureUiState<ArticleUiState>?>> = {
        RememberScreen(
            remember = rememberArticle,
            screen = ArticleFeature(
                content = ArticleContent(loadPost, isFavorite, toggleFavorite, sharePost),
                close = showChannel()
            ),
            rememberHome = rememberHome
        )
    },
    home: Pair<Action<Screen, Nothing>, StateFlow<HomeFeatureUiState?>> = HomeFeature(
        restoredArticle = article(),
        home = TryAgain(
            action = LoadAndShow(
                load = ShowProgress(loadPosts, Publish<Progress>()),
                show = ShowHome(
                    getFavorites = getFavorites,
                    showHome = showChannel(),
                    toggleFavorite = toggleFavorite,
                    openArticle = showChannel(),
                    article = article(),
                    refresh = Refresh(
                        waitForRefresh = showChannel(),
                        reload = ShowProgress(loadPosts, Publish<Progress>()),
                        showError = showChannel()
                    )
                )
            ),
            showError = showChannel()
        )
    ),
    interests: Pair<Action<Screen, Nothing>, StateFlow<InterestsFeatureUiState?>> = InterestsFeature(
        // Restored on Interests: open at once (nothing to wait for), save Home on close
        restored = OnDemandFeature(
            open = rememberInterests to MutableStateFlow<UiState<Unit, Unit>?>(null),
            close = ThenRemember(showChannel<Unit, Unit>(), rememberHome),
            featureBuilder = { _: Unit -> InterestsContent(loadInterests, getSelectedTopics, selectTopic) }
        ),
        // From the drawer: save Interests once it's opened, Home once it's closed
        drawer = OnDemandFeature(
            open = ThenRemember(showChannel<Unit, Unit>(), rememberInterests),
            close = ThenRemember(showChannel<Unit, Unit>(), rememberHome),
            featureBuilder = { _: Unit -> InterestsContent(loadInterests, getSelectedTopics, selectTopic) }
        )
    )
): Pair<Action<Unit, Nothing>, StateFlow<JetNewsUiState?>> = JetNews(restoreScreen, home, interests)
