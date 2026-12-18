package com.example.jetnews.platform

import com.example.jetnews.flow.navigation.Screen
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SavedScreenTest {

    private var saved: String? = null
    private val save = SaveScreen { saved = it }
    private val restore = RestoreScreen { saved }

    @Test
    fun everyScreenComesBackAsSaved() = runTest {
        listOf(Screen.Home, Screen.Interests, Screen.Article("post/with/slashes")).forEach { screen ->
            save(screen)
            assertEquals(screen, restore(Unit))
        }
    }

    @Test
    fun nothingSavedIsHome() = runTest {
        assertEquals(Screen.Home, restore(Unit))
    }

    @Test
    fun somethingUnreadableIsHome() = runTest {
        saved = "settings"
        assertEquals(Screen.Home, restore(Unit))
    }
}
