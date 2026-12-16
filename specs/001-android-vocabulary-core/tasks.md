# Tasks: Android Vocabulary Core (F1–F6)

**Input:** Design documents from `specs/001-android-vocabulary-core/`  
**Prerequisites:** [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)  
**Team Allocation:** **Nguyễn Phúc Minh (M1)** · **Vũ Duy Quang (M2)** · **Lê Nguyễn Thành (M3)**

**Tests:** Included in every phase because `SPEC.md` §6.3 and `quickstart.md` explicitly require JUnit JVM tests, Room in-memory transaction tests, `MigrationTestHelper` upgrade tests (`1→2`, `2→3`, `1→3`), and API 35 device checks.

## Format: `[ID] [P?] [Story?] Description`
- **`[P]`**: Can run in parallel (different files, no dependency on incomplete tasks).
- **`[Story]`**: Feature slice (`[US1]` = F1 Dictionary, `[US2]` = F2 Lists & Initial Save, `[US3]` = F3 Flashcards, `[US4]` = F4 Quick Quizzes, `[US5]` = F5 Daily Review & Demo Clock, `[US6]` = F6 Progress & Offline Storage).
- Owner is explicitly noted in every task: `(Minh)`, `(Quang)`, or `(Thành)`.

### Owner Workload Summary (66 Tasks Total)
| Thành viên | Mốc chủ trì | Tổng task | Nhóm Task ID chính |
| :--- | :--- | :-: | :--- |
| **Nguyễn Phúc Minh** | M1 + Gatekeeper DB/Nav + Release/F1 M5 | 21 | `T001–T006`, `T011–T020`, `T024`, `T034`, `T057`, `T060`, `T064` |
| **Vũ Duy Quang** | M2 + M4 (F5/Demo Clock) + Migration M5 | 20 | `T007–T009`, `T021–T023`, `T025–T030`, `T047–T052`, `T061`, `T065` |
| **Lê Nguyễn Thành** | M3 + M4 (F6/Daily Review wiring) + M5 điều phối | 25 | `T010`, `T031–T033`, `T035–T046`, `T053–T056`, `T058–T059`, `T062–T063`, `T066` |

---

## Phase 1: Setup (Shared Project Infrastructure — M1 Scaffold)

**Purpose:** Initialize the single-module Kotlin Android Gradle project, pinned version catalog, wrapper, and manifest per [plan.md](plan.md) §2 and [research.md](research.md) R1.

