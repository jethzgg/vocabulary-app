package com.group10.vocabulary

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.group10.vocabulary.dictionary.DictionaryViewModel
import com.group10.vocabulary.navigation.AppNavHost
import com.group10.vocabulary.time.DayRolloverObserver
import com.group10.vocabulary.ui.theme.VocabularyTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        val container = (application as VocabularyApplication).container
        lifecycleScope.launch { container.initializeClock() }
        lifecycle.addObserver(
            DayRolloverObserver(
                context = this,
                clock = container.clock,
                scope = lifecycleScope,
                onDaySignal = container::refreshClock,
            ),
        )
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
                    review = container.review,
                    practice = container.practice,
                    progress = container.progress,
                    debugClock = container.debugClock,
                )
            }
        }
    }
}
