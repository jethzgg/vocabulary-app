# Product & Technical Specification: English–Vietnamese Vocabulary Learning App

> Planning snapshot. Canonical source: [SPEC.md](../../SPEC.md).

- **Status** Team review draft with implementation milestones and owners
- **Target** Android course project using Kotlin and local storage
- **Baseline** Group 10 Database Lab project, *Vocabulary Practice Website* (VPW)
- **Running example** `itinerary` /aɪˈtɪn.ər.ər.i/, noun, `lịch trình chuyến đi`

[Deck 1: VPW context and requirements](../../HUST%20PPT%20Template%202021%20%28%20Red%203X4%29.pptx.pdf) ·
[Deck 2: VPW data model and schema](../../Final%20%28%20Red%203X4%29.pptx.pdf)

Deck links resolve when the two course PDFs are at the repository root. Page references use PDF page numbers. **From slides** identifies VPW requirements or relationships. **Android decision** identifies a rule chosen for this mobile project.

## 1. Product Goal and Scope

### 1.1 Target Learner and Core Learning Flow

A university student can look up English vocabulary and Vietnamese meanings, save words into personal lists, practice with Flashcards and Quick Quiz, review due words using Leitner boxes, and see progress after reopening the app. This follows the learner workflow in Deck 1 pp. 5 and 7 and Deck 2 pp. 5–6.

### 1.2 Single Local Profile vs. Database Lab Scope

The VPW baseline is a multi-user website with a 17-table PostgreSQL database, student and admin roles, subscription tiers, audio URLs, and error moderation. The Android core uses one implicit local learner, a curated dictionary bundled in the APK, and one Room database. Learners can use all six core features on the first offline launch. Pronunciation is shown as IPA in the core app.

