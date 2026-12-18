package com.example.jetnews.platform

import com.example.jetnews.flow.navigation.Screen
import com.genovich.components.Action

/**
 * Saves the screen the user is on with [save], somewhere that survives process death (in the
 * app, a `SavedStateHandle` entry).
 */
class SaveScreen(
    val save: (String) -> Unit
) : Action<Screen, Unit>() {

    override suspend fun invoke(input: Screen) = save(encodeScreen(input))
}

/**
 * The screen saved by [SaveScreen] ([saved] reads it back), or Home when nothing (or nothing
 * readable) was saved.
 */
class RestoreScreen(
    val saved: () -> String?
) : Action<Unit, Screen>() {

    override suspend fun invoke(input: Unit): Screen = decodeScreen(saved())
}

private const val HOME = "home"
private const val INTERESTS = "interests"
private const val ARTICLE = "article/"

internal fun encodeScreen(screen: Screen): String = when (screen) {
    Screen.Home -> HOME
    Screen.Interests -> INTERESTS
    is Screen.Article -> ARTICLE + screen.postId
}

internal fun decodeScreen(saved: String?): Screen = when {
    saved == INTERESTS -> Screen.Interests
    saved != null && saved.startsWith(ARTICLE) -> Screen.Article(saved.removePrefix(ARTICLE))
    else -> Screen.Home
}
