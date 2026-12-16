package com.group10.vocabulary.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.group10.vocabulary.dictionary.DictionaryScreen
import com.group10.vocabulary.dictionary.DictionarySeedState
import com.group10.vocabulary.dictionary.DictionaryViewModel
import com.group10.vocabulary.dictionary.DictionaryWordOpen
import com.group10.vocabulary.dictionary.WordDetailScreen
import com.group10.vocabulary.dictionary.WordDetailState
import com.group10.vocabulary.lists.ListDetailScreen
import com.group10.vocabulary.lists.ListDetailViewModel
import com.group10.vocabulary.lists.MyListsScreen
import com.group10.vocabulary.lists.MyListsViewModel
import com.group10.vocabulary.BuildConfig
import com.group10.vocabulary.lists.SaveToListBottomSheet
import com.group10.vocabulary.lists.WordListRepository
import com.group10.vocabulary.review.DemoClockBanner
import com.group10.vocabulary.review.DemoClockDialog
import com.group10.vocabulary.review.ReviewRepository
import com.group10.vocabulary.review.ReviewTodayScreen
import com.group10.vocabulary.review.ReviewTodayViewModel
import com.group10.vocabulary.time.DebugOffsetClockProvider
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull

private const val WORD_ID = "wordId"
private const val HIGHLIGHT_IDS = "highlightMeaningIds"
private const val WORD_DETAIL = "word_detail"
private const val LIST_ID = "listId"
private const val LIST_DETAIL = "list_detail"

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Default.Home),
    DICTIONARY("dictionary", "Dictionary", Icons.Default.Search),
    LISTS("lists", "My Lists", Icons.AutoMirrored.Filled.List),
    REVIEW("review", "Review Today", Icons.Default.DateRange),
}

@Composable
fun AppNavHost(
    dictionary: DictionaryViewModel,
    wordLists: WordListRepository? = null,
    review: ReviewRepository? = null,
    debugClock: DebugOffsetClockProvider? = null,
) {
    val seedState by dictionary.seedState.collectAsStateWithLifecycle()
    val clockLoaded = if (debugClock == null) {
        true
    } else {
        LaunchedEffect(debugClock) { debugClock.ensureLoaded() }
        debugClock.isLoaded.collectAsStateWithLifecycle().value
    }
    when (val state = seedState) {
        DictionarySeedState.Loading -> StartupStatus()
        is DictionarySeedState.Error -> StartupStatus(state.message, dictionary::retrySeed)
        DictionarySeedState.Ready -> {
            if (!clockLoaded) {
                StartupStatus()
            } else {
                VocabularyNavigation(dictionary, wordLists, review, debugClock)
            }
        }
    }
}