- [X] T001 (Minh) Create Gradle wrapper 8.9, root build config, and pinned version catalog (`AGP 8.7.2`, `Kotlin 2.1.20`, `KSP2 2.1.20-2.0.1`, `Room 2.7.2`, `Compose BOM 2025.04.00`, `Navigation 2.8.9`, `DataStore 1.1.4`, test deps) in `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, and `gradle/wrapper/`
- [X] T002 (Minh) Configure `:app` module (`com.group10.vocabulary`, Debug `.debug` suffix, `minSdk 26`, `compileSdk/targetSdk 35`, `androidx.room` schema export to `app/schemas/`, `AndroidJUnitRunner`) in `app/build.gradle.kts`
- [X] T003 [P] (Minh) Create `app/src/main/AndroidManifest.xml` and Compose Material 3 theme scaffolding in `app/src/main/java/com/group10/vocabulary/ui/theme/Theme.kt`
- [X] T004 [P] (Minh) Create initial single-activity entry point and minimal 4-tab bottom navigation shell (`Home`, `Dictionary`, `My Lists`, `Review Today`) per [contracts/core-ui.md](contracts/core-ui.md) in `app/src/main/java/com/group10/vocabulary/MainActivity.kt` and `app/src/main/java/com/group10/vocabulary/navigation/AppNavHost.kt`

---

## Phase 2: Foundational (Blocking Prerequisites & Parallel Core Domain)

**Purpose:** Establish shared Room DB shell, Preferences DataStore, shared `ClockProvider`, and pure-Kotlin domain engines that can be built and tested in parallel by all 3 members before/alongside feature wiring.

**⚠️ CRITICAL:** `T005`–`T007` block Room persistence across stories; `T008`–`T010` run in parallel on separate packages so Quang and Thành start immediately while Minh builds M1.

- [X] T005 (Minh) Create `AppDatabase` shell (starting at version 1 with `exportSchema = true`) and manual DI container in `app/src/main/java/com/group10/vocabulary/data/AppDatabase.kt` and `app/src/main/java/com/group10/vocabulary/data/AppContainer.kt`
- [X] T006 [P] (Minh) Implement Preferences DataStore wrapper for last dictionary search direction (default `EN_TO_VI`) and Debug offset slot per [data-model.md](data-model.md) in `app/src/main/java/com/group10/vocabulary/data/UserPreferencesStore.kt`
- [X] T007 [P] (Quang) Implement `ClockSnapshot`, `ClockProvider`, `SystemClockProvider`, and test `FixedClockProvider` per [contracts/repository-contracts.md](contracts/repository-contracts.md) §2.1 in `app/src/main/java/com/group10/vocabulary/time/ClockProvider.kt` and `app/src/test/java/com/group10/vocabulary/time/FixedClockProvider.kt`
- [X] T008 [P] (Quang) Implement pure-Kotlin `ListNameNormalizer` (enforcing `data-model.md` constraints for `vocabulary_playlist.name` and `vocabulary_playlist.name_key`) with JUnit tests (including `Đà Nẵng` vs `đà nẵng`) in `app/src/main/java/com/group10/vocabulary/lists/ListNameNormalizer.kt` and `app/src/test/java/com/group10/vocabulary/lists/ListNameNormalizerTest.kt`
- [X] T009 [P] (Quang) Implement pure-Kotlin `LeitnerEngine` transition rules (enforcing `data-model.md` constraints for `space_repetition.box_number`, `space_repetition.next_review_date`, `space_repetition.last_reviewed_at`, `space_repetition.correct_streak`) with dated JUnit tests (`2026-04-10` → `2026-05-04`) in `app/src/main/java/com/group10/vocabulary/review/LeitnerEngine.kt` and `app/src/test/java/com/group10/vocabulary/review/LeitnerEngineTest.kt`
- [X] T010 [P] (Thành) Implement pure-Kotlin `QuizOptionNormalizer` and `ScoreCalculator` (`HALF_UP` rounding) with JUnit tests (Vietnamese diacritic preservation, whitespace/punctuation stripping, rounding halves up) in `app/src/main/java/com/group10/vocabulary/practice/QuizOptionNormalizer.kt` and `app/src/test/java/com/group10/vocabulary/practice/QuizOptionNormalizerTest.kt`

**Checkpoint:** Build compiles, shared `ClockProvider` and pure-Kotlin domain rules pass JVM unit tests; feature slices US1–US6 can progress cleanly.

---

## Phase 3: User Story 1 — Bilingual Dictionary Offline (F1 · M1 · **Nguyễn Phúc Minh**) 🎯 MVP

**Goal:** Deliver a working offline English–Vietnamese dictionary with bidirectional search, sense-level topic browsing, recent searches, and Word Detail from a validated bundled JSON seed.

**Independent Test:** Install Debug APK, turn on Airplane Mode (Wi-Fi off), verify valid seed import, rollback + Retry on invalid seed fixture, AC-F1.1–F1.4 (`itiner`, `lịch trình`, `lich trinh`, Travel-filtered multi-sense word, `zzzznotaword`/`???`/`%`, and retained search history after force-stop).

### Tests for User Story 1 (M1)
- [X] T011 [P] [US1] (Minh) Add JUnit tests for EN→VI/VI→EN search normalization (`đ → d`, diacritic removal, literal `%`/`_`/`???`) and seed JSON contract validation in `app/src/test/java/com/group10/vocabulary/dictionary/DictionarySearchNormalizerTest.kt` and `app/src/test/java/com/group10/vocabulary/dictionary/DictionarySeedValidatorTest.kt`
- [X] T012 [P] [US1] (Minh) Add Room instrumented tests for atomic seed import, invalid-seed rollback + Retry recovery, `meaning_topic` filtering, and 15-item search history retention in `app/src/androidTest/java/com/group10/vocabulary/dictionary/DictionaryDatabaseTest.kt`

### Implementation for User Story 1 (M1)
- [X] T013 [P] [US1] (Minh) Author curated bundled dictionary asset (60–80 words, ≥5 topics, fixed Travel fixture IDs `1001–1005`, multi-sense Travel+Education test word, `equivalentGlossesVi`) per [contracts/dictionary-seed.md](contracts/dictionary-seed.md) in `app/src/main/assets/dictionary_seed.json`
- [X] T014 [P] [US1] (Minh) Implement search key normalizer (`headword_key`, `normalized_vi_meaning`) and JSON seed validator per [contracts/dictionary-seed.md](contracts/dictionary-seed.md) in `app/src/main/java/com/group10/vocabulary/dictionary/DictionaryTextNormalizer.kt` and `app/src/main/java/com/group10/vocabulary/dictionary/DictionarySeedValidator.kt`
- [X] T015 [US1] (Minh) Create Room v1 entities and DAOs implementing `data-model.md` constraints for `word.id`, `word.content`, `word.headword_key`, `word.ipa`, `meaning.id`, `meaning.word_id`, `meaning.part_of_speech`, `meaning.vietnamese_meaning`, `meaning.normalized_vi_meaning`, `meaning.is_primary`, `meaning.equivalent_glosses_json`, `example.id`, `example.meaning_id`, `example.english_sentence`, `example.vietnamese_translation`, `topic.id`, `topic.name`, `meaning_topic.meaning_id`, `meaning_topic.topic_id`, `search_history.id`, `search_history.word_id`, `search_history.query_text`, `search_history.direction`, and `search_history.searched_at` in `app/src/main/java/com/group10/vocabulary/dictionary/DictionaryEntities.kt` and `app/src/main/java/com/group10/vocabulary/dictionary/DictionaryDao.kt`
- [X] T016 [US1] (Minh) Register Room v1 entities/DAO in `app/src/main/java/com/group10/vocabulary/data/AppDatabase.kt`, export schema `app/schemas/com.group10.vocabulary.data.AppDatabase/1.json`, and implement atomic `DictionarySeedImporter` (`Loading`/`Ready`/`Error` + Retry) in `app/src/main/java/com/group10/vocabulary/dictionary/DictionarySeedImporter.kt`
- [X] T017 [US1] (Minh) Implement `DictionaryRepository` (bound `instr()` literal search, EN→VI & VI→EN ranking, `meaning_topic` sense filtering grouped by word, 15-row history pruning, plus M3 quiz helper queries) per [contracts/repository-contracts.md](contracts/repository-contracts.md) §1.2 in `app/src/main/java/com/group10/vocabulary/dictionary/DictionaryRepository.kt`
- [X] T018 [US1] (Minh) Implement Dictionary screen (direction toggle, topic chips, Recent Searches, Clear history, no-match empty state with Clear search & Switch direction, startup seed Loading/Error+Retry gate) and ViewModel in `app/src/main/java/com/group10/vocabulary/dictionary/DictionaryViewModel.kt` and `app/src/main/java/com/group10/vocabulary/dictionary/DictionaryScreen.kt`
- [X] T019 [US1] (Minh) Implement Word Detail screen (IPA, all senses with own POS/topics/examples, arrived-sense highlight, pluggable **Save to list** slot & optional Leitner badge) in `app/src/main/java/com/group10/vocabulary/dictionary/WordDetailScreen.kt`
- [X] T020 [US1] (Minh) Wire minimal Home entry (**Open Dictionary** CTA) and Dictionary/Word Detail routes in `app/src/main/java/com/group10/vocabulary/navigation/AppNavHost.kt` and verify M1 handoff checklist in [quickstart.md](quickstart.md) §3

**Checkpoint (M1 Handoff):** Debug build installs cleanly, offline F1 passes AC-F1.1–F1.4, `1.json` exported, stable IDs `1001–1005` ready for Quang (M2) and Thành (M3).

---

## Phase 4: User Story 2 — Personal Word Lists & Initial Leitner Schedule (F2 + F5 Init · M2 · **Vũ Duy Quang**)

**Goal:** Enable creating, renaming, and deleting personal word lists, saving/removing words across multiple lists with duplicate protection, and maintaining atomic initial/cleanup Leitner schedules via Room v2 (`Migration1To2`).

**Independent Test:** With `FixedClockProvider(D)`, verify AC-F2.1–F2.4 and AC-F5.1 initial save (Box 1 due `D+1`, duplicate save no-op, Unicode duplicate list rejection `Đà Nẵng`/`đà nẵng`, shared vs. exclusive word schedule handling on list delete, and Room `1→2` migration preserving M1 dictionary and history rows).

### Tests for User Story 2 (M2)
- [X] T021 [P] [US2] (Quang) Add Room instrumented tests for `Migration1To2` (preserving v1 `word`/`meaning`/`search_history` rows and IDs) using `MigrationTestHelper` in `app/src/androidTest/java/com/group10/vocabulary/lists/Migration1To2Test.kt`
- [X] T022 [P] [US2] (Quang) Add Room in-memory transaction tests for first-save Box 1 (`D+1`), duplicate save no-op, remove-from-one vs. remove-from-last schedule deletion, whole-list delete with shared+exclusive words, and re-save fresh schedule in `app/src/androidTest/java/com/group10/vocabulary/lists/WordListRepositoryTest.kt`

### Implementation for User Story 2 (M2)
- [X] T023 [US2] (Quang) Create Room v2 entities, DAOs, and `Migration1To2` implementing `data-model.md` constraints for `vocabulary_playlist.id`, `vocabulary_playlist.name`, `vocabulary_playlist.name_key`, `vocabulary_playlist.created_at`, `vocabulary_playlist.updated_at`, `vocabulary_list_item.list_id`, `vocabulary_list_item.word_id`, `vocabulary_list_item.added_at`, `space_repetition.word_id`, `space_repetition.box_number`, `space_repetition.next_review_date`, `space_repetition.last_reviewed_at`, and `space_repetition.correct_streak` in `app/src/main/java/com/group10/vocabulary/lists/ListEntities.kt`, `app/src/main/java/com/group10/vocabulary/lists/ListDao.kt`, and `app/src/main/java/com/group10/vocabulary/lists/Migration1To2.kt`
- [X] T024 [US2] (Minh) Register Room v2 entities, `ListDao`, and `Migration1To2` in `app/src/main/java/com/group10/vocabulary/data/AppDatabase.kt` and `AppContainer.kt`, bumping DB version to 2 and exporting `app/schemas/com.group10.vocabulary.data.AppDatabase/2.json`
- [X] T025 [US2] (Quang) Implement `WordListRepository` (NFC name validation, atomic `addWordToList`, `removeWordFromList`, and `deleteList` capturing affected word IDs before cascade) per [contracts/repository-contracts.md](contracts/repository-contracts.md) §2.2 in `app/src/main/java/com/group10/vocabulary/lists/WordListRepository.kt`
- [X] T026 [P] [US2] (Quang) Implement **Save to list** modal bottom sheet (check/uncheck memberships, duplicate feedback, inline **+ New list** creation) per [contracts/core-ui.md](contracts/core-ui.md) §2 in `app/src/main/java/com/group10/vocabulary/lists/SaveToListBottomSheet.kt`
- [X] T027 [P] [US2] (Quang) Implement **My Lists** screen and ViewModel (create/rename with inline duplicate error, delete confirmation dialog, empty state with **Create List** and **Open Dictionary**) in `app/src/main/java/com/group10/vocabulary/lists/MyListsViewModel.kt` and `app/src/main/java/com/group10/vocabulary/lists/MyListsScreen.kt`
- [X] T028 [US2] (Quang) Implement **List Detail** screen and ViewModel (word rows opening Word Detail without search history, remove member, disabled **Flashcards**/**Quick Quiz** buttons on empty list, quiz error banner slot) in `app/src/main/java/com/group10/vocabulary/lists/ListDetailViewModel.kt` and `app/src/main/java/com/group10/vocabulary/lists/ListDetailScreen.kt`
- [X] T029 [US2] (Quang) Connect `SaveToListBottomSheet` and Leitner badge into Word Detail slot and expose My Lists / List Detail routes for `AppNavHost.kt` in `app/src/main/java/com/group10/vocabulary/dictionary/WordDetailScreen.kt` and `app/src/main/java/com/group10/vocabulary/navigation/AppNavHost.kt`
- [X] T030 [US2] (Quang) Execute M2 handoff verification (AC-F2.1–F2.4, AC-F5.1 save, `Migration1To2Test`) per [quickstart.md](quickstart.md) §3

**Checkpoint (M2 Handoff):** Lists + initial Leitner schedules work offline, `2.json` exported, `ClockProvider` and `LeitnerEngine` ready for Thành (M3).

---

## Phase 5: User Story 3 — Flashcards & Shared Practice Engine (F3 · M3 · **Lê Nguyễn Thành**)

**Goal:** Build Room v3 (`Migration2To3`), the atomic idempotent `PracticeRepository.recordAnswer` transaction, and the shared Practice Session / Session Summary UI powering Flashcards (and ready for Quiz & Daily Review).

**Independent Test:** Start Flashcards on a 3-word and 5-word list: verify reveal-before-grade, duplicate tap idempotence, rollback on write failure, same-day schedule unchanged, early exit retaining committed results, empty-list disabled state, and Room `2→3` + `1→3` migration preserving v1/v2 data.

### Tests for User Story 3 (M3)
- [ ] T031 [P] [US3] (Thành) Add Room instrumented tests for `Migration2To3` and chained `1→3` migration preserving v1 dictionary/history and v2 lists/schedules in `app/src/androidTest/java/com/group10/vocabulary/practice/Migration2To3Test.kt`
- [ ] T032 [P] [US3] (Thành) Add Room in-memory transaction tests for `PracticeRepository.recordAnswer` (idempotent duplicate `(session_id, word_id)`, reject unknown/finished/abandoned session, single clock sample, `HALF_UP` score & `finished_at` on final answer, due vs. early Leitner update, rollback on failure) in `app/src/androidTest/java/com/group10/vocabulary/practice/PracticeRepositoryTest.kt`

### Implementation for User Story 3 (M3)
- [ ] T033 [US3] (Thành) Create Room v3 entities, DAOs, and `Migration2To3` implementing `data-model.md` constraints for `practice_session.id`, `practice_session.list_id`, `practice_session.list_name_snapshot`, `practice_session.practice_type`, `practice_session.total_questions`, `practice_session.correct_answers`, `practice_session.score`, `practice_session.started_at`, `practice_session.finished_at`, `practice_result.id`, `practice_result.session_id`, `practice_result.word_id`, `practice_result.self_assessment`, `practice_result.selected_option_text`, `practice_result.correct_option_text`, `practice_result.is_correct`, and `practice_result.answered_at` in `app/src/main/java/com/group10/vocabulary/practice/PracticeEntities.kt`, `app/src/main/java/com/group10/vocabulary/practice/PracticeDao.kt`, and `app/src/main/java/com/group10/vocabulary/practice/Migration2To3.kt`
- [ ] T034 [US3] (Minh) Register Room v3 entities, `PracticeDao`, and `Migration2To3` in `app/src/main/java/com/group10/vocabulary/data/AppDatabase.kt` and `AppContainer.kt`, bumping DB version to 3 and exporting `app/schemas/com.group10.vocabulary.data.AppDatabase/3.json`
- [ ] T035 [US3] (Thành) Implement `PracticeRepository` (`startFlashcardSession`, `startDailyReviewSession`, `recordAnswer` atomic Room transaction invoking `LeitnerEngine`, `abandonSession`) per [contracts/repository-contracts.md](contracts/repository-contracts.md) §3.2 in `app/src/main/java/com/group10/vocabulary/practice/PracticeRepository.kt`
- [X] T036 [US3] (Thành) Implement shared `PracticeSessionViewModel` (in-memory active snapshot, commit-before-advance, failed-commit Retry state, duplicate-tap guard, Exit confirmation) in `app/src/main/java/com/group10/vocabulary/practice/PracticeSessionViewModel.kt`
- [X] T037 [P] [US3] (Thành) Implement Flashcard card UI (front headword + IPA, tap to reveal primary Vietnamese meaning/POS/example, **Remembered**/**Forgot** enabled only post-reveal, `Card X of N`) in `app/src/main/java/com/group10/vocabulary/practice/FlashcardContent.kt`
- [X] T038 [P] [US3] (Thành) Implement shared `PracticeSessionScreen` container and `SessionSummaryContent` (`X / N remembered`, **Practice again**, **Back to list**, confirm Exit dialog) in `app/src/main/java/com/group10/vocabulary/practice/PracticeSessionScreen.kt`
- [ ] T039 [US3] (Thành) Wire **Flashcards** launch button from List Detail into `practice/FLASHCARD?listId={listId}` route in `app/src/main/java/com/group10/vocabulary/lists/ListDetailScreen.kt` and `app/src/main/java/com/group10/vocabulary/navigation/AppNavHost.kt`

**Checkpoint:** Flashcards (AC-F3.1–F3.3), Room v3, and `PracticeRepository.recordAnswer` pass unit and instrumented tests.

---

## Phase 6: User Story 4 — Quick Quizzes (F4 · M3 · **Lê Nguyễn Thành**)

**Goal:** Deliver offline multiple-choice Quick Quizzes (up to 10 randomized questions) with 3-tier distractor selection, equivalent-gloss filtering, small-list fallback, immediate text+color feedback, and completion on final committed answer.

**Independent Test:** Run Quick Quiz on separate 5-word (`1001–1005`), 1-word, 3-meaning-dictionary, and insufficient-meaning fixtures: verify AC-F4.1–F4.4 (4 unique choices, excluded secondary & `equivalentGlossesVi`, 1-word list drawing from bundled dictionary yielding `1 / 1 (100%)`, `<2` choices staying on List Detail with no session created, and final-feedback completion before **See Results**).

### Tests for User Story 4 (M3)
- [X] T040 [P] [US4] (Thành) Add JUnit tests for `QuizGenerator` with seeded `Random` covering 3-tier distractor priority (list → shared primary topic → bundled dictionary), exclusion of secondary meanings & `equivalentGlossesVi`, duplicate normalized option removal, 1-word list fallback, 2–3 option degradation, and `<2` choice abort in `app/src/test/java/com/group10/vocabulary/practice/QuizGeneratorTest.kt`

### Implementation for User Story 4 (M3)
- [X] T041 [US4] (Thành) Implement `QuizGenerator` using `DictionaryRepository` primary/equivalent gloss queries and `QuizOptionNormalizer` per [contracts/repository-contracts.md](contracts/repository-contracts.md) §3.1 in `app/src/main/java/com/group10/vocabulary/practice/QuizGenerator.kt`
- [ ] T042 [US4] (Thành) Add `startQuizSession(listId, random)` to `PracticeRepository` validating all chosen targets before creating `practice_session` (persisting `list_name_snapshot`) in `app/src/main/java/com/group10/vocabulary/practice/PracticeRepository.kt`
- [X] T043 [US4] (Thành) Implement Quiz question & feedback UI (headword + IPA, 2–4 shuffled option buttons, commit-before-feedback, text + color correctness indicator highlighting correct Vietnamese meaning, locked choices, **Next** / **See Results**, and Quiz summary `listName — X / N (Y%)`) in `app/src/main/java/com/group10/vocabulary/practice/QuizContent.kt`
- [X] T044 [US4] (Thành) Integrate Quiz mode into `PracticeSessionViewModel` and `PracticeSessionScreen` in `app/src/main/java/com/group10/vocabulary/practice/PracticeSessionViewModel.kt` and `app/src/main/java/com/group10/vocabulary/practice/PracticeSessionScreen.kt`
- [ ] T045 [US4] (Thành) Wire **Quick Quiz** button on List Detail with pre-launch validation displaying **Not enough distinct meanings to start this quiz** without navigation when aborted in `app/src/main/java/com/group10/vocabulary/lists/ListDetailViewModel.kt` and `app/src/main/java/com/group10/vocabulary/lists/ListDetailScreen.kt`
- [ ] T046 [US4] (Thành) Execute M3 handoff verification (AC-F3.1–F3.3, AC-F4.1–F4.4, `Migration2To3Test`, `PracticeRepositoryTest`) per [quickstart.md](quickstart.md) §3

**Checkpoint (M3 Handoff):** Flashcards and Quick Quizzes work end-to-end offline with `3.json` exported and migrations `1→2→3` green.

---

## Phase 7: User Story 5 — Daily Review with Leitner & Demo Clock (F5 · M4 · **Vũ Duy Quang**, wiring with Thành)

**Goal:** Deliver the Review Today queue ordered by `(next_review_date, box_number, word_id)`, Box 1–3 counts, Daily Review practice integration, local day rollover rebinding, and Debug-only Demo Clock (`+1 day`, `+7 days`, `Reset clock`).

**Independent Test:** From a fresh Box 1 fixture on `D` at offset `0`, advance **Demo Clock → +1 day**, verify `itinerary` appears once even when saved in 2 lists, grade **Remembered** → Box 2 due `D+4`, verify Box 3 cap and **Forgot** → Box 1 reset (AC-F5.1–F5.4), and verify Release build hides Demo Clock.

### Tests for User Story 5 (M4)
- [X] T047 [P] [US5] (Quang) Add JUnit tests for `DebugOffsetClockProvider` (DataStore offset loading before read, `+1`/`+7`/`Reset clock` preserving Room rows, DST-safe `ZonedDateTime.plusDays`, day boundary `[startOfDay, nextDayStart)`) in `app/src/test/java/com/group10/vocabulary/time/DebugOffsetClockProviderTest.kt`
- [X] T048 [P] [US5] (Quang) Add Room instrumented tests for due queue ordering (`next_review_date ASC, box_number ASC, word_id ASC`), multi-list deduplication, overdue inclusion, Box 1/2/3 counts, and earliest upcoming review date in `app/src/androidTest/java/com/group10/vocabulary/review/ReviewRepositoryTest.kt`

### Implementation for User Story 5 (M4)
- [X] T049 [US5] (Quang) Implement `DebugOffsetClockProvider` backed by `UserPreferencesStore` (`demo_day_offset`) and day-rollover / foreground / timezone rebind signal (`observeDayKey()`) in `app/src/main/java/com/group10/vocabulary/time/DebugOffsetClockProvider.kt` and `app/src/main/java/com/group10/vocabulary/time/DayRolloverObserver.kt`
- [X] T050 [US5] (Quang) Implement `ReviewRepository` (`observeDueSummary()` rebinding on `observeDayKey()`, `snapshotDueWordIds()`) per [contracts/repository-contracts.md](contracts/repository-contracts.md) §2.3 in `app/src/main/java/com/group10/vocabulary/review/ReviewRepository.kt`
- [X] T051 [US5] (Quang) Implement **Review Today** screen and ViewModel (total due count, Box 1/2/3 breakdown, ordered due preview opening Word Detail without search history, **Start Daily Review**, empty states for 0 saved words vs **All caught up for today!** + next due date) in `app/src/main/java/com/group10/vocabulary/review/ReviewTodayViewModel.kt` and `app/src/main/java/com/group10/vocabulary/review/ReviewTodayScreen.kt`
- [X] T052 [P] [US5] (Quang) Implement Debug-only **Demo Clock** dialog & banner (**+1 day**, **+7 days**, **Reset clock**, gated strictly by `BuildConfig.DEBUG`) per [contracts/core-ui.md](contracts/core-ui.md) §2 in `app/src/main/java/com/group10/vocabulary/review/DemoClockDialog.kt`
- [ ] T053 [US5] (Thành) Wire **Start Daily Review** from `ReviewTodayScreen` into shared `PracticeSessionScreen` (`DAILY_REVIEW` mode, returning to `review` on completion or confirmed exit) in `app/src/main/java/com/group10/vocabulary/practice/PracticeSessionViewModel.kt` and `app/src/main/java/com/group10/vocabulary/navigation/AppNavHost.kt`

**Checkpoint:** Daily Review (AC-F5.1–F5.4) and Debug Demo Clock operate smoothly across date changes and foreground returns.

---

## Phase 8: User Story 6 — Progress Dashboard & Offline Persistence (F6 · M4 · **Lê Nguyễn Thành**, nav wiring by Minh)

**Goal:** Deliver the complete Home/Progress dashboard driven by reactive Room queries rebinding on `ClockProvider.observeDayKey()` and verify full offline persistence across Force Stop and mid-session interruption.

**Independent Test:** Verify AC-F6.1–F6.4 in Airplane Mode (distinct words reviewed across two modes, completed quiz score retaining `list_name_snapshot` after list rename & delete, Force Stop mid-quiz after 2/5 answers hiding partial session while keeping 2 results, and Force Stop on final 5/5 feedback retaining completed score).

### Tests for User Story 6 (M4)
- [ ] T054 [P] [US6] (Thành) Add Room instrumented tests for `ProgressRepository` (distinct `word_id` today vs attempts, all-time distinct reviewed, top-5 completed quiz ordering `finished_at DESC, id DESC`, snapshot survival after list rename/delete, exclusion of `finished_at IS NULL` abandoned quizzes, and day rollover rebind) in `app/src/androidTest/java/com/group10/vocabulary/progress/ProgressRepositoryTest.kt`

### Implementation for User Story 6 (M4)
- [ ] T055 [US6] (Thành) Implement `ProgressRepository` (reactive `observeHomeProgress()` combining `ClockProvider.observeDayKey()`, due count, distinct reviewed today, optional today attempts & total reviewed, and top-5 completed quizzes) per [contracts/repository-contracts.md](contracts/repository-contracts.md) §3.3 in `app/src/main/java/com/group10/vocabulary/progress/ProgressRepository.kt`
- [ ] T056 [US6] (Thành) Implement complete **Home (Progress)** screen and ViewModel (Words due today + **Review now**, Words reviewed today + optional counters, Recent quiz scores with empty state, quick Dictionary CTA, and `BuildConfig.DEBUG` **Demo Clock** entry point) in `app/src/main/java/com/group10/vocabulary/progress/HomeViewModel.kt` and `app/src/main/java/com/group10/vocabulary/progress/HomeScreen.kt`
- [ ] T057 [US6] (Minh) Finalize 4-tab `AppNavHost.kt` integration connecting Home (F6), Dictionary (F1), My Lists (F2), Review Today (F5), and Practice Session (F3–F5), ensuring process relaunch opens Home without restoring abandoned sessions in `app/src/main/java/com/group10/vocabulary/navigation/AppNavHost.kt` and `app/src/main/java/com/group10/vocabulary/MainActivity.kt`
- [ ] T058 [US6] (Thành) Add end-to-end instrumented persistence test covering mid-session 2/5 abandonment vs. 5/5 final-feedback completion in `app/src/androidTest/java/com/group10/vocabulary/integration/PersistenceAndInterruptionTest.kt`
- [ ] T059 [US6] (Thành) Execute M4 handoff verification (AC-F5.1–F5.4 with Quang, AC-F6.1–F6.4 with 5-question interruption fixture, offline Force Stop/relaunch) per [quickstart.md](quickstart.md) §3

**Checkpoint (M4 Handoff):** All six core features F1–F6 are integrated, reactive, and verified offline.

---

## Phase 9: Polish, Full Verification & Classroom Demo (M5 · **Lê Nguyễn Thành điều phối cùng Minh & Quang**)

**Purpose:** Run cross-owner quality audits, full automated suites, Release APK verification, and timed 3–5 minute offline classroom demo rehearsal.

- [ ] T060 [P] (Minh) Run clean build (`./gradlew clean :app:assembleDebug`), audit `dictionary_seed.json` so all 60–80 words pass F4 distractor count checks, and verify F1 offline in Airplane Mode with Wi-Fi off
- [ ] T061 [P] (Quang) Verify all Room migration tests (`1→2`, `2→3`, `1→3`), whole-list shared/exclusive deletion, midnight/timezone rollover, and **Demo Clock** reset behavior on API 35 emulator
- [ ] T062 [P] (Thành) Verify F3/F4/F6 edge cases (duplicate tap, quiz `<2` guard, 2/5 interruption vs 5/5 final-feedback Force Stop) and audit UI empty states across all 7 screens per [contracts/core-ui.md](contracts/core-ui.md) §3
- [ ] T063 (Thành) Run full automated verification commands (`./gradlew :app:assembleDebug :app:testDebugUnitTest` and `./gradlew :app:connectedDebugAndroidTest`) on API 35 emulator and record pass/coverage evidence
- [ ] T064 (Minh) Build `:app:assembleRelease`, install locally signed Release APK (keeping keystore outside repository), and verify Home uses real device date with no **Demo Clock** control and separate storage from `.debug`
- [ ] T065 (Quang) Reset Debug app data (`adb shell pm clear com.group10.vocabulary.debug`), verify offset `0` and Travel fixture (`1001–1005`), and co-rehearse the F2/F5 portions of the demo script
- [ ] T066 (Thành) Coordinate full 3–5 minute offline classroom demo rehearsal (Airplane Mode on, Wi-Fi off) per [quickstart.md](quickstart.md) §4 and log final evidence (device API, build variant, fixtures, starting date, timing, and pass results)

---

## Dependencies & Execution Order

### Phase Dependencies
- **Phase 1 (Setup — Minh):** No prerequisites; starts immediately.
- **Phase 2 (Foundational):** `T005`–`T006` depend on Phase 1; `T007`–`T010` (Quang & Thành pure-Kotlin domain + unit tests) can execute **in parallel with Phase 1/3** once Gradle compiles or as standalone JVM packages.
- **Phase 3 (US1 / M1 — Minh):** Depends on Phase 1 + `T005`–`T006`. Delivers standalone **MVP** (offline bilingual dictionary).
- **Phase 4 (US2 / M2 — Quang):** Depends on Phase 3 (`1.json`, `word` table, Word Detail slot) + `T007`–`T009`.
- **Phase 5 & 6 (US3 & US4 / M3 — Thành):** Depend on Phase 4 (`2.json`, `ClockProvider`, `LeitnerEngine`, `WordListRepository`, List Detail buttons) + `T010`.
- **Phase 7 & 8 (US5 & US6 / M4 — Quang & Thành, Minh nav):** Depend on Phase 5–6 (`3.json`, `PracticeRepository`, shared Practice Session). Quang (`T047`–`T052`) and Thành (`T054`–`T056`) run **in parallel**, then converge at `T053` & `T057`.
- **Phase 9 (Polish & Demo / M5 — All 3, Thành coordinates):** Depends on Phases 3–8 complete.

### Parallel Team Execution Examples

```text
# Sprint 1 (While Minh executes M1: T001–T020):
- Minh  : T001 -> T002 -> T003/T004/T005/T006 -> T011–T020 (M1 MVP)
- Quang : T007 (ClockProvider), T008 (ListNameNormalizer), T009 (LeitnerEngine)
- Thành : T010 (QuizOptionNormalizer + ScoreCalculator), draft QuizGeneratorTest (T040)

