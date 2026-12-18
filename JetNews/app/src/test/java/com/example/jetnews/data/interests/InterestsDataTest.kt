package com.example.jetnews.data.interests

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class InterestsDataTest {

    @Test
    fun selectTopic_selectsAndDeselects() = runTest {
        val store = SelectedTopicsStore()
        val selectTopic = SelectTopic(store)
        val getSelectedTopics = GetSelectedTopics(store)

        selectTopic(TopicSelection("Topics-Android-Kotlin", selected = true))
        assertEquals(setOf("Topics-Android-Kotlin"), getSelectedTopics(Unit))

        selectTopic(TopicSelection("Topics-Android-Kotlin", selected = false))
        assertEquals(emptySet<String>(), getSelectedTopics(Unit))
    }
}
