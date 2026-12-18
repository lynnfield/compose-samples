package com.example.jetnews.flow.interests

import com.example.jetnews.data.interests.GetSelectedTopics
import com.example.jetnews.data.interests.SelectTopic
import com.example.jetnews.data.interests.SelectedTopicsStore
import com.example.jetnews.data.interests.TopicSelection
import com.genovich.components.Action
import java.io.File
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Records a run of [ShowInterests] (Visual IDE's `record`): a user selects two topics and
 * deselects one, then leaves the screen. The journal is written to
 * `build/visual-ide/journals/select-topics.journal.json`; `journals/` keeps the recording the
 * replay test was generated from.
 */
class ShowInterestsRecordingTest {

    private val interests = Interests(
        topics = mapOf("Android" to listOf("Kotlin", "Jetpack")),
        people = listOf("Person"),
        publications = listOf("Publication")
    )

    @Test
    fun selectTopics() = runBlocking {
        val store = SelectedTopicsStore()
        val answers = ArrayDeque(
            listOf(
                TopicSelection("Topics-Android-Kotlin", selected = true),
                TopicSelection("Topics-Android-Jetpack", selected = true),
                TopicSelection("Topics-Android-Kotlin", selected = false)
            )
        )
        val journal = RunJournal("com.example.jetnews.flow.interests.ShowInterests")
        val action = ShowInterestsRecording(
            journal = journal,
            getSelectedTopics = GetSelectedTopics(store),
            // The scripted user: answers the screen until the script ends, then leaves.
            showInterests = Action { answers.removeFirstOrNull() ?: awaitCancellation() },
            selectTopic = SelectTopic(store)
        )
        val run = launch { action(interests) }
        while (answers.isNotEmpty()) yield()
        yield()
        run.cancel()
        run.join()
        journal.writeTo(File("build/visual-ide/journals/select-topics.journal.json"))

        assertEquals(setOf("Topics-Android-Jetpack"), store.selectedTopics.value)
    }
}