@Composable
private fun VocabularyNavigation(
    dictionary: DictionaryViewModel,
    wordLists: WordListRepository?,
    review: ReviewRepository?,
    debugClock: DebugOffsetClockProvider?,
) {
    val navigation = rememberNavController()
    val entry by navigation.currentBackStackEntryAsState()
    val currentRoute = entry?.destination?.route
    val wordOpen by dictionary.wordOpen.collectAsStateWithLifecycle()
    val messages = remember { SnackbarHostState() }
    LaunchedEffect(dictionary) {
        dictionary.message.filterNotNull().collectLatest { messages.showSnackbar(it) }
    }

    fun openTab(tab: Tab) {
        if (dictionary.wordOpen.value != DictionaryWordOpen.Idle) return
        navigation.navigate(tab.route) {
            popUpTo(navigation.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(messages) },
        bottomBar = {
            if (Tab.entries.any { it.route == currentRoute }) {
                TabBar(currentRoute, enabled = wordOpen == DictionaryWordOpen.Idle, openTab = ::openTab)
            }
        },
    ) { padding ->
        NavHost(navigation, Tab.HOME.route, Modifier.padding(padding)) {
            composable(Tab.HOME.route) {
                val dueSummaryFlow = remember(review) { review?.observeDueSummary() }
                val dueCount = dueSummaryFlow?.collectAsStateWithLifecycle(initialValue = null)?.value?.totalDueCount ?: 0
                HomeScreen(
                    dueCount = dueCount,
                    openDictionary = { openTab(Tab.DICTIONARY) },
                    debugClock = debugClock,
                )
            }
            composable(Tab.DICTIONARY.route) { DictionaryScreen(dictionary) }
            composable(Tab.LISTS.route) {
                if (wordLists == null) {
                    PlaceholderScreen("My Lists", "Your saved words will appear here.")
                } else {
                    val myListsViewModel: MyListsViewModel = viewModel(
                        factory = MyListsViewModel.factory(wordLists),
                    )
                    MyListsScreen(
                        viewModel = myListsViewModel,
                        onOpenList = { listId ->
                            navigation.navigate(listDetailRoute(listId)) { launchSingleTop = true }
                        },
                        onOpenDictionary = { openTab(Tab.DICTIONARY) },
                    )
                }
            }
            composable(
                route = "$LIST_DETAIL/{$LIST_ID}",
                arguments = listOf(navArgument(LIST_ID) { type = NavType.LongType }),
            ) { destination ->
                val listId = requireNotNull(destination.arguments).getLong(LIST_ID)
                if (wordLists == null) {
                    PlaceholderScreen("My Lists", "Your saved words will appear here.")
                } else {
                    val listDetailViewModel: ListDetailViewModel = viewModel(
                        key = "list_detail_$listId",
                        factory = ListDetailViewModel.factory(listId, wordLists),
                    )
                    ListDetailScreen(
                        viewModel = listDetailViewModel,
                        navigateBack = { navigation.popBackStack() },
                        onOpenWord = { wordId ->
                            navigation.navigate(wordDetailRoute(wordId, emptyList())) { launchSingleTop = true }
                        },
                        onOpenDictionary = {
                            navigation.popBackStack()
                            openTab(Tab.DICTIONARY)
                        },
                    )
                }
            }
            composable(Tab.REVIEW.route) {
                if (review == null) {
                    PlaceholderScreen("Review Today", "Save words to start building a review queue.")
                } else {
                    val reviewViewModel: ReviewTodayViewModel = viewModel(
                        factory = ReviewTodayViewModel.factory(review),
                    )
                    ReviewTodayScreen(
                        viewModel = reviewViewModel,
                        onOpenWord = { wordId ->
                            navigation.navigate(wordDetailRoute(wordId, emptyList())) { launchSingleTop = true }
                        },
                        onOpenDictionary = { openTab(Tab.DICTIONARY) },
                    )
                }
            }
            composable(
                route = "$WORD_DETAIL/{$WORD_ID}?$HIGHLIGHT_IDS={$HIGHLIGHT_IDS}",
                arguments = listOf(
                    navArgument(WORD_ID) { type = NavType.LongType },
                    navArgument(HIGHLIGHT_IDS) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { destination ->
                val wordId = requireNotNull(destination.arguments).getLong(WORD_ID)
                val highlights = destination.arguments?.getString(HIGHLIGHT_IDS).orEmpty()
                    .split(',').mapNotNull(String::toLongOrNull).toSet()
                val detail = remember(wordId, dictionary) { dictionary.wordDetail(wordId) }
                val state by detail.collectAsStateWithLifecycle(initialValue = WordDetailState.Loading)
                val scheduleFlow = remember(wordId, wordLists) { wordLists?.observeSchedule(wordId) }
                val schedule = scheduleFlow?.collectAsStateWithLifecycle(initialValue = null)?.value
                var showSaveSheet by rememberSaveable(wordId) { mutableStateOf(false) }

                WordDetailScreen(
                    state = state,
                    highlightMeaningIds = highlights,
                    navigateBack = { navigation.popBackStack() },
                    onSaveToList = wordLists?.let { { showSaveSheet = true } },
                    leitnerBox = schedule?.boxNumber,
                )

                if (showSaveSheet && wordLists != null) {
                    val wordLabel = (state as? WordDetailState.Ready)?.word?.headword.orEmpty()
                    SaveToListBottomSheet(
                        wordId = wordId,
                        wordLists = wordLists,
                        onDismiss = { showSaveSheet = false },
                        wordLabel = wordLabel,
                    )
                }
            }
        }
    }
    if (currentRoute == Tab.DICTIONARY.route) {
        // A click can start saving just before Back, before the UI observes the new state.
        BackHandler {
            if (dictionary.wordOpen.value == DictionaryWordOpen.Idle) navigation.popBackStack()
        }
    }
    LaunchedEffect(wordOpen, currentRoute) {
        val request = wordOpen as? DictionaryWordOpen.Ready ?: return@LaunchedEffect
        val route = navigation.currentDestination?.route ?: return@LaunchedEffect
        if (route == Tab.DICTIONARY.route) {
            navigation.navigate(wordDetailRoute(request.wordId, request.highlights)) { launchSingleTop = true }
        }
        dictionary.completeWordOpen(request)
    }
}

@Composable
private fun TabBar(currentRoute: String?, enabled: Boolean, openTab: (Tab) -> Unit) {
    NavigationBar {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = currentRoute == tab.route,
                enabled = enabled,
                onClick = { openTab(tab) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(tab.label) },
            )
        }
    }
}

@Composable
private fun StartupStatus(message: String? = null, retry: (() -> Unit)? = null) {
    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (message == null) {
                CircularProgressIndicator()
                Text("Loading dictionary")
            } else {
                Text(message, style = MaterialTheme.typography.titleMedium)
                retry?.let { Button(onClick = it) { Text("Retry") } }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    dueCount: Int,
    openDictionary: () -> Unit,
    debugClock: DebugOffsetClockProvider? = null,
) {
    var showDemoClock by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Home", style = MaterialTheme.typography.headlineMedium)
        Text("$dueCount due · 0 reviewed", style = MaterialTheme.typography.bodyLarge)
        if (BuildConfig.DEBUG && debugClock != null) {
            DemoClockBanner(
                clock = debugClock,
                onOpenDialog = { showDemoClock = true },
            )
        }
        Button(onClick = openDictionary) { Text("Open Dictionary") }
    }
    if (showDemoClock && BuildConfig.DEBUG && debugClock != null) {
        DemoClockDialog(
            clock = debugClock,
            onDismiss = { showDemoClock = false },
        )
    }
}

@Composable
private fun PlaceholderScreen(title: String, body: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(body, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun wordDetailRoute(wordId: Long, highlights: List<Long>): String =
    if (highlights.isEmpty()) "$WORD_DETAIL/$wordId"
    else "$WORD_DETAIL/$wordId?$HIGHLIGHT_IDS=${highlights.joinToString(",")}"

private fun listDetailRoute(listId: Long): String = "$LIST_DETAIL/$listId"
