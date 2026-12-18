# IT4785E Mobile Programming — Presentation Deck & Live Demo Script

- **Course:** IT4785E – Mobile Programming (HUST, English-taught)
- **Project:** English–Vietnamese Vocabulary Learning App (Offline-First Kotlin Android)
- **Team:** Group 10 — Nguyễn Phúc Minh (M1), Vũ Duy Quang (M2), Lê Nguyễn Thành (M3)
- **Target Duration:** 10–12 minutes (7 min slides + 4 min live demo + Q&A)

---

## Pre-Presentation Checklist (Do 5 Minutes Before Going On Stage)

1. Open emulator `QuestionHouse_API_36` and verify the Neo-Brutalist Mint Pastel UI APK is installed.
2. Reset app state so the demo starts clean like a first-time learner:
   ```powershell
   cd C:\Users\LENOVO\Projects\vocabulary-app
   & "$env:ANDROID_HOME\platform-tools\adb.exe" shell pm clear com.group10.vocabulary.debug
   & "$env:ANDROID_HOME\platform-tools\adb.exe" shell am start -n com.group10.vocabulary.debug/com.group10.vocabulary.MainActivity
   ```
3. Verify the Home screen shows `0 due · 0 reviewed` and the blue **Demo Clock** banner is visible.
4. Close distracting notifications and place PowerPoint + Emulator side by side (or Alt+Tab cleanly).

---

## Slide-by-Slide Content & Speaking Script

### Slide 1 — Title & Team Overview (0:45)

**On Slide:**
- **Title:** English–Vietnamese Vocabulary Learning App
- **Subtitle:** Offline-First Android Application with Leitner Spaced Repetition
- **Course:** IT4785E – Mobile Programming | HUST
- **Team (Group 10):**
  - **Nguyễn Phúc Minh (M1):** Core Setup, Bilingual Dictionary (F1), Navigation Shell & Integration
  - **Vũ Duy Quang (M2):** Personal Word Lists (F2), Room v2 Migration, Daily Review Queue & Demo Clock (F5), M5 Verification & Neo-Brutalist UI System
  - **Lê Nguyễn Thành (M3):** Flashcards & Quick Quiz Engine (F3, F4), Atomic Leitner Transitions & Home Progress Metrics (F6)

**Speaker Script (English):**
> "Good morning/afternoon everyone. Today our team presents our Android project for IT4785E: an offline-first English–Vietnamese Vocabulary Learning App built in Kotlin. Our three-member team divided the project into vertical milestones on GitHub with feature branches and pull requests so every module could be built and tested independently."

*(Gợi ý phân vai: 1 người giới thiệu tổng quan + kiến trúc, hoặc chia đúng theo M1 / M2 / M3 — mỗi người nói 2–3 phút rồi 1 người chạy live demo.)*

---

### Slide 2 — Problem Statement & Scope (0:45)

**On Slide:**
- **Problem:** Students look up words and forget them quickly without structured active recall and spaced review.
- **Core Learning Loop (100% Offline):**
  `Lookup (EN↔VI)` → `Save to Lists` → `Practice (Flashcards / Quiz)` → `Daily Leitner Review` → `Track Progress`
- **From Database Lab (Web) to Android Mobile:**
  - Original web design: 17-table PostgreSQL schema, user/admin accounts, subscriptions, server backend.
  - Mobile simplification: **Single local learner profile**, **11-table Room SQLite database**, **60 bundled bilingual words across 6 topics** (`dictionary_seed.json`) — zero network dependency during class demo.

**Speaker Script (English):**
> "This app adapts our earlier Database Lab web design into a practical offline-first mobile workflow. Instead of requiring accounts or a remote server, the Android app uses a single local learner profile and a bundled 60-word bilingual dictionary across 6 topics so students can look up, practice, and review words anywhere without Internet access."

---

### Slide 3 — Core Functional Requirements (F1–F6) (1:00)

