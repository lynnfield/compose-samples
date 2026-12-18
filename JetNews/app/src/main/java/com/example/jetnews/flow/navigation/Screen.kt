package com.example.jetnews.flow.navigation

/**
 * The screen the user is on, remembered so the app reopens on it after process death.
 */
sealed class Screen {
    object Home : Screen()
    object Interests : Screen()
    data class Article(val postId: String) : Screen()
}
