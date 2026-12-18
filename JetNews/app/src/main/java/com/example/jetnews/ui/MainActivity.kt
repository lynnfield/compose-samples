/*
 * Copyright 2019 Google, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.example.jetnews.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.jetnews.JetnewsApplication
import com.example.jetnews.flow.JetNewsAssembly
import com.example.jetnews.platform.ActivityResultPort
import com.example.jetnews.platform.RestoreScreen
import com.example.jetnews.platform.SaveScreen
import com.example.jetnews.platform.SharePost

private const val SAVED_SCREEN = "screen"

class MainActivity : AppCompatActivity() {

    private val viewModel: JetnewsViewModel by viewModels {
        viewModelFactory {
            initializer {
                val appContainer = (application as JetnewsApplication).container
                val shareSheet = ActivityResultPort<Intent>()
                // Saved with the Activity's state, so it survives process death
                val savedState = createSavedStateHandle()
                JetnewsViewModel(
                    program = JetNewsAssembly(
                        postsRepository = appContainer.postsRepository,
                        interestsRepository = appContainer.interestsRepository,
                        sharePost = SharePost(shareSheet),
                        favoritesStore = appContainer.favoritesStore,
                        selectedTopicsStore = appContainer.selectedTopicsStore,
                        restoreScreen = RestoreScreen { savedState[SAVED_SCREEN] },
                        saveScreen = SaveScreen { savedState[SAVED_SCREEN] = it }
                    ),
                    shareSheet = shareSheet
                )
            }
        }
    }

    // Registered before the Activity starts, so a result after a rotation still arrives here
    private val shareSheetLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            viewModel.shareSheet.onResult()
        }

    private val launchShareSheet: (Intent) -> Unit = { intent -> shareSheetLauncher.launch(intent) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.shareSheet.attach(launchShareSheet)

        setContent {
            JetnewsApp(uiState = viewModel.uiState)
        }
    }

    override fun onDestroy() {
        viewModel.shareSheet.detach(launchShareSheet)
        super.onDestroy()
    }
}
