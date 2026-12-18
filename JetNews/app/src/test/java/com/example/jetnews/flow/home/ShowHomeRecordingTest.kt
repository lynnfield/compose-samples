package com.example.jetnews.flow.home

import com.example.jetnews.data.favorites.FavoritesStore
import com.example.jetnews.data.favorites.GetFavorites
import com.example.jetnews.data.favorites.ToggleFavorite
import com.example.jetnews.model.Post
import com.example.jetnews.testing.testPost
import com.genovich.components.Action
import java.io.File
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Records a run of [ShowHome] (Visual IDE's `record`): on Home the user bookmarks a post, opens
 * another one and closes it, then pulls to refresh and gets new posts. Home, the open article and
 * pull to refresh wait side by side (a race), so the journal interleaves their calls. Written to
 * `build/visual-ide/journals/bookmark-open-refresh.journal.json`; `journals/` keeps the recording
 * the replay test was generated from.
 */
class ShowHomeRecordingTest {

    private val posts = List(2) { testPost("post$it") }
    private val refreshed = List(3) { testPost("post$it") }

    @Test
    fun bookmarkOpenRefresh() = runBlocking {
        val store = FavoritesStore()
        val tapped = Channel<String>()
        val opened = Channel<String>()
        val pulled = Channel<List<Post>>()
        val journal = RunJournal("com.example.jetnews.flow.home.ShowHome")
        val action = ShowHomeRecording(
            journal = journal,
            getFavorites = GetFavorites(store),
            // The scripted user: each T-function answers what the test sends it.
            showHome = Action { tapped.receive() },
            toggleFavorite = ToggleFavorite(store),
            openArticle = Action { opened.receive() },
            // The article closes right away.
            article = Action { },
            refresh = Action { pulled.receive() }
        )
        val run = launch { action(posts) }
        // Each answer, then the flow's turn: Home is waiting at all three again before the next one.
        suspend fun settle() = repeat(10) { yield() }
        tapped.send("post0")
        settle()
        opened.send("post1")
        settle()
        pulled.send(refreshed)
        settle()
        run.cancel()
        run.join()
        journal.writeTo(File("build/visual-ide/journals/bookmark-open-refresh.journal.json"))

        assertEquals(setOf("post0"), store.favorites.value)
    }
}
