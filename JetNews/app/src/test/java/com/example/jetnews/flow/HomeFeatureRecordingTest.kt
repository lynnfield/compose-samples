/*
 * Copyright 2020 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.example.jetnews.flow

import com.example.jetnews.flow.navigation.Screen
import com.genovich.components.Action
import java.io.File
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Records a run of [HomeFeature] (Visual IDE's `record`): the app comes back after process death
 * on an article, the user reads it and goes Back, and Home starts. The journal is
 * `app/journals/restored-article.journal.json`, replayed by `HomeFeatureRestoredArticleReplayTest`.
 */
class HomeFeatureRecordingTest {

    @Test
    fun restoredArticle() = runBlocking {
        val opened = mutableListOf<String>()
        var homeStarted = false
        val journal = RunJournal("com.example.jetnews.flow.HomeFeature")
        val action = HomeFeatureRecording(
            journal = journal,
            // The article screen: the user reads it and goes Back.
            restoredArticle = Action { postId -> opened += postId },
            home = Action {
                homeStarted = true
                awaitCancellation()
            }
        )
        val run = launch { action(Screen.Article("dc523f0ed25c")) }
        while (!homeStarted) yield()
        run.cancel()
        run.join()
        journal.writeTo(File("build/visual-ide/journals/restored-article.journal.json"))

        assertEquals(listOf("dc523f0ed25c"), opened)
    }
}
