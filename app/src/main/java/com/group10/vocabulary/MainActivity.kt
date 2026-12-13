package com.group10.vocabulary

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.group10.vocabulary.dictionary.DictionaryViewModel
import com.group10.vocabulary.navigation.AppNavHost
import com.group10.vocabulary.ui.theme.VocabularyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as VocabularyApplication).container
        val dictionaryFactory = viewModelFactory {
            initializer {
                DictionaryViewModel(container.dictionary, container.dictionaryInitializer, container.preferences)
            }
        }
        setContent {
            VocabularyTheme {
                AppNavHost(
                    dictionary = viewModel(factory = dictionaryFactory),
                    wordLists = container.wordLists,
                )
            }
        }
    }
}
