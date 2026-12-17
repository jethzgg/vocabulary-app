package com.group10.vocabulary.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.group10.vocabulary.practice.PracticeRepository
import com.group10.vocabulary.practice.PracticeSessionScreen
import com.group10.vocabulary.practice.PracticeSessionUiState
import com.group10.vocabulary.practice.PracticeSessionViewModel
import com.group10.vocabulary.practice.PracticeType
import com.group10.vocabulary.progress.HomeScreen as ProgressHomeScreen
import com.group10.vocabulary.progress.HomeViewModel
import com.group10.vocabulary.progress.ProgressRepository
import com.group10.vocabulary.review.DemoClockBanner
import com.group10.vocabulary.review.DemoClockDialog
import com.group10.vocabulary.review.ReviewRepository
import com.group10.vocabulary.review.ReviewTodayScreen
import com.group10.vocabulary.review.ReviewTodayViewModel
import com.group10.vocabulary.time.DebugOffsetClockProvider
import com.group10.vocabulary.ui.theme.BrutalBorderWidth
import com.group10.vocabulary.ui.theme.BrutalCard
import com.group10.vocabulary.ui.theme.BrutalPalette
import com.group10.vocabulary.ui.theme.BrutalWrapButton
import com.group10.vocabulary.ui.theme.brutalHardShadow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

private const val WORD_ID = "wordId"
private const val HIGHLIGHT_IDS = "highlightMeaningIds"
private const val WORD_DETAIL = "word_detail"
private const val LIST_ID = "listId"
private const val LIST_DETAIL = "list_detail"
private const val PRACTICE = "practice"
private const val PRACTICE_MODE = "mode"
private const val SESSION_ID = "sessionId"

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
    practice: PracticeRepository? = null,
    progress: ProgressRepository? = null,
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
                VocabularyNavigation(dictionary, wordLists, review, practice, progress, debugClock)
            }
        }
    }
}