# Sprint 2 (After M1 merges):
- Quang : T021–T030 (M2 Lists, Room v2, Save sheet)
- Thành : T037–T038 (FlashcardContent, PracticeSessionScreen UI shells against contract interfaces)
- Minh  : T024 (gatekeeper merge AppDatabase v2 + 2.json)

# Sprint 3 (After M2 merges):
- Thành : T031–T046 (M3 Room v3, recordAnswer, Flashcards & Quick Quiz)
- Quang : T047–T052 (M4 Review Today, DebugOffsetClockProvider, DemoClockDialog)
- Minh  : T034 (gatekeeper merge AppDatabase v3 + 3.json)

# Sprint 4 (M4 Convergence & M5 Rehearsal):
- Thành : T053–T056, T058–T059 (Daily Review wiring, Home Progress F6, interruption tests)
- Minh  : T057 (final 4-tab AppNavHost), T060, T064 (clean build + Release APK check)
- All 3 : T061–T066 (M5 full verification & 3–5 min offline classroom demo)
```

### Implementation Strategy
1. **MVP First (End of Phase 3 / M1):** Validated offline bilingual dictionary (`F1`) installable on API 35.
2. **Incremental Milestones (`M1 → M2 → M3 → M4 → M5`):** Each milestone ends with a working, tested Debug build on device/emulator plus exported Room schemas (`1.json → 2.json → 3.json`).
3. **Zero Merge Collisions:** Only **Nguyễn Phúc Minh** commits edits to `AppDatabase.kt`, `AppContainer.kt`, `AppNavHost.kt`, and `gradle/libs.versions.toml` during milestone merges; Quang and Thành own independent packages and contracts.


---

## Phase 10: Convergence

- [ ] T067 (Quang + Minh) Integrate and complete F2 Personal Word Lists (`vocabulary_playlist`, `vocabulary_list_item`, `space_repetition`, `Migration1To2`, `2.json`, `WordListRepository`, `SaveToListBottomSheet`, `MyListsScreen`, `ListDetailScreen`, and tests `T008`, `T021–T030`) on `main` per `F2 / AC-F2.1–AC-F2.4` (`missing`)
- [ ] T068 (Thành + Minh) Integrate and complete F3 Flashcards (`PracticeEntities`, `PracticeDao`, `Migration2To3`, `3.json`, `PracticeRepository.recordAnswer`, shared `PracticeSessionScreen`, and tests `T031–T039`) on `main` per `F3 / AC-F3.1–AC-F3.3` (`missing`)
- [ ] T069 (Thành) Integrate and complete F4 Quick Quizzes (`QuizOptionNormalizer`, `QuizGenerator`, `startQuizSession`, `QuizContent`, List Detail `<2` guard, and tests `T010`, `T040–T046`) on `main` per `F4 / AC-F4.1–AC-F4.4` (`missing`)
- [ ] T070 (Quang + Thành) Integrate and complete F5 Daily Review with Leitner & Demo Clock (`ClockProvider`, `LeitnerEngine`, `DebugOffsetClockProvider`, `DayRolloverObserver`, `ReviewRepository`, `ReviewTodayScreen`, `DemoClockDialog`, `DAILY_REVIEW` wiring, and tests `T007`, `T009`, `T047–T053`) on `main` per `F5 / AC-F5.1–AC-F5.4` (`missing`)
- [ ] T071 (Thành + Minh + Quang) Integrate and complete F6 Progress Dashboard, offline Force Stop persistence, Release check, and 3–5 min offline demo (`ProgressRepository`, full `HomeScreen` replacing M1 stub, final 4-tab `AppNavHost`, and `T054–T066`) on `main` per `F6 / AC-F6.1–AC-F6.4 & spec.md §6.3–6.4` (`missing`)
- [ ] T072 (Minh + Quang) Wire `ClockProvider.snapshot().epochMillis` into `DictionaryRepository` in `app/src/main/java/com/group10/vocabulary/data/AppContainer.kt` once `ClockProvider` merges to `main`, replacing default `System::currentTimeMillis` per `contracts/repository-contracts.md §1.2 & spec.md §5.2` (`partial`)
- [ ] T073 (Minh + Thành) Add `ipa: String` to `QuizWordSeed` in `app/src/main/java/com/group10/vocabulary/dictionary/DictionaryModels.kt` and `DictionaryRepository.kt` to avoid N+1 `getWordDetail` queries in `QuizGenerator`, and consolidate duplicate option-key logic between `dictionary/QuizOptionKey.kt` and `practice/QuizOptionNormalizer.kt` per `plan.md §3 & F4` (`partial`)