**On Slide:**
| ID | Feature | Key Capabilities |
|---|---|---|
| **F1** | Bilingual Dictionary | Bidirectional search (`EN → VI`, `VI → EN` with accent-insensitive matching), 6 topics, recent search history |
| **F2** | Personal Word Lists | Create/rename/delete lists, many-to-many word membership, duplicate prevention |
| **F3** | Flashcards | Front (English) → tap to reveal Vietnamese meaning + example → *Remembered* / *Forgot* |
| **F4** | Quick Quizzes | 4-option multiple choice, automatic non-duplicate distractors, handles 1–2 word lists gracefully |
| **F5** | Daily Leitner Review | 3 boxes (1, 3, 7 days), one shared schedule per word across lists, overdue queue |
| **F6** | Progress & Persistence | Due today, reviewed today, today's attempts, recent quiz scores, full offline persistence |

**Speaker Script (English):**
> "The application delivers six core features. Learners can search bidirectionally—even typing Vietnamese without diacritics—organize words into multiple custom lists, practice with flashcards or multiple-choice quizzes, review due words with a 3-box Leitner system, and track daily progress persistently across app restarts."

---

### Slide 4 — Android Architecture & Course Alignment (1:15)

**On Slide:**
- **Architecture:** Single-Activity + **MVVM + Unidirectional Data Flow (UDF)**
  ```
  Jetpack Compose UI (Screens & Neo-Brutalist Theme)
         │  UI Events             ▲  StateFlow (collectAsStateWithLifecycle)
         ▼                        │
  ViewModels (Lifecycle-aware)
         │  suspend / Flow
         ▼
  Repositories (Dictionary, Lists, Practice, Review, Progress)
         │
         ▼
  Room Database v3 (11 Entities, 5 DAOs)  +  DataStore Preferences
  ```
- **Alignment with IT4785E Chapters:**
  - **Ch. 1–4:** 100% Kotlin, Gradle Kotlin DSL, GitHub PR workflow.
  - **Ch. 5–7:** Jetpack Compose + Navigation Compose, Lifecycle-aware collection, custom `BackHandler`.
  - **Ch. 8–10:** MVVM `ViewModel` + `StateFlow`, **Room + Coroutines + Flow + DB Testing**, multi-type `LazyColumn` feeds.

**Speaker Script (English):**
> "Architecturally, we follow Android's recommended MVVM pattern with Unidirectional Data Flow. Screens are written in Jetpack Compose and observe `StateFlow` using lifecycle-aware collectors. Business logic and asynchronous I/O run on Kotlin Coroutines inside repositories backed by Room and DataStore. Using Compose, `StateFlow`, and `LazyColumn` represents modern Android equivalents of XML layouts, `LiveData`, and `RecyclerView` while preserving every core lifecycle and architecture principle from Chapters 5 through 10."

---

### Slide 5 — Local Data Model & Atomic Consistency (1:15)

**On Slide:**
- **Room Database (`AppDatabase`, Version 3, `exportSchema = true`) — 11 Entities, 5 DAOs:**
  - **Dictionary (6 tables):** `words`, `meanings`, `examples`, `topics`, `meaning_topics`, `search_history`
  - **Personal Lists & Leitner (3 tables):** `vocabulary_playlists`, `vocabulary_list_items`, `space_repetition`
  - **Practice & Progress (2 tables):** `practice_sessions`, `practice_results`
- **Key Engineering Decisions:**
  - **Schema Migrations:** Incremental Room migrations `1→2`, `2→3`, and `1→3` verified with `MigrationTestHelper`.
  - **Atomic Transactions (`@Transaction`):** Recording a Flashcard/Quiz/Review answer writes `practice_results` and updates `space_repetition` atomically—closing the app mid-session never corrupts progress.
  - **One Schedule Per Word:** Deleting a word from one list keeps its Leitner schedule if it remains in another list; deleting it from its final list removes the schedule cleanly.

**Speaker Script (English):**
> "Our persistence layer is the core engineering highlight of the app. We use Room version 3 with 11 normalized entities, exported JSON schemas, and tested migrations across versions 1, 2, and 3. Whenever a learner answers a flashcard or quiz item, recording the attempt and updating the Leitner box happen inside a single database transaction, guaranteeing consistency even if the app is killed mid-session."

