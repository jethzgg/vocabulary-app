# Verification Report (M4–M5 · Lê Nguyễn Thành)

**Branch:** `feat/m4-progress-thanh` (base commit `c5e9592` + local `QuizContent.kt` fix)  
**Date:** 2026-12-17  
**Build Variant:** `com.group10.vocabulary.debug`

---

## 1. Automated Build & JVM Unit Tests (`T063` Part 1)

**Command:**
```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --no-daemon
```

**Result:** `BUILD SUCCESSFUL` (exit code `0`) — **63 / 63 unit tests passed** (`0` failures, `0` errors, `0` skipped):

| Test Suite | Tests | Failures | Errors | Skipped |
| :--- | :---: | :---: | :---: | :---: |
| `DictionarySearchNormalizerTest` | 3 | 0 | 0 | 0 |
| `DictionarySeedValidatorTest` | 10 | 0 | 0 | 0 |
| `ListNameNormalizerTest` | 6 | 0 | 0 | 0 |
| `PracticeSessionViewModelTest` | 11 | 0 | 0 | 0 |
| `QuizGeneratorTest` | 9 | 0 | 0 | 0 |
| `QuizOptionNormalizerTest` | 7 | 0 | 0 | 0 |
| `LeitnerEngineTest` | 6 | 0 | 0 | 0 |
| `ClockProviderTest` | 6 | 0 | 0 | 0 |
| `DebugOffsetClockProviderTest` | 5 | 0 | 0 | 0 |

---

## 2. UI Audit & Bug Fix (`T062` Code & Contract Audit)

### Fix Applied
- **`app/src/main/java/com/group10/vocabulary/practice/QuizContent.kt`**:
  - When a quiz option is selected (`feedback != null`), option `Card`s become `enabled = false` to lock choices. Material 3 `Card` renders `disabledContainerColor` / `disabledContentColor` when disabled, which previously washed out the green (`primaryContainer`) and red (`errorContainer`) feedback highlights.
  - Added explicit `disabledContainerColor` and `disabledContentColor` matching `containerColor` / `contentColor` for both the correct option and the selected wrong option.

### 7-Screen Empty-State & Guard Audit (`contracts/core-ui.md` §3)

| Screen | Verified Behavior in Code | Status |
| :--- | :--- | :---: |
| **App Startup / Seed** (`AppNavHost.kt`) | `DictionarySeedState.Loading` shows spinner + `"Loading dictionary"`; `Error` shows message + `"Retry"` button and blocks tabs until `Ready` and `clockLoaded`. | Verified in code |
| **Dictionary** (`DictionaryScreen.kt`) | Empty query shows Topic chips + Recent Searches (or `"No recent searches yet"`); empty search results show `"No matching words"` + `"Clear search"` & `"Switch direction"`; search error shows `"Retry"`. | Verified in code |
| **My Lists** (`MyListsScreen.kt`) | Empty state shows `"Create List"` & `"Open Dictionary"`; `ListNameDialog` renders inline `supportingText` error for duplicate NFC names; delete shows `AlertDialog` confirmation. | Verified in code |
| **List Detail** (`ListDetailScreen.kt`, `ListDetailViewModel.kt`) | `0` words disables `"Flashcards"` & `"Quick Quiz"`, shows empty explanation + `"Open Dictionary"`; `<2` distinct meanings sets `INSUFFICIENT_QUIZ_MEANINGS_MESSAGE` without navigating away. | Verified in code |
| **Review Today** (`ReviewTodayScreen.kt`) | `0` saved words shows `NoSavedWordsCard` + `"Open Dictionary"`; `0` due words shows `BoxSummaryCard` + `"All caught up for today!"` + next due date (`nextUpcomingReviewDate`) + `"Open Dictionary"`. | Verified in code |
| **Practice Session** (`PracticeSessionScreen.kt`, `FlashcardContent.kt`, `QuizContent.kt`) | Flashcard/Daily Review `"Forgot"` & `"Remembered"` gated by `isRevealed && !isSubmitting`; Quiz locks options on feedback, displays text (`"Correct"`/`"Incorrect"` + `"Correct meaning: ..."`) and color (fixed disabled colors), requires `"Next"`/`"See Results"`; `BackHandler` + `"Exit"` open confirmation dialog; `submitError` keeps current item with `"Retry"`. | Verified in code + unit tests (`PracticeSessionViewModelTest`) |
| **Home (Progress)** (`HomeScreen.kt`, `AppNavHost.kt`) | Empty `recentQuizScores` renders empty-state card; `DemoClockBanner`/`DemoClockDialog` gated by `BuildConfig.DEBUG && debugClock != null`; `NavHost` start destination is `Tab.HOME.route` (`"home"`) with no auto-restore of interrupted sessions. | Verified in code |

---

## 3. Emulator / On-Device Verification Blocker (`T059`, `T063` Part 2, `T066`)

- **Host SDK / AVD state:** Only `Medium_Phone_API_37.0` (`system-images\android-37.0\google_apis_playstore\x86_64`) was installed (no API 35 image present; no physical Android device attached).
- **Boot failure / offline hang:**
  - Attempt 1 (`-gpu swiftshader_indirect`): `emulator-5554` remained `offline` after ~2m30s.
  - Attempt 2 (default GPU): Emulator log reported host NVIDIA driver `532.10.0` below minimum required `553.35.0`, falling back to `lavapipe` software Vulkan and `swiftshader` GLES without a `default_boot` snapshot. `emulator-5554` remained `offline` (`sys.boot_completed` empty) after >4 minutes of cold boot and `adb reconnect offline`.
- **Blocked commands (must be run on an online API 35 emulator or physical device):**
  1. `.\gradlew.bat :app:connectedDebugAndroidTest --no-daemon` (`T063` part 2, including `Migration2To3Test`, `PracticeRepositoryTest`, `ProgressRepositoryTest`, `PersistenceAndInterruptionTest`, `DailyReviewAndHomeJourneyTest`, `PracticeJourneyTest`)
  2. `.\gradlew.bat :app:installDebug` + `adb shell pm clear com.group10.vocabulary.debug` + offline Force Stop & relaunch verification (`T059`, `T062` live interruption check)
  3. 3-person 3–5 minute offline classroom demo rehearsal (`T066`) and convergence merges to `main` (`T070`, `T071`) with Minh & Quang.