App accounts, billing, network audio, moderation, and shared dictionary synchronization belong to the original website scope. Daily reminders and a possible mobile adaptation of moderation are described in [Optional Features](#7-optional-features-post-core--stretch-scope).

### 1.3 Definition of a Complete Course Project

- F1–F6 meet the acceptance criteria in [Section 3](#3-functional-requirements-and-acceptance-criteria).
- An Android emulator or phone can install the app and run the core learning flow in Airplane Mode with Wi-Fi off. The persistence checks use Android Settings **Force stop** or the equivalent ADB command, then relaunch the app.
- Home displays current values computed from Room. The fixed-date test data and the debug classroom demo use the same learning rules as the release build.
- The team can complete the walkthrough in [Section 6.4](#64-classroom-demo-script-35-minutes-offline) in 3–5 minutes.

## 2. Mapping from the Slides to the Android App

| From slides | Android decision |
| --- | --- |
| **Dictionary:** bilingual words, IPA, audio, meanings, word types, and examples. Deck 1 p. 5 and Deck 2 pp. 5, 13–14. | Use English headwords with one or more Vietnamese meanings. VI→EN performs reverse lookup over those meanings. Keep example sentences and IPA, and store part of speech on each meaning. |
| **Sense topics:** a meaning can have many topics, and a topic can have many meanings through `meaning_topic`. Deck 2 pp. 8–10, 13–15. | Preserve `meaning_topic(meaning_id, topic_id)`. Topic browse filters senses, then groups matching senses by headword. A shared topic for a quiz distractor comes from the primary senses involved. |
| **Accounts and history:** student/admin roles and per-user search history. Deck 1 pp. 7–8 and Deck 2 pp. 5, 13–14. | A local learner owns a history of opened words. Keep the selected search direction and any query for display context. |
| **Playlists and Leitner:** composite playlist membership key and one schedule per student and word. Deck 1 p. 7 and Deck 2 pp. 8, 10–11, 15. | Keep `(list_id, word_id)` for membership and one schedule per saved word across all local lists. The mobile three-box policy and due-date rules are in [Section 5.1](#51-leitner-spaced-repetition-rules). |
| **Practice and progress:** flashcards and quiz outcomes share practice history, with authored quiz questions and options, session summaries, and trigger-driven updates. Deck 1 p. 7 and Deck 2 pp. 6, 13–16, 18. | Generate quiz choices on-device from curated meanings. One Room transaction records the answer, updates the session summary, and applies the due-review rule. Keep a snapshot of the list name for completed quiz history. Stored summaries avoid recalculating an individual score from all answer rows. |
| **Moderation:** students report errors, and admins verify and correct entries. Deck 1 pp. 7–8 and Deck 2 pp. 6, 13–14. | Treat shared moderation as a separate mobile feature that requires accounts and a backend. See [Section 7.2](#72-o2-error-reporting-and-admin-review-optional--requires-backend). |

## 3. Functional Requirements and Acceptance Criteria

### F1. Bilingual Dictionary

- The Dictionary screen offers EN→VI and VI→EN, topic chips, Recent Searches, and a Clear history action. Blank input shows topic chips and history. Selecting a topic with blank input browses that topic. Selecting one with a query limits results to senses tagged with that topic, including when the query matches an English headword.
- Trim input, collapse repeated whitespace, and bind search parameters. Treat wildcard and punctuation characters as literal input. EN→VI matches English headwords case-insensitively and ranks exact, prefix, then substring matches. VI→EN matches normalized Vietnamese glosses, removing diacritics and mapping `đ` to `d`. Rank exact gloss before substring, breaking ties by headword then ID.
- Show each matching word once and list its matching sense labels in the result. Word Detail shows IPA, all senses with their own part of speech and topics, and examples. Highlight the sense or senses through which the learner arrived.
- Opening Word Detail from a Dictionary result, topic browse, or Recent Searches records one history event. Each row stores the opened word, direction, timestamp, and the typed query when present. Typing alone creates no history row. Tapping history opens that word again. List Detail and Review Today opens create no search history.
- Retain the newest 15 events, ordered by timestamp and then row ID descending. The history label uses the headword. Clear history deletes the history rows only.

**Acceptance criteria**

1. **AC-F1.1** In Airplane Mode, searching EN→VI for `itiner` opens `itinerary` with its IPA, Vietnamese meaning, and “We checked our travel itinerary before leaving for the airport.”
2. **AC-F1.2** VI→EN queries `lịch trình` and `lich trinh` both find `itinerary`. A test headword with one Travel sense and one Education sense shows only its Travel sense in a Travel-filtered result. Word Detail still shows both senses and each sense’s own tags.
3. **AC-F1.3** Opening `itinerary` from Travel with no typed query creates one history row with no query. Opening it from that row adds one new event. Clear the query to see the history, then reopen the retained word after relaunch. Clear history removes all entries.
4. **AC-F1.4** With no active topic, `zzzznotaword`, `???`, and `%` show the no-match state with **Clear search** and **Switch direction**. Blank input restores the topic and history controls.

### F2. Personal Word Lists

- Create, rename, and delete lists. Show a confirmation for deletion. Trim names and require 1–40 Unicode code points. Preserve display spelling. For uniqueness, use NFC normalization, lowercase with `Locale.ROOT`, and normalize to NFC again. Reject duplicate keys with an inline error.
- The Word Detail **Save to list** sheet supports checking or unchecking existing lists and creating a new list. The List Detail screen also supports removing a member. Saving to several lists is allowed. Already selected lists are marked, and repeating a save leaves membership and schedule as they were.
- First save creates the membership and initial schedule in one Room transaction. Removing one membership preserves the schedule if another remains. Removing the last membership or deleting the last list containing a word removes its schedule, with its previous practice results preserved. Deleting a whole list applies this rule to all its affected words in one transaction.

**Acceptance criteria**

1. **AC-F2.1** Create `Travel`, save `itinerary`, and rename the list to `Travel Essentials`. Live list screens show the new name. Previous quiz scores retain their recorded name.
2. **AC-F2.2** Save `itinerary` to both `Travel` and `Exam Vocabulary`. Repeating a save adds no row. Exactly one schedule exists. Creating both `Đà Nẵng` and `đà nẵng` is rejected as a duplicate.
3. **AC-F2.3** Delete a list containing a shared word and an exclusive word. The shared word keeps the same box, streak, and due date. The exclusive word loses its schedule. Both keep prior practice history.
4. **AC-F2.4** Remove `itinerary` from its last list and verify that it disappears from Review Today. Re-save it on a fixed local day `D` and verify a new Box 1 schedule due on `D + 1 day`.

### F3. Flashcards

- Start from any non-empty list. Snapshot the list’s distinct word IDs, shuffle them once, and include each word once. Show **Card X of N**. An empty list disables **Flashcards** and explains that at least one word is required.
- The front shows the English headword and IPA. Tapping the card reveals the primary Vietnamese meaning, part of speech, and an example. **Remembered** and **Forgot** are enabled only after reveal.
- Commit grading through [Section 5.5](#55-consistent-answer-recording-transaction) before advancing. The final committed answer opens **Session Summary**, which shows remembered and total counts, **Practice again**, and **Back to list**. Confirming an early exit returns to the list and retains committed results.

**Acceptance criteria**

1. **AC-F3.1** `itinerary` initially shows only the front. Reveal shows `lịch trình chuyến đi` and its example and enables both grades.
2. **AC-F3.2** Grade **Remembered** and verify one saved result and the schedule outcome required by [Section 5.1](#51-leitner-spaced-repetition-rules). A repeated tap does not add a result or advance twice.
3. **AC-F3.3** Finishing a three-word session with two remembered answers shows `2 / 3 remembered`. Exiting after one grade returns to the list and leaves the other two words’ schedules untouched. An empty list has no practice session.

### F4. Quick Quizzes

- Take up to 10 distinct words from the selected list, chosen and shuffled once at launch. A shorter list uses every word. Prompt with the English headword and IPA. Each question has its primary Vietnamese meaning and one to three distinct, incorrect options.
- Choose distractors in this order: primary meanings of other words in the list, primary meanings that share a topic with the target’s primary meaning, then remaining primary meanings in the bundled dictionary. If candidates tie within a group, use the seeded shuffler for tests and normal random selection in the app. Shuffle the final choices.
- Compare options after NFC normalization, lowercase with `Locale.ROOT`, trim, whitespace collapse, and removal of trailing punctuation. Preserve Vietnamese diacritics in answer comparison. Exclude every listed meaning of the target, its curated equivalent glosses, and any option whose normalized form has already been selected.
- Check all chosen targets before persisting a session. Use two or three choices when filtering leaves only that many. If any chosen question has fewer than two choices, stay on List Detail and display **Not enough distinct meanings to start this quiz**. An empty list disables **Quick Quiz**.
- After selection, persist the answer and then show feedback. Display text identifying correctness as well as color. Lock the choices and require **Next**, or **See Results** on the last question. If the final answer has committed, the quiz is complete even if the learner closes the app before **See Results**. Show the remembered list name and the score as correct answers, total questions, and a rounded percentage.

**Acceptance criteria**

1. **AC-F4.1** With a five-word fixture and three eligible distractors for `itinerary`, the question has four unique choices. Selecting a wrong one records one incorrect result and identifies `lịch trình chuyến đi` as correct.
2. **AC-F4.2** A listed secondary meaning and a curator-declared equivalent with different wording are both excluded as distractors. A duplicate normalized Vietnamese option appears at most once.
3. **AC-F4.3** A one-word list can draw its distractors from the dictionary. A correct answer yields `1 / 1 (100%)`. Two or three eligible choices, including the correct answer, produce two or three buttons.
4. **AC-F4.4** If one selected target has only its correct option left, the quiz stays on List Detail and creates no session. An empty list disables launch.

### F5. Daily Review with the Leitner System

- Show saved words due on the current effective local date or earlier. Order by earliest due date, then lowest box, then word ID. Show counts for Boxes 1, 2, and 3. Opening **Start Daily Review** snapshots the due word IDs in this order.
- Daily Review uses the reveal and grade interaction from Flashcards. After the final grade the learner can return to Review Today. An empty queue shows **All caught up for today!** and the next due date if there is one. When there are no saved words, show the action to find and save a word instead.
- Flashcards, Quick Quiz, and Daily Review all record attempts. The schedule may change only if a saved word is already due at the instant the grade commits. An early grade, correct or incorrect, contributes to practice history and leaves the schedule fields unchanged.

**Acceptance criteria**

1. **AC-F5.1** First save on `2026-04-10` creates Box 1, streak 0, and due date `2026-04-11`. Same-day Flashcards and quiz attempts are recorded and leave that schedule unchanged.
2. **AC-F5.2** Remembering the due word on `2026-04-11` moves it to Box 2, due `2026-04-14`. A success on `2026-04-14` moves it to Box 3, due `2026-04-21`. A success on `2026-04-21` stays in Box 3, due `2026-04-28`.
3. **AC-F5.3** If a Box 3 word due on `2026-04-28` is answered incorrectly on that date, reset it to Box 1, streak 0, due `2026-04-29`. A failure before its due date leaves the schedule unchanged.
4. **AC-F5.4** One overdue word saved to two lists appears once. Reviewing it uses the date of the actual grade. A second grade of the same word on that day records a new attempt if it is from a new session, and leaves the future due date unchanged.

### F6. Progress and Offline Storage

- Home shows **Words due today**, **Words reviewed today**, and up to five **Recent quiz scores**. Count reviewed words distinctly across all three practice modes, including early attempts. Show only completed quiz sessions and use the name recorded at session start. Optional secondary counters are **Today’s attempts** and **Total words reviewed**.
- Persist lists, search history, sessions, answers and schedules locally. On relaunch after a process stop, open Home. Preserve committed results and recompute the dashboard using the effective day. An unfinished quiz remains absent from Recent quiz scores. Unanswered items retain their original schedules and appear in Review Today only when due.
- The app does not resume abandoned in-progress sessions. The last committed answer determines whether a quiz is complete. Saved practice history survives list renaming and deletion under the rules in F2 and [Section 5.4](#54-local-relational-schema-11-room-entities).

**Acceptance criteria**

1. **AC-F6.1** Two modes practice `itinerary` on one day. Home counts one distinct word and, where the optional attempt counter is visible, two attempts. The database contains two result rows.
2. **AC-F6.2** A completed five-question quiz with four correct answers shows `Travel — 4/5 (80%)`. After renaming and deleting Travel, the recorded score and original display name remain.
3. **AC-F6.3** With Wi-Fi off in Airplane Mode, open `itinerary` from Dictionary, save it, and complete a quiz. Force stop the app, then relaunch. Verify the list, schedule, search history, and completed score.
4. **AC-F6.4** In a separate five-word quiz, force stop after committing two answers. Both results remain, the other three schedules are unchanged, and the partial session is absent from completed scores. In a fully answered quiz, force stop on final feedback before **See Results**. Its completed score appears after relaunch.

## 4. Screens and Navigation

### 4.1 Minimal Screen Architecture

Use one Compose Activity with four bottom tabs: **Home**, **Dictionary**, **My Lists**, and **Review Today**. M1 opens a minimal Home with an **Open Dictionary** action. The progress dashboard and Review Today enter the assembled learning flow at M4.

| Screen | Entry and expected actions |
| --- | --- |
| Home | Default destination after fresh launch or process restart. M4 shows the three F6 values and links to Dictionary, My Lists, and Review Today. |
| Dictionary | Home or Dictionary tab. Toggle direction, search or browse by topic, and open Word Detail. Clear the query and topic selection to return to the default history view. |
| Word Detail | Dictionary, My Lists → List Detail, or Review Today. Show all senses and their examples and tags. Open the **Save to list** sheet, which also supports creating a list. |
| My Lists | List tab. Create, rename, or delete a list, then open List Detail. An empty list collection shows **Create List** and links to Dictionary. |
| List Detail | My Lists. Remove saved words, open their details, or launch Flashcards or Quick Quiz. Display quiz generation errors here and explain how to populate an empty list. |
| Review Today | Tab or Home. Show due counts and the ordered queue. Open a due word’s detail or start Daily Review. |
| Practice Session and Session Summary | Flashcards, Quick Quiz, or Daily Review share an answer-recording flow. Confirm **Exit** during an unfinished session. Flashcards and quiz return to List Detail, and Daily Review returns to Review Today. The Summary view shows mode-specific results. |

### 4.2 End-to-End Learning Path (Using itinerary)

Search `itiner` or `lich trinh`, open `itinerary`, and add it to Travel. A schedule is created in Box 1 for tomorrow. Practice using Flashcards and a Quick Quiz on the same day. The attempts and completed score are visible on Home. On the next day, open Review Today and grade `itinerary` **Remembered**. It moves to Box 2, disappears from the current queue, and is due three days from that effective review date.

## 5. Learning Rules and Local Data Model

### 5.1 Leitner Spaced-Repetition Rules

Deck 1 p. 7 and Deck 2 pp. 6 and 18 establish review boxes and answer-driven updates. **Android decision:** use three boxes with 1-, 3-, and 7-day intervals. A committed answer updates the schedule only when the word is saved and `next_review_date <= D`. `D` is the effective local date of the event.

| Event | Box after event | Streak after event | Next due date |
| --- | --- | --- | --- |
| First save to any list | Box 1 | 0 | `D + 1 day` |
| Any answer before the word is due | Existing box | Existing streak | Existing due date |
| Due Box 1, success | Box 2 | Prior streak + 1 | `D + 3 days` |
| Due Box 2, success | Box 3 | Prior streak + 1 | `D + 7 days` |
| Due Box 3, success | Box 3 | Prior streak + 1 | `D + 7 days` |
| Any due box, failure | Box 1 | 0 | `D + 1 day` |

For due grades, set `last_reviewed_at` to the effective timestamp. It starts as null and does not change for early attempts. Unsaved words have no schedule. A past attempt stays in history even if its word is later removed from every list.

| Date | Event for itinerary | State after event |
| --- | --- | --- |
| 2026-04-10 | First save, then Flashcards and quiz practice | Box 1, streak 0, due 2026-04-11. Both practice attempts are recorded. |
| 2026-04-11 | Remembered in Daily Review | Box 2, streak 1, due 2026-04-14 |
| 2026-04-14 | Remembered while due | Box 3, streak 2, due 2026-04-21 |
| 2026-04-21 | Remembered while due | Box 3, streak 3, due 2026-04-28 |
| 2026-04-28 | Forgot while due | Box 1, streak 0, due 2026-04-29 |
| 2026-05-01 | Overdue review, remembered | Box 2, streak 1, due 2026-05-04 |

### 5.2 Progress Metrics and Clock

| Label | Definition |
| --- | --- |
| Words due today | Count schedules with `next_review_date <= effectiveTodayEpochDay`. There is at most one schedule per saved word. |
| Words reviewed today | Count distinct `word_id` in committed results within the effective day. |
| Today’s attempts (optional) | Count committed results within the effective day. |
| Total words reviewed (optional) | Count distinct `word_id` across all committed results. |
| Recent quiz scores | Read up to five `QUIZ` sessions with a committed `finished_at`, ordered by `finished_at DESC, id DESC`. Display the list-name snapshot, correct/total, rounded score, and completion date. |

`ClockProvider.snapshot(): ClockSnapshot` supplies one effective instant and device time zone for each operation. Derive all timestamps, the date, and its epoch day from that snapshot. Daily ranges are inclusive at the current local day’s start and exclusive at the next local day’s start. Compute both boundaries in the snapshot’s zone. Rebind due and daily-metric queries on local day rollover, return to foreground, or a debug offset change.

M2 introduces the real clock and an injectable fixed clock. In M4, Debug uses a separate `.debug` application ID and stores the demo offset in DataStore. Load that offset before showing date-dependent values. Apply the offset as local calendar days to the device’s zoned timestamp. The Home **Demo Clock** button offers **+1 day**, **+7 days**, and **Reset clock**. The first two advance the effective date. Reset clock sets the offset to zero and preserves all stored attempts and schedules, including simulated dates. For a clean rehearsal, use a fresh Debug installation or clear that installation’s data separately. Release uses an offset of zero and has no Demo Clock control.

### 5.3 Kotlin Android and Bundled Data

- Use Room with SQLite, coroutines, and `Flow`. Use a Room transaction for dictionary import, changes to membership and its schedule, and answer recording. DataStore stores the last dictionary direction and debug offset. The PostgreSQL trigger responsibilities from Deck 2 p. 18 are handled within the Room repository transactions.
- Bundle `app/src/main/assets/dictionary_seed.json` with 60–80 curated headwords across at least five topics, including Travel and Exam Vocabulary. The file has `schemaVersion: 1`, `topics[]`, and `words[]`. Topics carry numeric `id` and `name`. Words carry numeric `id`, `headword`, `ipa`, and `meanings[]`. Each sense has numeric `id`, `partOfSpeech`, `glossVi`, `primary`, `topicIds[]`, optional `equivalentGlossesVi[]`, and `examples[]` with numeric `id`, `sentenceEn`, and optional `translationVi`.
- Require positive, stable IDs, unique within each entity type, and valid topic references. Each word has one primary meaning with at least one example. Import computes the normalized search keys. Each demo question has at least three eligible distractors after F4 filtering. The curated equivalent glosses cover ambiguity present in the bundled dataset.
- Reserve Travel fixture IDs 1001–1005 for `itinerary`, `boarding pass`, `luggage`, `accommodation`, and `passport` in that order. Assign their primary senses the Travel topic. The first three are the timed demo fixture, and all five are used in F6 interruption checks.
- On first launch, validate and import the entire seed in one transaction before enabling dictionary entry points. A failed import leaves no partial seed. Show **Dictionary could not be loaded** with **Retry**. A successful relaunch uses the existing database. This core release uses a single bundled dataset and preserves stable IDs through Room schema upgrades.

### 5.4 Local Relational Schema (11 Room Entities)

| Entity | Keys and fields | Integrity and indexes |
| --- | --- | --- |
| `word` | `id` PK, `content`, `headword_key`, `ipa` | Unique normalized English headword key. |
| `meaning` | `id` PK, `word_id`, `part_of_speech`, `vietnamese_meaning`, `normalized_vi_meaning`, `is_primary`, `equivalent_glosses_json` | Word FK cascades. Index word and normalized meaning. Seed validation guarantees one primary sense per word. |
| `example` | `id` PK, `meaning_id`, `english_sentence`, optional `vietnamese_translation` | Meaning FK cascades. Index meaning. |
| `topic` | `id` PK, `name` | Unique topic name in the seed. |
| `meaning_topic` | `meaning_id`, `topic_id` composite PK | Both FKs cascade. Index topic for browsing. |
| `search_history` | `id` auto PK, `word_id`, optional `query_text`, `direction`, `searched_at` epoch ms | Word FK cascades. Index `searched_at`. Repository accepts `EN_TO_VI` or `VI_TO_EN`. |
| `vocabulary_playlist` | `id` auto PK, `name`, `name_key`, `created_at`, `updated_at` | Unique `name_key`. Validate display name using F2. |
| `vocabulary_list_item` | `list_id`, `word_id` composite PK, `added_at` | Both FKs cascade. Index word for membership checks. |
| `space_repetition` | `word_id` PK, `box_number`, `next_review_date` local epoch day, optional `last_reviewed_at` epoch ms, `correct_streak` | Word FK cascades. Index due date. Domain rules enforce boxes 1–3 and a nonnegative streak. |
| `practice_session` | `id` auto PK, optional `list_id` and `list_name_snapshot`, `practice_type`, `total_questions`, `correct_answers`, `score`, `started_at`, optional `finished_at` | List FK uses SET NULL and keeps the snapshot. Index `list_id` and `(practice_type, finished_at)`. Types are `FLASHCARD`, `QUIZ`, or `DAILY_REVIEW`. |
| `practice_result` | `id` auto PK, `session_id`, `word_id`, optional `self_assessment`, optional `selected_option_text` and `correct_option_text`, `is_correct`, `answered_at` epoch ms | Session and word FKs cascade. Unique `(session_id, word_id)`. Index word and timestamp. Assessment is `REMEMBERED` or `FORGOT` for cards and null for quiz. |

Room schema v1 includes the five dictionary tables and search history. Migration 1→2 adds the two list tables and schedules. Migration 2→3 adds sessions and results. Export every schema to `app/schemas/` and exercise both migration steps with seeded SQLite files. Preserve existing rows and IDs across upgrades. Explicit test resets are for disposable installations.

### 5.5 Consistent Answer Recording Transaction

Use `PracticeRepository.recordAnswer(sessionId, wordId, answer)` after validating the selected item against the active session snapshot. Every mode uses at most one occurrence of a word per session. Daily Review supplies the due IDs, and Quick Quiz supplies only choices actually offered. Do not restore an abandoned session snapshot after process death.

1. Start a Room transaction and look up `(session_id, word_id)`. If a result already exists, return its saved outcome without making further writes. Reject a missing session, an unknown item, or a new answer for a finished or abandoned session.
2. Sample the shared clock once. Insert the mode-specific result. Count accepted result rows and update the session’s correct-answer count and score. Round the percentage of correct answers over planned questions to the nearest integer, with halves rounded up. Set `finished_at` to the timestamp on the final accepted answer.
3. If the word remains saved and is due, apply [Section 5.1](#51-leitner-spaced-repetition-rules) with that same clock sample. A constraint or write failure rolls back the result, summary, and any schedule update.
4. Advance the card or show quiz feedback only after commit. A failed answer stays on the current item with a retry action. A repeated response may return existing feedback once and must not move the UI past the following item.

## 6. Implementation Milestones and Demo

### 6.1 Build Baseline and File Boundaries

Use one Kotlin DSL Gradle module, `:app`, with namespace and application ID `com.group10.vocabulary`. Debug adds `.debug`. Set minimum SDK 26 and compile and target SDK 35. Use JDK 17, Gradle wrapper 8.9, Android Gradle Plugin 8.7.2, Kotlin and the Kotlin Compose plugin 2.1.20, KSP2 2.1.20-2.0.1, and Room 2.7.2. Pin these dependencies in `gradle/libs.versions.toml`: Compose BOM 2025.04.00 with Material 3, Activity Compose 1.10.1, Navigation Compose 2.8.9, Lifecycle Runtime Compose 2.8.7, DataStore Preferences 1.1.4, JUnit 4.13.2, AndroidX Test Runner 1.6.2, AndroidX Test JUnit 1.2.1, and Room Testing 2.7.2. Use `androidx.test.runner.AndroidJUnitRunner` for device tests. Verify against an API 35 emulator.

[AGP 8.7 setup](https://developer.android.com/build/releases/agp-8-7-0-release-notes) ·
[Kotlin Gradle compatibility](https://kotlinlang.org/docs/gradle-configure-project.html) ·
[KSP release](https://github.com/google/ksp/releases/tag/2.1.20-2.0.1) ·
[Room 2.7.2 release](https://developer.android.com/jetpack/androidx/releases/room#2.7.2) ·
[Compose dependency versioning](https://developer.android.com/develop/ui/compose/bom) ·
[AndroidX stable releases](https://developer.android.com/jetpack/androidx/versions/stable-channel)

Commit the wrapper scripts and wrapper files, root `settings.gradle.kts` and `build.gradle.kts`, version catalog, app build file and manifest, and initial `MainActivity.kt`. Package app code under `app/src/main/java/com/group10/vocabulary/` and separate responsibilities into `dictionary/`, `lists/`, `review/`, `practice/`, `progress/`, and shared `data/` and `time/` packages. Keep test code in matching packages under `app/src/test/java/` and `app/src/androidTest/java/`. The app team uses the repository conventions for code review and test coverage.

### 6.2 Incremental Milestones

| Milestone and owner | Deliverable | Acceptance at the handoff |
| --- | --- | --- |
| **M1 — Nguyen Phuc Minh** | Android scaffold and Home entry, Room v1, validated dictionary asset, Dictionary and Word Detail (F1). | Build and install Debug from the wrapper. With Airplane Mode on and Wi-Fi off, execute F1. Verify valid first import, invalid import rollback and successful retry with a valid fixture, sense-tag filtering, and retained history after relaunch. |
| **M2 — Vu Duy Quang** | Lists, membership transactions, Room v2 and migration 1→2, initial schedules, real and fixed `ClockProvider` (F2 and F5 initial save). | With fixed date D, verify first-save due D+1, duplicate prevention, shared and exclusive words on whole-list deletion, and fresh schedule after re-save. Run migration with M1 dictionary and history rows intact. |
| **M3 — Le Nguyen Thanh** | Room v3 and migration 2→3, `PracticeRepository.recordAnswer`, shared practice UI, Flashcards and Quick Quiz (F3–F4). | Use separate five-word and one-word lists. Check reveal, unique and equivalent options, fewer-than-two guard, duplicate grade, rollback, final-feedback completion and same-day schedule unchanged. Run migration with M2 lists and schedules intact. |
| **M4 — Vu Duy Quang and Le Nguyen Thanh** | Quang adds Review Today and Demo Clock controls. Thanh connects the shared Practice Session to Daily Review and implements Home metrics and persistence checks (F5–F6). Minh wires final tabs into shared navigation. | Start from a separate fresh Box 1 fixture on D at offset zero. Confirm `itinerary` appears after **+1 day** and moves to Box 2 due D+4 after a remembered grade. Run F6 with the independent five-question fixture. Verify time rollover, offset reset, relaunch and release behavior. |
| **M5 — Le Nguyen Thanh, with Nguyen Phuc Minh and Vu Duy Quang** | Integrate the core flow, execute the full test suite, and rehearse the timed demo. Minh verifies a clean build, Release build, and F1 offline. Quang verifies schedule and migration checks. | Pass the commands and device checks in §6.3 and run the 3–5 minute classroom walkthrough with Wi-Fi off. |

### 6.3 Test Commands and Evidence

- Build and run JVM tests from the repo root with `./gradlew :app:assembleDebug :app:testDebugUnitTest`. Use JUnit for search normalization, list name normalization, quiz filtering and fallback, Leitner dates, and date-dependent calculations. Fix the clock and quiz shuffler in tests.
- With one API 35 emulator or phone connected, install with `./gradlew :app:installDebug` and run `./gradlew :app:connectedDebugAndroidTest`. Use real Room in-memory databases for transaction tests and exported schemas with Room migration fixtures for upgrade tests. Fail the milestone on any applicable test failure.
- For offline restart evidence, enable Airplane Mode and verify Wi-Fi is off. Use Android Settings **Force stop** or `adb shell am force-stop com.group10.vocabulary.debug`, then open the app from the launcher. Swiping away from Recents is a separate task-dismissal check.
- For release evidence, assemble `:app:assembleRelease`, install a locally signed release APK on a test device, and verify Home uses the real date and offers no Demo Clock control. Keep local signing material outside the repository.
- Keep the scripted classroom run separate from the full F6 interruption fixture. Record the device or emulator API, build variant, fixture, starting date and result for each milestone check.

### 6.4 Classroom Demo Script (3–5 Minutes, Offline)

Before presenting, install a fresh Debug build, start with an empty learner profile at offset zero, and verify the seed includes the Travel fixture. Enable Airplane Mode and verify Wi-Fi is off. Let D be the debug app’s displayed local date.

1. **0:00–0:45 — Look up both ways.** Home shows zero due and zero reviewed words. In Dictionary, search `itiner`, open `itinerary`, and show IPA, the Vietnamese meaning, and the example. Return, switch to VI→EN, search `lich trinh`, open its result, then return and clear the query to show Recent Searches. Reopen the word from history.
2. **0:45–1:30 — Create a list.** Save `itinerary` to a new Travel list. Return to Dictionary, clear any active query, and tap the Travel chip. Save `boarding pass` and `luggage` to the same list. Reopen Save to list for `itinerary` to verify Travel is already selected. All three start in Box 1, due D+1.
3. **1:30–2:35 — Practice on the save day.** Open Travel. In Flashcards, reveal and grade every card Remembered, in displayed order. Show `3 / 3 remembered`. In Quick Quiz, answer `itinerary` and `luggage` correctly, answer `boarding pass` incorrectly, and complete the quiz. Tap **See Results** and show `2 / 3 (67%)`. Home shows three distinct words reviewed, zero due, and the completed score. Same-day practice leaves the Box 1 schedules due D+1.
4. **2:35–3:45 — Review on the due day.** On Home tap **Demo Clock → +1 day**. Check three due words and zero reviewed in the simulated day. Review Today orders the three equally due words by ID. Grade `itinerary` Remembered, `boarding pass` Forgot, and `luggage` Remembered. The first and third become Box 2, due D+4. The second stays Box 1, due D+2. Finish the review and verify three reviewed and zero due on the simulated day.
5. **3:45–4:30 — Prove persistence.** Force stop Debug with the chosen §6.3 procedure and reopen it while offline. Home restores D+1, three reviewed words, and the quiz score. Check that Travel, the three schedules, and Recent Searches persist.

## 7. Optional Features (Post-Core / Stretch Scope)

### 7.1 O1. Daily Reminder (Optional — Fully Offline)

If selected, let learners pick an approximate local reminder time and persist it in DataStore. At the scheduled check, count words with due dates on or before that local date. Notify only if the count is positive, with a link to Review Today. Set a delivery window and specify handling of permission refusal and schedule or time-zone changes before implementation.

### 7.2 O2. Error Reporting and Admin Review (Optional — Requires Backend)

Deck 1 pp. 7–8 and Deck 2 pp. 6 and 14 describe reports of pronunciation and meaning errors plus admin verification and correction. A possible Android adaptation adds **Report error** on Word Detail and shows the student a pending or queued status. Scope the exact statuses, backend storage, student/admin authorization, retry behavior, and dictionary sync separately if selected. Both O1 and O2 are independent of F1–F6.

## 8. Team Assignment and Handoffs

| Owner | Accountable work | Handoff and review |
| --- | --- | --- |
| **Nguyen Phuc Minh** | M1 scaffold, F1, dictionary data, search history, and app navigation. Own `MainActivity.kt`, `dictionary/`, `dictionary_seed.json`, the app Gradle files and version catalog, and shared `data/AppDatabase.kt` registration. | Deliver the build wrapper, stable word and meaning IDs, topic and fixture data, and dictionary queries to both teammates. Merge the Room entity registration and validated migrations submitted by Quang and Thanh. In M5, verify clean install, Release build, and F1 offline. |
| **Vu Duy Quang** | M2 lists, F2 and F5, `lists/`, `review/`, `time/`, Room migration 1→2, and date-control behavior. | Give Thanh the shared clock, ordered due-word IDs, and the due-grade rule. Provide fixed-date membership and renewal tests. In M5, verify shared-membership deletion, date rollover, migrations, and the review demo. |
| **Le Nguyen Thanh** | M3 practice, F3, F4, and F6, `practice/`, `progress/`, migration 2→3, shared Practice Session, and final demo integration. | Give Quang the supported practice modes and the Daily Review entry into Practice Session. Verify committed and duplicate-answer behavior, restart and recent scores. Own the M5 integrated test run and rehearsal. |

Integrate in order M1 → M2 → M3 → M4 → M5. While a milestone depends on a previous implementation, its owner can prepare independent fixtures and tests in parallel. Minh owns shared build and navigation changes. Quang and Thanh supply their feature routes and review changes to their shared boundaries before integration. Each owner includes the applicable acceptance evidence from §6 at the handoff.