---

### Slide 6 — Leitner Spaced Repetition & Offline Demo Clock (1:00)

**On Slide:**
- **3-Box Leitner Transition Rules:**
  | Current State | On *Remembered* / Correct | On *Forgot* / Wrong |
  |---|---|---|
  | Newly saved word | Starts in **Box 1**, due **today + 1 day** | — |
  | **Box 1** | → **Box 2** (next due: `+3 days`) | → **Box 1** (next due: `+1 day`) |
  | **Box 2** | → **Box 3** (next due: `+7 days`) | → **Box 1** (next due: `+1 day`) |
  | **Box 3** | → **Box 3** capped (next due: `+7 days`) | → **Box 1** (next due: `+1 day`) |
- **Worked Example (`itinerary`):**
  - Day 0: Saved → Box 1, due Day 1
  - Day 1: Remembered → Box 2, due Day 4 (`+3d`)
  - Day 4: Forgotten → back to Box 1, due Day 5 (`+1d`)
- **Testable Offline Time (`ClockProvider`):**
  - Debug builds inject `DebugOffsetClockProvider` (**Demo Clock**: `+1 day`, `+7 days`, `Reset`) so due queues can be demonstrated in class in seconds.
  - Release builds strip the Demo Clock UI via `BuildConfig.DEBUG`.

**Speaker Script (English):**
> "To test spaced repetition in a 5-minute classroom demo without waiting a real calendar day, we abstracted time behind a `ClockProvider` interface. In debug builds, the Demo Clock banner lets us advance the simulated day by +1 or +7 days and immediately trigger due and overdue reviews, while release builds automatically hide it using `BuildConfig.DEBUG`."

---

### Slide 7 — UI Design System: Neo-Brutalist Mint Pastel (0:45)

**On Slide:**
- **Design Goal:** High legibility, energetic student-friendly visual hierarchy, consistent across all 12+ screens.
- **Visual Tokens (`Theme.kt` & `BrutalComponents.kt`):**
  - Pastel Mint canvas (`#C3F7E4`), high-contrast ink (`#111111`), `2dp` solid borders, sharp `3–4dp` hard-offset shadows.
  - Alternating pastel cards (Cream, Blush, Sky, Mint) for instant visual separation in long lists.
  - Coral Orange (`#FF6B35`) primary actions, Indigo (`#5A4FF3`) secondary actions, floating pill bottom navigation bar.
- **Screenshot Collage:** Insert 3–4 screenshots (`Home`, `Dictionary` with `Travel` cards, `Word Detail`, `Practice`).

**Speaker Script (English):**
> "For the user interface, we built a reusable Neo-Brutalist Mint Pastel design system in Compose—centralizing colors, typography, hard-offset shadows, bordered cards, chips, and our floating pill navigation bar inside `Theme.kt` and `BrutalComponents.kt`. This keeps every screen visually cohesive while keeping UI code clean and maintainable."

---

### Slide 8 — Live Demo Plan (Transition to Emulator — 3:30–4:00)

**On Slide:**
- **Live Walkthrough using `"itinerary"`:**
  1. Bilingual Search (`EN → VI` & accent-insensitive `VI → EN`) + Topic Filter
  2. Save to Personal List (`Travel`) + Duplicate Check
  3. Practice: Flashcards & Quick Quiz
  4. Home Progress + Demo Clock (`+1 day`) → Daily Review Queue
  5. Force-Close & Reopen → Offline Persistence Proof

*(Switch window to Android Emulator and execute the Runbook below!)*

---

### Slide 9 — Automated Verification & Quality Assurance (0:45)