@Composable
private fun VocabularyNavigation(
    dictionary: DictionaryViewModel,
    wordLists: WordListRepository?,
    review: ReviewRepository?,
    practice: PracticeRepository?,
    progress: ProgressRepository?,
    debugClock: DebugOffsetClockProvider?,
) {
    val navigation = rememberNavController()
    val entry by navigation.currentBackStackEntryAsState()
    val currentRoute = entry?.destination?.route
    val wordOpen by dictionary.wordOpen.collectAsStateWithLifecycle()
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(dictionary) {
        dictionary.message.filterNotNull().collectLatest { messages.showSnackbar(it) }
    }

    fun openTab(tab: Tab) {
        if (dictionary.wordOpen.value != DictionaryWordOpen.Idle) return
        if (navigation.currentDestination?.route == tab.route) return
        navigation.navigate(tab.route) {
            popUpTo(navigation.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = BrutalPalette.MintCanvas,
        snackbarHost = { SnackbarHost(messages) },
        bottomBar = {
            if (Tab.entries.any { it.route == currentRoute }) {
                TabBar(currentRoute, enabled = wordOpen == DictionaryWordOpen.Idle, openTab = ::openTab)
            }
        },
    ) { padding ->
        NavHost(navigation, Tab.HOME.route, Modifier.padding(padding)) {
            composable(Tab.HOME.route) {
                if (progress != null) {
                    val homeViewModel: HomeViewModel = viewModel(
                        factory = HomeViewModel.factory(progress),
                    )
                    ProgressHomeScreen(
                        viewModel = homeViewModel,
                        onOpenDictionary = { openTab(Tab.DICTIONARY) },
                        onOpenLists = { openTab(Tab.LISTS) },
                        onOpenReview = { openTab(Tab.REVIEW) },
                        debugClock = debugClock,
                    )
                } else {
                    val dueSummaryFlow = remember(review) { review?.observeDueSummary() }
                    val dueCount = dueSummaryFlow?.collectAsStateWithLifecycle(initialValue = null)?.value?.totalDueCount ?: 0
                    FallbackHomeScreen(
                        dueCount = dueCount,
                        openDictionary = { openTab(Tab.DICTIONARY) },
                        debugClock = debugClock,
                    )
                }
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
                        factory = ListDetailViewModel.factory(listId, wordLists, practice),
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
                        onStartFlashcards = practice?.let {
                            { targetListId ->
                                navigation.navigate(practiceFlashcardRoute(targetListId)) {
                                    launchSingleTop = true
                                }
                            }
                        },
                        onQuizSessionStarted = practice?.let {
                            { targetListId, sessionId ->
                                if (navigation.currentDestination?.route?.startsWith(LIST_DETAIL) == true) {
                                    navigation.navigate(practiceQuizRoute(targetListId, sessionId)) {
                                        launchSingleTop = true
                                    }
                                }
                            }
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
                    var isLaunchingDailyReview by remember { mutableStateOf(false) }
                    ReviewTodayScreen(
                        viewModel = reviewViewModel,
                        onOpenWord = { wordId ->
                            navigation.navigate(wordDetailRoute(wordId, emptyList())) { launchSingleTop = true }
                        },
                        onOpenDictionary = { openTab(Tab.DICTIONARY) },
                        onStartDailyReview = practice?.let { repo ->
                            { dueWordIds ->
                                if (!isLaunchingDailyReview && dueWordIds.isNotEmpty()) {
                                    isLaunchingDailyReview = true
                                    scope.launch(Dispatchers.Main.immediate) {
                                        try {
                                            repo.startDailyReviewSession(dueWordIds)
                                                .onSuccess { session ->
                                                    if (navigation.currentDestination?.route == Tab.REVIEW.route) {
                                                        navigation.navigate(practiceDailyReviewRoute(session.sessionId)) {
                                                            launchSingleTop = true
                                                        }
                                                    }
                                                }
                                                .onFailure { error ->
                                                    messages.showSnackbar(
                                                        error.message ?: "Could not start Daily Review.",
                                                    )
                                                }
                                        } finally {
                                            isLaunchingDailyReview = false
                                        }
                                    }
                                }
                            }
                        },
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
            composable(
                route = "$PRACTICE/{$PRACTICE_MODE}?$LIST_ID={$LIST_ID}&$SESSION_ID={$SESSION_ID}",
                arguments = listOf(
                    navArgument(PRACTICE_MODE) { type = NavType.StringType },
                    navArgument(LIST_ID) {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument(SESSION_ID) {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                ),
            ) { destination ->
                val args = destination.arguments
                val modeArg = args?.getString(PRACTICE_MODE).orEmpty()
                val mode = runCatching { PracticeType.valueOf(modeArg) }.getOrNull()
                val listId = args?.getLong(LIST_ID)?.takeIf { it > 0L }
                val sessionId = args?.getLong(SESSION_ID)?.takeIf { it > 0L }

                if (practice == null || mode == null) {
                    PlaceholderScreen("Practice", "Practice session is unavailable.")
                } else {
                    val practiceViewModel: PracticeSessionViewModel = viewModel(
                        factory = PracticeSessionViewModel.factory(practice),
                    )
                    LaunchedEffect(mode, listId, sessionId) {
                        if (practiceViewModel.uiState.value is PracticeSessionUiState.Idle) {
                            when (mode) {
                                PracticeType.FLASHCARD -> {
                                    if (listId != null) {
                                        practiceViewModel.startFlashcards(listId)
                                    }
                                }
                                PracticeType.QUIZ -> {
                                    if (sessionId != null) {
                                        val prestarted = practice.getActiveSession(sessionId)
                                        if (prestarted != null) {
                                            practiceViewModel.attachPrestartedQuiz(prestarted)
                                        } else if (navigation.currentDestination?.route?.startsWith(PRACTICE) == true) {
                                            navigation.popBackStack()
                                        }
                                    } else if (listId != null) {
                                        practiceViewModel.startQuiz(listId)
                                    }
                                }
                                PracticeType.DAILY_REVIEW -> {
                                    if (sessionId != null) {
                                        val prestarted = practice.getActiveSession(sessionId)
                                        if (prestarted != null) {
                                            practiceViewModel.attachPrestartedDailyReview(prestarted)
                                        } else if (navigation.currentDestination?.route?.startsWith(PRACTICE) == true) {
                                            navigation.popBackStack()
                                        }
                                    } else if (review != null) {
                                        val dueIds = review.snapshotDueWordIds()
                                        practiceViewModel.startDailyReview(dueIds)
                                    } else {
                                        practiceViewModel.startDailyReview(emptyList())
                                    }
                                }
                            }
                        }
                    }
                    PracticeSessionScreen(
                        viewModel = practiceViewModel,
                        onReturnToOrigin = {
                            if (navigation.currentDestination?.route?.startsWith(PRACTICE) == true) {
                                navigation.popBackStack()
                            }
                        },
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
    val pillShape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .brutalHardShadow(offsetX = 4.dp, offsetY = 4.dp, cornerRadius = 28.dp),
        ) {
            Surface(
                shape = pillShape,
                color = BrutalPalette.White,
                border = BorderStroke(BrutalBorderWidth, BrutalPalette.Ink),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Tab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route
                        val tint = when {
                            !enabled -> BrutalPalette.DisabledContent
                            selected -> BrutalPalette.Orange
                            else -> BrutalPalette.Ink
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_${tab.route}")
                                .selectable(
                                    selected = selected,
                                    enabled = enabled,
                                    role = Role.Tab,
                                    onClick = { openTab(tab) },
                                )
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = tab.label,
                                color = tint,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StartupStatus(message: String? = null, retry: (() -> Unit)? = null) {
    Scaffold(containerColor = BrutalPalette.MintCanvas) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (message == null) {
                CircularProgressIndicator(color = BrutalPalette.Ink)
                Text("Loading dictionary", style = MaterialTheme.typography.titleMedium)
            } else {
                BrutalCard(containerColor = BrutalPalette.White) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(message, style = MaterialTheme.typography.titleMedium)
                        retry?.let {
                            BrutalWrapButton(onClick = it) { Text("Retry") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FallbackHomeScreen(
    dueCount: Int,
    openDictionary: () -> Unit,
    debugClock: DebugOffsetClockProvider? = null,
) {
    var showDemoClock by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Home", style = MaterialTheme.typography.headlineLarge)
        BrutalCard(containerColor = BrutalPalette.Cream) {
            Text(
                text = "$dueCount due · 0 reviewed",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
        if (BuildConfig.DEBUG && debugClock != null) {
            DemoClockBanner(
                clock = debugClock,
                onOpenDialog = { showDemoClock = true },
            )
        }
        BrutalWrapButton(onClick = openDictionary) { Text("Open Dictionary") }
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        BrutalCard(containerColor = BrutalPalette.White) {
            Text(body, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
        }
    }
}

private fun wordDetailRoute(wordId: Long, highlights: List<Long>): String =
    if (highlights.isEmpty()) "$WORD_DETAIL/$wordId"
    else "$WORD_DETAIL/$wordId?$HIGHLIGHT_IDS=${highlights.joinToString(",")}"

private fun listDetailRoute(listId: Long): String = "$LIST_DETAIL/$listId"

private fun practiceFlashcardRoute(listId: Long): String =
    "$PRACTICE/${PracticeType.FLASHCARD.name}?$LIST_ID=$listId"

private fun practiceQuizRoute(listId: Long, sessionId: Long): String =
    "$PRACTICE/${PracticeType.QUIZ.name}?$LIST_ID=$listId&$SESSION_ID=$sessionId"

private fun practiceDailyReviewRoute(sessionId: Long): String =
    "$PRACTICE/${PracticeType.DAILY_REVIEW.name}?$SESSION_ID=$sessionId"
