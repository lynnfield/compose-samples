package com.example.jetnews.flow.interests

import com.example.jetnews.data.Result
import com.example.jetnews.data.interests.GetSelectedTopics
import com.example.jetnews.data.interests.InterestsRepository
import com.example.jetnews.data.interests.SelectTopic
import com.example.jetnews.data.interests.SelectedTopicsStore
import com.example.jetnews.data.interests.TopicSelection
import com.example.jetnews.flow.common.LoadAndShowUiState
import com.example.jetnews.flow.navigation.Screen
import com.example.jetnews.flow.navigation.ThenRemember
import com.example.jetnews.testing.FakeInterestsRepository
import com.genovich.components.Action
import com.genovich.components.OnDemandFeature
import com.genovich.components.OneOf
import com.genovich.components.Show
import com.genovich.components.TryAgainUiState
import com.genovich.components.UiState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InterestsFeatureTest {

    private val store = SelectedTopicsStore()

    private fun loadInterests(repository: FakeInterestsRepository = FakeInterestsRepository()) =
        LoadInterests(repository)

    private val remembered = mutableListOf<String>()

    private fun TestScope.startInterestsFeature(
        restored: Screen = Screen.Home,
        loadInterests: Action<Unit, OneOf<Interests, Throwable>> = loadInterests()
    ) = InterestsFeature(
        restored = OnDemandFeature(
            open = Action<Unit, Unit> { remembered += "interests" } to MutableStateFlow<UiState<Unit, Unit>?>(null),
            close = ThenRemember(Show<Unit, Unit>(), Action { remembered += "home" }),
            featureBuilder = { _: Unit -> InterestsContent(loadInterests, GetSelectedTopics(store), SelectTopic(store)) }
        ),
        drawer = OnDemandFeature(
            open = ThenRemember(Show<Unit, Unit>(), Action { remembered += "interests" }),
            close = ThenRemember(Show<Unit, Unit>(), Action { remembered += "home" }),
            featureBuilder = { _: Unit -> InterestsContent(loadInterests, GetSelectedTopics(store), SelectTopic(store)) }
        )
    ).let { (feature, uiState) ->
        backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { feature(restored) } to uiState
    }

    @Test
    fun loadInterests_combinesAllThree() = runTest {
        assertEquals(
            OneOf.First(Interests(mapOf("Android" to listOf("Kotlin")), listOf("Person"), listOf("Publication"))),
            loadInterests()(Unit)
        )
    }

    @Test
    fun loadInterests_stopsAtTheFirstError() = runTest {
        val exception = IllegalStateException("boom")

        assertEquals(
            OneOf.Second(exception),
            loadInterests(FakeInterestsRepository(peopleError = exception))(Unit)
        )
    }

    @Test
    fun loadInterests_runsAllThreeInParallel() = runTest {
        val started = mutableListOf<String>()
        val pending = mutableListOf<() -> Unit>()
        val repository = object : InterestsRepository {
            override fun getTopics(callback: (Result<Map<String, List<String>>>) -> Unit) {
                started += "topics"
                pending += { callback(Result.Success(emptyMap())) }
            }

            override fun getPeople(callback: (Result<List<String>>) -> Unit) {
                started += "people"
                pending += { callback(Result.Success(emptyList())) }
            }

            override fun getPublications(callback: (Result<List<String>>) -> Unit) {
                started += "publications"
                pending += { callback(Result.Success(emptyList())) }
            }
        }
        val load = backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) {
            LoadInterests(repository)(Unit)
        }

        assertEquals(listOf("topics", "people", "publications"), started)
        pending.forEach { it() }
        assertEquals(OneOf.First(Interests(emptyMap(), emptyList(), emptyList())), load.await())
    }

    @Test
    fun opensSelectsATopicAndCloses() = runTest {
        val (_, uiState) = startInterestsFeature()
        (uiState.value as InterestsFeatureUiState.Closed).open.value.action(Unit)

        val open = uiState.value as InterestsFeatureUiState.Open
        val content = (open.interests!!.value as TryAgainUiState.Action).flow.value
            as LoadAndShowUiState.Content
        content.content.value.action(TopicSelection("Topics-Android-Kotlin", selected = true))

        assertEquals(setOf("Topics-Android-Kotlin"), content.content.value.input.selectedTopics)

        open.close.value.action(Unit)
        assertTrue(uiState.value is InterestsFeatureUiState.Closed)
        assertEquals(listOf("interests", "home"), remembered)
    }

    @Test
    fun selectionSurvivesReopening() = runTest {
        val (_, uiState) = startInterestsFeature()
        store.setSelected("People- -Person", true)

        (uiState.value as InterestsFeatureUiState.Closed).open.value.action(Unit)

        val open = uiState.value as InterestsFeatureUiState.Open
        val content = (open.interests!!.value as TryAgainUiState.Action).flow.value
            as LoadAndShowUiState.Content
        assertEquals(setOf("People- -Person"), content.content.value.input.selectedTopics)
    }

    @Test
    fun restoredInterestsAreOpenFromTheStartAndCloseToTheDrawer() = runTest {
        val (_, uiState) = startInterestsFeature(restored = Screen.Interests)

        val open = uiState.value as InterestsFeatureUiState.Open
        assertTrue((open.interests!!.value as TryAgainUiState.Action).flow.value is LoadAndShowUiState.Content)

        open.close.value.action(Unit)
        assertTrue(uiState.value is InterestsFeatureUiState.Closed)
        assertEquals(listOf("interests", "home"), remembered)
    }

    @Test
    fun restoredArticleOrHomeLeavesInterestsClosed() = runTest {
        val (_, uiState) = startInterestsFeature(restored = Screen.Article("post1"))

        assertTrue(uiState.value is InterestsFeatureUiState.Closed)
        assertEquals(emptyList<String>(), remembered)
    }

    @Test
    fun interestsCanBeClosedWhileTheyLoad() = runTest {
        val (_, uiState) = startInterestsFeature(
            loadInterests = Action { awaitCancellation() }
        )
        (uiState.value as InterestsFeatureUiState.Closed).open.value.action(Unit)

        val open = uiState.value as InterestsFeatureUiState.Open
        assertNull(open.interests)

        open.close.value.action(Unit)
        assertTrue(uiState.value is InterestsFeatureUiState.Closed)
    }
}