**On Slide:**
- **113 Automated Tests — 100% Passing:**
  - **63/63 JVM Unit Tests** (`:app:testDebugUnitTest`): Leitner state machine, Vietnamese accent normalization, quiz distractor filtering, clock/timezone rollover.
  - **50/50 Android Instrumentation Tests** (`:app:connectedDebugAndroidTest` on API 36):
    - Room schema migrations (`1→2`, `2→3`, `1→3`)
    - End-to-end UI journeys (Dictionary, Lists, Flashcards, Quiz, Daily Review, Home)
    - Failure recovery (DB write failures, corrupt seed retry, rapid navigation guards)
- **Build Health:** `:app:assembleDebug` ✅ | `:app:compileReleaseKotlin` ✅

**Speaker Script (English):**
> "To make sure the app is reliable beyond manual testing, we wrote 113 automated tests—63 JVM unit tests covering domain rules and 50 Android instrumentation tests verifying Room migrations, full user journeys, and error recovery on an API 36 emulator. Both debug and release builds compile cleanly with zero test failures."

---

### Slide 10 — Limitations, Future Work & Q&A (0:45)

**On Slide:**
- **Current Scope Boundaries:**
  - Offline-only single local profile (no backend / Chapter 11 network sync yet).
- **Future Roadmap:**
  - **Daily Reminder Notification:** `WorkManager` + local notification when words are due.
  - **Cloud Sync & Community Error Reporting:** Retrofit REST API + repository sync layer.
  - **Audio Pronunciation:** Android Text-to-Speech (TTS) on Word Detail & Flashcards.
  - **Cross-Platform (CLO3):** Sharing domain & Leitner logic via Kotlin Multiplatform (KMP).
- **Thank You! Questions?**

**Speaker Script (English):**
> "Because the course scope focused on a rock-solid offline learning loop, network sync and reminders remain future extensions. Thanks to our clean repository abstraction, adding WorkManager notifications, Text-to-Speech pronunciation, or a Retrofit backend requires minimal changes to the UI layer. Thank you for listening—we are happy to take your questions."

---

## Live Demo Click-by-Click Runbook (3–4 Minutes)

Follow this exact sequence on the emulator (already cleared with `pm clear` before presenting):

| Step | Feature | Exact Action on Emulator | What to Point Out to the Lecturer |
|---|---|---|---|
| **1** | **F1 – Dictionary (EN→VI)** | Tap **Open Dictionary** on Home → type `itiner` in **Search words** | Instant prefix match returns **`itinerary`** (`/aɪˈtɪn.ər.ər.i/`, *lịch trình chuyến đi*) completely offline. |
| **2** | **F1 – Dictionary (VI→EN + No Accents)** | Tap **`VI → EN`** chip → type `lich trinh` (no Vietnamese accents) | Accent-insensitive Vietnamese normalization still finds **`itinerary`**. |
| **3** | **F1 – Topic Browse & Detail** | Clear search → switch to **`EN → VI`** → tap **`Travel`** chip → tap **`itinerary`** | Alternating pastel cards with IPA badges; Word Detail shows IPA, meaning, topic, and bilingual example sentence. |
| **4** | **F2 – Personal Lists** | Tap **Save to list** → type `Travel` → tap **Create & Save** → tap **Done** | Creates list and saves word in one sheet. Also tap **Save to list** again briefly to show it's already checked (prevents duplicates). |
| **5** | **F2 – Add 2 Companion Words** | Press Back → tap **`accommodation`** → **Save to list** → check `Travel` → Done; repeat for **`boarding pass`** | Gives `Travel` 3 words so Flashcards & Quiz demonstrate multiple items. |
| **6** | **F3 – Flashcards** | Tap **My Lists** tab → open **`Travel`** → tap **Flashcards** → tap card to flip → tap **Remembered** (repeat or finish) | Card shows English front, reveals Vietnamese meaning + example on tap; records attempt atomically. |
| **7** | **F4 – Quick Quiz** | Back in **`Travel`** → tap **Quick Quiz** → answer all 3 questions → show final score screen | Immediate green/red feedback after each question; distractors never share the same meaning; shows final score. |
| **8** | **F5 & F6 – Home + Demo Clock** | Tap **Home** tab → point out **Words reviewed today**, **Today's attempts**, and **`Travel — X/3`** under Recent quiz scores → tap **Demo Clock** → tap **`+1 day`** → close dialog | `Words due today` immediately updates without changing system time! |
| **9** | **F5 – Review Today** | Tap **Review now** (or **Review Today** tab) → show Box 1/2/3 summary and due queue → tap **Start Daily Review** → mark one **Remembered** and one **Forgot** | Remembered word advances a Leitner box; forgotten word resets to Box 1. |
| **10** | **F6 – Offline Persistence** | Open Android Recents → swipe away the app → reopen **Vocabulary App** from launcher | Lists, search history, quiz scores, and updated Leitner due counts all persist cleanly from Room. |

---

## Q&A Cheat Sheet (Likely IT4785E Lecturer Questions)

1. **Q: The syllabus teaches XML layouts, Fragments, `LiveData`, and `RecyclerView`. Why did you use Jetpack Compose, `StateFlow`, and `LazyColumn`?**
   - **EN:** "They are Google's current recommended Android equivalents of the same architectural concepts: Compose replaces XML layouts, Single-Activity + Navigation Compose replaces Fragments, `StateFlow` with `collectAsStateWithLifecycle()` replaces `LiveData`, and `LazyColumn` replaces `RecyclerView`. All core course outcomes—MVVM, lifecycle safety, backstack handling, Room, and Coroutines—remain central to our implementation."
   - **VI (ý chính):** Công nghệ chuẩn Modern Android mới nhất của Google thay thế trực tiếp XML/Fragment/LiveData/RecyclerView nhưng giữ nguyên 100% nguyên lý MVVM, lifecycle, backstack, Room và Coroutines của môn học.

2. **Q: Why didn't you include Internet / REST API calls (Chapter 11)?**
   - **EN:** "Our specification prioritized an offline-first experience so learners can study anywhere and our classroom demo never depends on Wi-Fi. Because our data access is isolated behind repository interfaces, adding Retrofit for online dictionary updates or cloud sync is a clean drop-in extension."
   - **VI (ý chính):** Thiết kế có chủ đích theo hướng Offline-First; nhờ tách tầng Repository nên cắm thêm Retrofit/API sau này không ảnh hưởng tầng UI hay ViewModel.

3. **Q: What happens if a word is in two lists (`Travel` and `Exam Vocabulary`) and the user removes it from `Travel`?**
   - **EN:** "We store one Leitner schedule per word in `space_repetition`, independent of list membership. Removing a word from `Travel` keeps its schedule intact because it still belongs to `Exam Vocabulary`. Only when it is removed from its final list do we delete its schedule."

4. **Q: What happens if the user closes the app halfway through a Flashcard or Quiz session?**
   - **EN:** "Every individual answer is persisted immediately inside a Room `@Transaction` along with its Leitner box update, so answered items are never lost. However, an abandoned quiz is marked incomplete and does not appear in Home's 'Recent completed quiz scores'."

5. **Q: How does `VI → EN` search work when the user types without Vietnamese diacritics (e.g., `lich trinh`)?**
   - **EN:** "We normalize both stored Vietnamese glosses and user queries by stripping diacritics (including mapping `đ/Đ` to `d`) and lowercasing into indexed normalized columns in Room, enabling fast accent-insensitive offline lookup."

6. **Q: What if a personal list only has 1 or 2 words when starting a Quick Quiz?**
   - **EN:** "The quiz generator pulls up to 3 distinct distractor meanings from the rest of the bundled 60-word dictionary—excluding any meaning identical to the correct answer or belonging to the same word—so even a 1-word list produces a valid 4-option multiple-choice quiz."

7. **Q: How did your team collaborate and verify code quality (CLO4)?**
   - **EN:** "We split work into 5 milestones across 3 developers using feature branches and GitHub Pull Requests (`feat/m2-lists-clock-quang`, `feat/m3-practice-thanh`, `feat/m4-nav-minh`, `feat/m5-verify-quang`), backed by 63 unit tests and 50 instrumentation tests run before merging."
