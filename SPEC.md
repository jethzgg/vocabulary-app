# Product & Technical Specification: English–Vietnamese Vocabulary Learning App

**Status:** Draft for Team Review  
**Target Platform:** Android (Kotlin, offline-first)  
**Context:** University Android Mobile Programming course project, adapted from the Database Lab project *Vocabulary Practice Website (VPW)* (Group 10).  
**Running Example Word:** **`itinerary`** (`/aɪˈtɪn.ər.ər.i/`, *noun* — `lịch trình chuyến đi`)

> **Notation used in this document:**  
> - **`[From Slides]`** marks concepts, terminology, or schema ideas originating in the Database Lab slide decks (`HUST PPT Template 2021 ( Red 3X4).pptx.pdf` and `Final ( Red 3X4).pptx.pdf`).  
> - **`[Mobile Design Decision]`** marks defaults or adaptations made specifically for the offline Kotlin Android app where the slides were silent or web/server-specific.

---

## 1. Product Goal and Scope

### 1.1 Target Learner and Core Learning Flow
The app is built for a university student learning English–Vietnamese vocabulary who wants a fast, distraction-free study companion that works completely offline (including during an in-class demo without Wi-Fi).

The end-to-end learning loop preserves the *Vocabulary Practice Website* workflow `[From Slides]`:
1. **Look up** an English or Vietnamese word (or browse by topic).
2. **Save** useful words into personal word lists (vocabulary playlists) such as `"Travel"` or `"Exam Vocabulary"`.
3. **Practice** saved lists through interactive **Flashcards** and **Quick Quizzes**.
4. **Review** saved words when they become due under the **3-box Leitner spaced-repetition system**.
5. **Track** daily review workload, words reviewed, and recent quiz performance across app restarts.

### 1.2 Single Local Profile vs. Database Lab Scope
The Database Lab slides designed a multi-user web platform backed by a 17-table PostgreSQL database with Student and Admin accounts, role-based access control (RBAC), subscription tiers, and error-report moderation. To keep the Android course project focused, testable, and 100% offline:

- **Reused directly:** Bilingual dictionary structure (words, IPA pronunciations, meanings, examples, topics), search history, personal vocabulary playlists (many-to-many with words), per-word Leitner spaced-repetition tracking, unified flashcard/quiz practice recording, and session score summaries.
- **Simplified for mobile:**
  - **Single implicit local learner profile** `[Mobile Design Decision]`: The app opens directly into the learner workspace with no login screen, password hashing, or `user` table.
  - **Bundled offline dictionary** `[Mobile Design Decision]`: A curated English–Vietnamese seed dataset (60–80 entries across 5+ topics) is bundled inside the APK so lookup, topic browsing, and quiz distractor generation work offline on first launch.
  - **Dynamic quiz generation** `[Mobile Design Decision]`: Quizzes are generated on-device from saved lists and bundled dictionary meanings instead of querying pre-authored `quiz_question`/`quiz_option` tables.
  - **Room `@Transaction` logic** `[Mobile Design Decision]`: Kotlin repository transactions replace PostgreSQL database triggers for keeping session scores and Leitner schedules consistent.
- **Explicitly out of core scope:** User registration/authentication, Student/Admin RBAC, subscription tiers/billing, audio streaming over the internet, backend REST APIs, cloud sync, and cross-device moderation. (Daily reminders and Student/Admin error reporting are documented separately in [Section 7: Optional Features](#7-optional-features-post-core--stretch-scope).)

### 1.3 Definition of a Complete Course Project
The project is considered complete and ready for classroom grading when:
- All six required features (**F1–F6**) satisfy every acceptance criterion in [Section 3](#3-functional-requirements-and-acceptance-criteria).
- Every metric shown on the Home/Progress screen is computed accurately from local Room storage with no hardcoded demo numbers.
- The app installs cleanly on an Android emulator or physical device, operates 100% in **Airplane Mode**, and preserves all learner data after a full force-close and relaunch.
- The team can run the entire 3–5 minute demo script in [Section 6.2](#62-classroom-demo-script-35-minutes-offline) without errors or crashes.

---

## 2. Mapping from the Slides to the Android App

References below use **Deck 1** = `HUST PPT Template 2021 ( Red 3X4).pptx.pdf` and **Deck 2** = `Final ( Red 3X4).pptx.pdf`.

| Slide concept | Mobile decision | Reason |
| :--- | :--- | :--- |
| **Bilingual Dictionary Data** — words, IPA, audio URLs, multiple meanings, examples, topics, `word_type` (*Deck 1 – Slide 5: CONTEXT & DESCRIPTION; Deck 2 – Slide 5: OVERVIEW OF DATA REQUIREMENTS; Slides 13–14: SCHEMA*) | **Reused & simplified** `[Mobile Design Decision]`: Keep `word`, `meaning`, `example`, `topic`, and `word_topic` in a local Room DB pre-seeded from a bundled JSON asset. Fold `word_type` into a `part_of_speech` text column on `meaning`; omit remote `audio_url` streaming in core scope. | Preserves multi-sense, multi-example, topic-tagged dictionary lookup while eliminating network dependencies and extra joins for an offline mobile demo. |
| **User Accounts, RBAC & Subscription Tiers** — Student/Admin roles, `user`, `subscription_tier` (*Deck 1 – Slides 7–8: REQUIREMENTS; Deck 2 – Slide 5: OVERVIEW OF DATA REQUIREMENTS; Slides 13–14: SCHEMA*) | **Removed from core scope** `[Mobile Design Decision]`: Use one implicit local learner profile; drop `user` and `subscription_tier` tables. | Course scope focuses on offline solo vocabulary learning; removing login walls and billing avoids unnecessary backend work. |
| **Search History** — `search_history(user_id, word_id, created_at)` (*Deck 1 – Slide 7: REQUIREMENTS; Deck 2 – Slide 14: POSTGRESQL PHYSICAL SCHEMA*) | **Reused & adapted** `[Mobile Design Decision]`: Keep local `search_history` storing `query_text`, `direction`, optional `word_id`, and `searched_at` (no `user_id`). | Lets the learner revisit recent searches in both EN→VI and VI→EN directions directly on the Dictionary screen. |
| **Vocabulary Playlists** — `vocabulary_playlist` & `vocabulary_list_item(list_id, word_id, added_at)` with composite PK (*Deck 1 – Slide 7: REQUIREMENTS; Deck 2 – Slides 10 & 15: ER-TO-RELATIONAL MAPPING / HYBRID KEYS*) | **Reused** `[From Slides]`: Keep both tables (without `user_id`) and preserve the composite PK `(list_id, word_id)`. Expose in UI as "My Lists" / personal word lists. | Composite PK naturally enforces multi-list membership while preventing duplicate entries of the same word in the same list. |
| **Leitner Spaced Repetition** — `space_repetition(user_id, word_id, box_number, next_review_at, last_reviewed_at, correct_streak)` with `UNIQUE(user_id, word_id)` (*Deck 1 – Slide 7: REQUIREMENTS; Deck 2 – Slides 8, 10, 11, 15*) | **Reused & refined** `[Mobile Design Decision]`: Keep `space_repetition` with `word_id` as PK (one schedule per word across all lists). Constrain `box_number` to `1..3` with fixed intervals **1, 3, and 7 days**, and store `next_review_date` as a local calendar date (`epochDay`) rather than exact timestamp. | Preserves the slide's 1-schedule-per-word invariant while fixing the mobile edge case where reviewing late at night hides due words the next morning. |
| **Flashcards & Quizzes / Unified `practice_result`** — `practice_session`, `practice_result` (single-table inheritance), `quiz_question`, `quiz_option` (*Deck 1 – Slide 7: REQUIREMENTS; Deck 2 – Slides 13, 14, 16*) | **Partially reused** `[Mobile Design Decision]`: Keep `practice_session` and unified `practice_result` (`self_assessment`, `is_correct`, `answered_at`). Drop static `quiz_question` and `quiz_option` tables; generate multiple-choice questions dynamically from saved lists and bundled meanings, storing selected/correct option text on `practice_result`. | Retains unified history aggregation without `UNION` queries (Slide 16) while supporting dynamic quizzes on any learner-created list without pre-authored question banks. |
| **Controlled Denormalization & DB Triggers** — `score`, `total_questions`, `correct_answers` on `practice_session` updated by PostgreSQL triggers (*Deck 2 – Slides 12 & 18: NORMALIZATION / DENORMALIZATION & TRIGGERS*) | **Adapted for Android** `[Mobile Design Decision]`: Keep `score`, `total_questions`, and `correct_answers` on `practice_session`, but update them and `space_repetition` inside an atomic Room `@Transaction` in Kotlin instead of SQL triggers. | Achieves the same O(1) dashboard queries and ACID consistency while remaining type-safe, readable, and unit-testable in Kotlin. |
| **Referential Integrity Rules** — `CASCADE`, `SET NULL`, `RESTRICT` (*Deck 2 – Slide 17: JUSTIFICATION – REFERENTIAL INTEGRITY*) | **Reused** `[From Slides]`: Apply `ON DELETE CASCADE` to dependent rows (`meaning`, `example`, `vocabulary_list_item`, `practice_result`) and `ON DELETE SET NULL` to `practice_session.list_id` (plus a `list_name_snapshot` text field). | Prevents orphan rows while preserving historical quiz scores even if a list is later deleted. |
| **Error Reporting & Admin Moderation** — `error_report`, Admin Dictionary Management & Report Review (*Deck 1 – Slides 7–8: REQUIREMENTS; Deck 2 – Slides 6, 13, 14*) | **Deferred to Optional Features** `[Mobile Design Decision]`: Excluded from core local schema; documented in [Section 7.2](#72-o2-error-reporting-and-admin-review-optional). | Meaningful moderation requires separate roles and shared storage/backend synchronization outside the offline single-learner core scope. |

---

## 3. Functional Requirements and Acceptance Criteria

### F1. Bilingual Dictionary

**Learner capabilities:**
- Search bundled vocabulary in two selectable directions: **English → Vietnamese (`EN→VI`)** and **Vietnamese → English (`VI→EN`)**, via a clear direction toggle on the Dictionary screen.
- Browse words by **Topic** (e.g., `Travel`, `Exam Vocabulary`, `Technology`, `Daily Life`, `Education`) using horizontal filter chips.
- View and tap **Recent Searches** (up to the 15 most recent opened/submitted searches) to revisit words quickly, or clear search history. `[Mobile Design Decision]`
- Open any result to inspect its **Word Detail**: English headword, IPA pronunciation, part of speech, all Vietnamese meanings, associated topic tags, and at least one example sentence per primary meaning.

**Matching rules `[Mobile Design Decision]`:**
- **Input normalization:** Trim leading/trailing whitespace and collapse internal spaces. Blank queries do not execute a search and instead show Topic chips and Recent Searches.
- **EN→VI matching:** Case-insensitive prefix and substring match against `word.content`. Exact matches rank first, prefix matches second, substring matches third, then alphabetical order.
  - *Concrete example (EN→VI):* Typing `itiner` (or `ITINERARY`) returns **`itinerary`** (`/aɪˈtɪn.ər.ər.i/`, *noun* — `lịch trình chuyến đi`).
- **VI→EN matching:** Case-insensitive and **diacritic-insensitive** substring match against `meaning.vietnamese_meaning` (via precomputed `normalized_vi_meaning`, e.g., stripping Vietnamese tone marks and converting `đ → d`). Exact-phrase matches rank before partial matches.
  - *Concrete example (VI→EN):* Typing `lịch trình` **or** `lich trinh` returns **`itinerary`** (`lịch trình chuyến đi`), opening the same Word Detail screen.
- **No-results behavior:** Displays an empty state (`No matching words found for "<query>"`) with two quick actions: **Clear search** and **Switch direction** (e.g., switch to VI→EN if the learner typed Vietnamese while in EN→VI mode).
- **Bundled offline dataset `[Mobile Design Decision]`:** Ship 60–80 curated English–Vietnamese entries in `assets/dictionary_seed.json` covering at least 5 topics (`Travel` and `Exam Vocabulary` included), ensuring every entry has an IPA string, part of speech, at least 1 Vietnamese meaning, and at least 1 example sentence.

**Acceptance Criteria (F1):**
1. **AC-F1.1 (EN→VI lookup & detail display):** Given the app is in Airplane Mode and search direction is `EN→VI`, when the learner enters `itiner`, then **`itinerary`** appears in the result list; tapping it opens Word Detail showing `itinerary`, `/aɪˈtɪn.ər.ər.i/`, `noun`, `lịch trình chuyến đi`, and the example sentence `"We checked our travel itinerary before leaving for the airport."`
2. **AC-F1.2 (VI→EN lookup with and without diacritics):** Given search direction is `VI→EN`, when the learner enters either `lịch trình` or `lich trinh`, then **`itinerary`** appears in the result list with its matching Vietnamese meaning.
3. **AC-F1.3 (Topic browse & recent searches):** Given the learner taps the `Travel` topic chip, then only words tagged with `Travel` (including **`itinerary`**) are listed; after opening **`itinerary`**, returning to the empty search bar displays **`itinerary`** at the top of Recent Searches.
4. **AC-F1.4 (No results & safe input):** Given the learner searches for `zzzznotaword` (or punctuation like `???`), then no crash occurs and the screen displays `"No matching words found"` along with **Clear search** and **Switch direction** actions.

---

### F2. Personal Word Lists

**Learner capabilities:**
- Create new personal word lists (e.g., `"Travel"`, `"Exam Vocabulary"`), rename existing lists, and delete lists (with a confirmation dialog). `[Mobile Design Decision]`
- Save a word to one or more lists directly from its **Word Detail** screen via a `"Save to list"` bottom sheet (which also includes a `"+ New list"` shortcut), and remove a word from any list via either that bottom sheet or the **List Detail** screen.
- Allow a single word (e.g., **`itinerary`**) to belong to multiple lists simultaneously (e.g., both `"Travel"` and `"Exam Vocabulary"`).

**Validation & edge-case rules `[Mobile Design Decision]`:**
- **List name validation:** Trimmed length must be `1–40` characters; duplicate list names (case-insensitive, e.g., `"travel"` when `"Travel"` exists) are rejected with inline error `"A list with this name already exists."`
- **Duplicate word-in-list handling:** In the `"Save to list"` bottom sheet, lists that already contain the word appear pre-checked with an `"Added"` indicator. If an action attempts to insert an existing `(list_id, word_id)` pair, the database composite primary key rejects duplication and the UI displays a non-destructive toast/snackbar: `"itinerary is already in Travel"`.
- **Leitner scheduling on list removal:**
  - *Removed from one list while still in at least one other list* (e.g., removing **`itinerary`** from `"Exam Vocabulary"` while it stays in `"Travel"`): its single `space_repetition` row is **preserved unchanged** (same box, streak, and `next_review_date`).
  - *Removed from its final list* (0 lists contain the word, e.g., removing **`itinerary`** from `"Travel"` too): its `space_repetition` row is **deleted** so it immediately disappears from `"Review today"`, while historical `practice_result` rows are kept intact so past metrics do not break. Re-saving the word later initializes a fresh `space_repetition` row in Box 1.
  - *Deleting an entire list:* Deletes the list and its `vocabulary_list_item` rows (`CASCADE`), and runs the same check for every word that was in that list—deleting `space_repetition` only for words that now belong to 0 lists.

**Acceptance Criteria (F2):**
1. **AC-F2.1 (Create, rename, and save from dictionary):** Given the learner creates `"Travel"`, opens **`itinerary`** in the dictionary, and taps `"Save to list"` → `"Travel"`, then **`itinerary`** appears inside `"Travel"` and shows as saved on Word Detail; renaming `"Travel"` to `"Travel Essentials"` updates the list title everywhere while keeping **`itinerary`** inside it.
2. **AC-F2.2 (Multi-list membership & duplicate prevention):** Given **`itinerary`** is already in `"Travel"`, when the learner opens `"Save to list"`, `"Travel"` is shown as already selected (no duplicate entry can be added; attempting to re-add shows `"itinerary is already in Travel"`), and selecting `"Exam Vocabulary"` adds **`itinerary`** to `"Exam Vocabulary"` without creating a second `space_repetition` schedule.
3. **AC-F2.3 (Removal while still in another list):** Given **`itinerary`** is in both `"Travel"` and `"Exam Vocabulary"` at Box 2 (`next_review_date = 2026-04-14`), when the learner removes **`itinerary`** from `"Exam Vocabulary"`, then **`itinerary`** remains in `"Travel"` and its `space_repetition` record stays at Box 2 (`2026-04-14`).
4. **AC-F2.4 (Removal from final list):** Given **`itinerary`** belongs only to `"Travel"`, when the learner removes **`itinerary`** from `"Travel"`, then its `space_repetition` row is deleted and **`itinerary`** no longer appears in `"Review today"`.

---

### F3. Flashcards

**Learner capabilities:**
- Start a Flashcard session from any non-empty personal word list (e.g., `"Travel"`).
- View one card at a time with a progress indicator (`Card 1 of N`):
  - **Front side:** English word (**`itinerary`**) and IPA pronunciation (`/aɪˈtɪn.ər.ər.i/`), plus a subtle `"Tap card to reveal"` prompt. `[Mobile Design Decision]`
  - **Back side (after tapping card):** Vietnamese meaning (`lịch trình chuyến đi`), part of speech (`noun`), and example sentence (`"We checked our travel itinerary before leaving for the airport."`).
- After revealing the back side, choose **`Remembered`** or **`Forgot`**.

**Session & recording rules `[Mobile Design Decision]`:**
- **Card order:** All words in the selected list, shuffled once at session start (each word appears once per session).
- **Reveal guard:** `"Remembered"` and `"Forgot"` buttons stay hidden or disabled until the learner taps the card to reveal the answer, preventing accidental blind grading.
- **Recording & advancement:** Tapping `"Remembered"` or `"Forgot"` immediately runs an atomic Room transaction that inserts a `practice_result` row (`self_assessment = REMEMBERED | FORGOT`, `is_correct = true | false`), updates `practice_session` counts, and updates the word's `space_repetition` Leitner state (per F5). The UI then automatically advances to the next card (with a brief visual transition).
- **Completion:** After grading the final card, the transaction sets `practice_session.finished_at = now` and navigates to the **Session Summary** view showing remembered vs. forgot counts (`e.g., 4 / 5 remembered`) and buttons to **Practice again** or **Back to list**.
- **Empty list edge case:** If a list has 0 words, the `"Flashcards"` button on List Detail is disabled with helper text `"Add at least 1 word to start flashcards."`

**Acceptance Criteria (F3):**
1. **AC-F3.1 (Reveal-before-grade flow):** Given `"Travel"` contains **`itinerary`**, when a Flashcard session starts on **`itinerary`**, only the English word and IPA are visible and `"Remembered"`/`"Forgot"` cannot be tapped; after tapping the card, `lịch trình chuyến đi` and the example sentence appear and both buttons become enabled.
2. **AC-F3.2 (Immediate recording & card progression):** Given the back of **`itinerary`** is revealed on Card 1 of 3, when the learner taps `"Remembered"`, then a `practice_result` row (`self_assessment = REMEMBERED`, `is_correct = true`) is persisted, `space_repetition` is updated per F5, and the UI advances to Card 2 of 3.
3. **AC-F3.3 (Session summary & empty list guard):** Given the learner grades the last card of a 3-word list, then `practice_session.finished_at` is recorded and the Session Summary displays the exact remembered count (e.g., `2 / 3`); given an empty list, `"Flashcards"` is disabled with an explanatory message.

---

### F4. Quick Quizzes

**Learner capabilities:**
- Start a short multiple-choice Quick Quiz from any non-empty personal word list (e.g., `"Travel"`).
- Answer up to **10 randomized questions** per quiz (if the list has fewer than 10 words, generate 1 question per word in the list). `[Mobile Design Decision]`
- Receive immediate per-question feedback showing whether the choice was correct and highlighting the correct Vietnamese meaning, followed by a final score screen (`correct / total` and percentage).

**Question format & distractor rules `[Mobile Design Decision]`:**
- **Question format:** Prompt displays `"Choose the Vietnamese meaning for:"` + English word (**`itinerary`**) and IPA (`/aɪˈtɪn.ər.ər.i/`). Choices are up to **4 shuffled buttons** showing Vietnamese meanings (1 correct primary meaning of the target word + up to 3 incorrect distractors).
- **Source of incorrect options (priority order):**
  1. Primary Vietnamese meanings of *other* words in the same personal list.
  2. If more distractors are needed, primary Vietnamese meanings of *other* words sharing at least one topic with the target word in the bundled dictionary (e.g., other `Travel` words: `thẻ lên máy bay`, `chỗ ở`, `hành lý`).
  3. If still fewer than 3 distractors, primary Vietnamese meanings of any remaining words in the bundled dictionary.
- **Avoiding duplicate or equally valid answers:**
  - Exclude **all** meanings belonging to the target word (for polysemous words).
  - Normalize candidate meanings (`trim`, `lowercase`, collapse whitespace, strip trailing punctuation) and reject any distractor whose normalized text equals the correct option, equals any other valid meaning of the target word, or duplicates an already-selected distractor.
- **Immediate feedback & progression:** After tapping an option, all options lock; the correct option highlights in green, a wrong selection highlights in red, the answer is persisted immediately (updating `practice_result`, `practice_session`, and `space_repetition`), and the learner taps **`Next`** (or **`See Results`** on the final question).
- **Small list & small dictionary edge cases:**
  - **0 words in list:** `"Quick Quiz"` button is disabled with `"Add at least 1 word to start a quiz."`
  - **1 or 2 words in list:** Quiz runs normally with 1 or 2 questions, drawing distractors from the bundled dictionary (steps 2–3 above) to present 4 distinct choices.
  - **Too few distinct dictionary choices:** If the entire bundled dictionary contains only 2 or 3 distinct valid meanings after filtering, display only the 2 or 3 unique options (never pad with duplicate text). If fewer than 2 distinct valid meanings exist in total, block quiz launch and show `"Not enough distinct dictionary entries to generate a quiz."`

**Acceptance Criteria (F4):**
1. **AC-F4.1 (Standard 4-choice question & immediate feedback):** Given `"Travel"` contains **`itinerary`** and 4 other words, when the question for **`itinerary`** appears, exactly 1 option is `lịch trình chuyến đi` and 3 options are unique distractors; selecting a wrong option highlights it in red, highlights `lịch trình chuyến đi` in green, persists `is_correct = false`, and reveals the **`Next`** button.
2. **AC-F4.2 (No duplicate or equally valid distractors):** Given a word with multiple meanings or synonyms in the dictionary, when quiz options are generated, no two options share the same normalized Vietnamese meaning and none of the distractors match any valid meaning of the target word.
3. **AC-F4.3 (1- or 2-word list fallback):** Given a list `"Weekend"` has only 1 saved word (**`itinerary`**) and the bundled dictionary has 60+ entries, when the learner starts a Quick Quiz, a 1-question quiz launches with 4 distinct choices (3 distractors drawn from the bundled dictionary) and shows final score `1 / 1 (100%)` upon answering correctly.
4. **AC-F4.4 (Small-dictionary degradation & empty-list guard):** Given a test dataset containing only 3 distinct valid meanings total, quiz questions render 3 unique options without duplicates; given a list with 0 words, `"Quick Quiz"` is disabled.

---

### F5. Daily Review with the Leitner System

**Learner capabilities:**
- Open **"Review today"** (Tab 4) to see all saved words that are **due today or overdue**, grouped visually by Leitner box count (Box 1 / Box 2 / Box 3), and launch a **Daily Review** session.
- Complete due cards using the same reveal-then-grade interaction as Flashcards (`Remembered` vs. `Forgot`).

**Scheduling rules (summary; full table and dated example in [Section 5.1](#51-leitner-spaced-repetition-rules)):**
- **Boxes & fixed intervals:** **Box 1 = 1 day**, **Box 2 = 3 days**, **Box 3 = 7 days**.
- **Initial state on first save `[Mobile Design Decision]`:** When a word is saved to its first personal list on local calendar date `D`, its `space_repetition` record is created with `box_number = 1`, `correct_streak = 0`, `last_reviewed_at = NULL`, and `next_review_date = D + 1 day`.
- **Due query:** A saved word is included in `"Review today"` iff `next_review_date <= today` (using the device's local calendar date). Queue order: oldest overdue first (`next_review_date ASC`), then lowest box first (`box_number ASC`). `[Mobile Design Decision]`
- **Which practice actions update the schedule `[Mobile Design Decision]`:** All three active practice modes—**Daily Review**, **Flashcards (F3)**, and **Quick Quizzes (F4)**—update `space_repetition` upon every answered item for a saved word (matching the slides' unified `practice_result → space_repetition` update rule). Passive actions (searching, viewing Word Detail, browsing topics) never change the schedule.
- **Next due date calculation `[Mobile Design Decision]`:** Always computed from the **actual local review date `D`** using the **resulting (new) box's interval**:
  - **Success (`Remembered` / correct quiz answer):** `new_box = min(current_box + 1, 3)`, `correct_streak += 1`, `next_review_date = D + interval(new_box)`.
  - **Failure (`Forgot` / wrong quiz answer):** `new_box = 1`, `correct_streak = 0`, `next_review_date = D + 1 day`.
- **Single schedule across lists:** Enforced by `space_repetition` using `word_id` as its primary key—even if **`itinerary`** appears in both `"Travel"` and `"Exam Vocabulary"`, it appears **once** in `"Review today"` and maintains **one** box and due date.
- **All caught up state:** When 0 words are due, `"Review today"` displays `"All caught up for today!"` plus the earliest upcoming `next_review_date` (if any saved words exist).

**Acceptance Criteria (F5):**
1. **AC-F5.1 (Initial scheduling on save):** Given **`itinerary`** is not in any list on `2026-04-10`, when the learner saves **`itinerary`** to `"Travel"`, then one `space_repetition` row is created with `box_number = 1`, `correct_streak = 0`, and `next_review_date = 2026-04-11`.
2. **AC-F5.2 (Promotion & Box 3 cap):** Given **`itinerary`** is due on `2026-04-11` in Box 1, tapping `"Remembered"` moves it to Box 2 with `next_review_date = 2026-04-14`; remembering on `2026-04-14` moves it to Box 3 with `next_review_date = 2026-04-21`; remembering again on `2026-04-21` keeps it at Box 3 with `next_review_date = 2026-04-28`.
3. **AC-F5.3 (Demotion on failure):** Given **`itinerary`** is in Box 3 on `2026-04-28`, when the learner taps `"Forgot"` (or answers wrong in a Quick Quiz), then it resets to Box 1, `correct_streak = 0`, and `next_review_date = 2026-04-29`.
4. **AC-F5.4 (Deduplication across lists & overdue inclusion):** Given **`itinerary`** belongs to both `"Travel"` and `"Exam Vocabulary"` and its `next_review_date` is 2 days before today, when the learner opens `"Review today"`, **`itinerary`** appears **exactly once** in the due queue.

---

### F6. Progress and Offline Storage

**Learner capabilities:**
- View a **Home / Progress** dashboard displaying:
  1. **Words due today** (count + direct `"Review now"` button),
  2. **Words reviewed today** (distinct words reviewed today, plus secondary label for all-time distinct words reviewed / attempts),
  3. **Recent quiz scores** (up to 5 most recent completed Quick Quizzes showing list name, `correct/total`, percentage, and date).
- Close, background, or force-stop the app at any time without losing personal lists, search history, completed or answered practice results, or Leitner review dates.

**Metric & persistence rules (exact SQL formulas in [Section 5.2](#52-progress-metric-definitions)) `[Mobile Design Decision]`:**
- **Distinct words vs. attempts:** Reviewing **`itinerary`** twice on the same day (e.g., once in Flashcards and once in a Quiz) counts as **1 reviewed word** in `"Words reviewed today"` (`COUNT(DISTINCT word_id)`), while the underlying `practice_result` table preserves both attempt rows (optional secondary caption: `"X words today · Y attempts"`).
- **Reporting periods:**
  - *Words due today:* Point-in-time snapshot for `next_review_date <= current_local_date`.
  - *Words reviewed today:* Current local calendar day (`00:00:00` to `23:59:59` local time).
  - *Total words learned/reviewed (secondary):* All-time distinct words with at least one `practice_result` row.
  - *Recent quiz scores:* All-time history, limited to the 5 most recent **completed** quizzes (`practice_type = 'QUIZ' AND finished_at IS NOT NULL`).
- **Mid-session app close behavior `[Mobile Design Decision]`:**
  - Because every answered card/question commits immediately inside a Room `@Transaction`, if the learner closes the app after answering 2 of 5 cards:
    - Those 2 `practice_result` rows, their updated `space_repetition` boxes/dates, and their contribution to `"Words reviewed today"` **are saved**.
    - The 3 unanswered cards keep their previous `space_repetition` state and remain due in `"Review today"`.
    - The unfinished `practice_session` retains `finished_at = NULL` and is **excluded** from `"Recent quiz scores"` so partial/abandoned quizzes do not distort completed quiz history.
    - Reopening the app returns cleanly to the Home screen (no fragile mid-session UI restoration required).

**Acceptance Criteria (F6):**
1. **AC-F6.1 (Distinct reviewed-word counting):** Given the learner reviews **`itinerary`** in Flashcards and then answers **`itinerary`** again in a Quick Quiz on the same day, then `"Words reviewed today"` increments by **1** (not 2), while both attempt records exist in `practice_result`.
2. **AC-F6.2 (Recent quiz scores display):** Given the learner completes a 5-question Quick Quiz on `"Travel"` scoring 4 correct, then `"Recent quiz scores"` shows `"Travel — 4/5 (80%)"` with today's date at the top of the list (capped at 5 entries).
3. **AC-F6.3 (Persistence across full app restart):** Given the learner creates `"Travel"`, saves **`itinerary`**, searches `"lịch trình"`, and completes a quiz, when the app is force-closed from Android Recents and relaunched in Airplane Mode, then `"Travel"`, **`itinerary`**'s Leitner box/due date, Recent Searches, and the quiz score all remain intact.
4. **AC-F6.4 (Mid-session force-close safety):** Given a learner answers 2 of 5 questions in a Quick Quiz and force-closes the app before Question 3, when the app reopens, the 2 answered words reflect their updated Leitner boxes and count in `"Words reviewed today"`, the 3 unanswered words are untouched, and the incomplete quiz does **not** appear in `"Recent quiz scores"`.

---

## 4. Screens and Navigation

### 4.1 Minimal Screen Architecture
The app uses a single-Activity Jetpack Compose architecture with a **4-tab Bottom Navigation Bar** and **7 screens total** (plus 1 modal bottom sheet) `[Mobile Design Decision]`:

| # | Screen | Entry point | Purpose | Main actions | Navigation destinations | First-time / Empty state |
| :- | :--- | :--- | :--- | :--- | :--- | :--- |
| 1 | **Home (Progress)** *(Tab 1, start)* | App launch / Bottom tab | Daily learning hub & progress overview (F6) | Tap `"Review now"`, tap quick search bar, view due count / words reviewed / recent quiz scores, *(debug-only)* tap Demo Clock control | → **Review Today**, → **Dictionary**, → **My Lists** | `0 due today`, `0 words reviewed today`, `"No quizzes yet — save words to a list and try a Quick Quiz!"` with CTA `"Explore Dictionary"` |
| 2 | **Dictionary** *(Tab 2)* | Bottom tab / Home search bar | Bilingual search, topic browsing, recent searches (F1) | Type query, toggle `EN→VI` / `VI→EN`, tap topic chip, tap recent search, clear history, tap word result | → **Word Detail** | Before typing: shows Topic chips + `"No recent searches yet"` caption. On zero matches: `"No matching words found"` + `"Clear search"` & `"Switch direction"`. |
| 3 | **Word Detail** *(+ Save to List Sheet)* | Tap word in Dictionary or List Detail | Full dictionary entry & list assignment (F1, F2) | Read IPA/meanings/examples/topics, tap `"Save to list"` to open modal bottom sheet (check/uncheck lists or tap `"+ New list"`), view current Leitner badge (if saved) | ← Back, opens **Save to List Bottom Sheet** | If word is not in any list: button reads `"Save to list"` (unfilled bookmark) and no Leitner badge is shown. Inside sheet when 0 lists exist: `"No lists yet"` + `"+ Create your first list"`. |
| 4 | **My Lists** *(Tab 3)* | Bottom tab | Manage personal word lists (F2) | Create list (`+` FAB), rename list, delete list (confirm dialog), tap a list card showing word count | → **List Detail** | `"No word lists yet. Create a list like 'Travel' or 'Exam Vocabulary' to start saving words."` + `"Create List"` button. |
| 5 | **List Detail** | Tap list in My Lists | Inspect list words and launch list practice (F2, F3, F4) | Remove word from list, rename list, tap **`Flashcards`**, tap **`Quick Quiz`**, tap word row | → **Word Detail**, → **Practice Session** (`FLASHCARD` or `QUIZ`), ← Back | `"This list is empty. Search the dictionary to add words."` + `"Open Dictionary"` button; `Flashcards` & `Quick Quiz` buttons disabled. |
| 6 | **Review Today** *(Tab 4)* | Bottom tab / Home `"Review now"` | Leitner review queue overview (F5) | View total due count + Box 1/2/3 breakdown, preview due words, tap **`Start Daily Review`** | → **Practice Session** (`DAILY_REVIEW`), → **Word Detail** (on word tap) | If 0 saved words: `"Save words from the dictionary to start daily Leitner reviews."` If saved words exist but 0 due: `"All caught up for today! Next review: <date>."` |
| 7 | **Practice Session** *(incl. Session Summary)* | From List Detail or Review Today | Execute `FLASHCARD`, `QUIZ`, or `DAILY_REVIEW` flow & display end summary (F3, F4, F5) | *Flashcard / Daily Review:* tap card to reveal, tap `Remembered` / `Forgot`. *Quiz:* select 1 of 4 options, view feedback, tap `Next`. *Summary:* view score/counts, `Practice again`, `Done`. *Top bar:* `Exit` (confirm if in progress). | ← Back to **List Detail** or **Review Today** / **Home** | Never entered with 0 items (guarded by caller screens). If quiz dictionary guard triggers, shows inline error dialog and returns to List Detail. |

### 4.2 End-to-End Learning Path (Using `itinerary`)

```text
[Home] --(tap Dictionary tab)--> [Dictionary (EN->VI)]
  |-- type "itiner" (or switch to VI->EN & type "lich trinh")
  v
[Word Detail: "itinerary"]
  |-- tap "Save to list" -> [Save to List Sheet] -> create/select "Travel"
  |   (creates vocabulary_list_item + space_repetition: Box 1, due D+1)
  v
[My Lists] --(tap "Travel")--> [List Detail: "Travel"]
  |-- tap "Flashcards" -> [Practice Session (FLASHCARD)] -> tap card -> "Remembered" -> Summary
  |-- tap "Quick Quiz" -> [Practice Session (QUIZ)] -> choose "lịch trình chuyến đi" -> Feedback -> Summary
  v
(On next due date)
[Home ("1 word due today")] --(tap "Review now")--> [Review Today]
  |-- tap "Start Daily Review"
  v
[Practice Session (DAILY_REVIEW)] -> tap card -> "Remembered" / "Forgot" -> Summary
  v
[Home (Progress updated: 0 due today, 1 word reviewed today, recent quiz score listed)]
```

---

## 5. Learning Rules and Local Data Model

### 5.1 Leitner Spaced-Repetition Rules

#### Transition Table
Let `D` be the device's current local calendar date (`LocalDate`) when the learner answers a saved word in **Daily Review**, **Flashcards**, or **Quick Quiz**. All next due dates use the **resulting box's interval**: `Box 1 = 1 day`, `Box 2 = 3 days`, `Box 3 = 7 days`.

| Event / Current State | Outcome | New Box | `correct_streak` | Interval Used | Next Due Date (`next_review_date`) |
| :--- | :--- | :---: | :--- | :---: | :--- |
| Newly saved to 1st list | Saved | **Box 1** | `0` | 1 day (Box 1) | `D + 1 day` |
| **Box 1** | Success (`Remembered` / Quiz correct) | **Box 2** | `streak + 1` | 3 days (Box 2) | `D + 3 days` |
| **Box 1** | Failure (`Forgot` / Quiz wrong) | **Box 1** | `0` | 1 day (Box 1) | `D + 1 day` |
| **Box 2** | Success (`Remembered` / Quiz correct) | **Box 3** | `streak + 1` | 7 days (Box 3) | `D + 7 days` |
| **Box 2** | Failure (`Forgot` / Quiz wrong) | **Box 1** | `0` | 1 day (Box 1) | `D + 1 day` |
| **Box 3** | Success (`Remembered` / Quiz correct) | **Box 3** *(cap)* | `streak + 1` | 7 days (Box 3) | `D + 7 days` |
| **Box 3** | Failure (`Forgot` / Quiz wrong) | **Box 1** | `0` | 1 day (Box 1) | `D + 1 day` |

#### Worked Calendar-Date Example (`itinerary`)

| Step | Local Date (`D`) | Learner Action | Box Transition | `correct_streak` | Calculated `next_review_date` |
| :-: | :--- | :--- | :---: | :-: | :--- |
| 1 | `2026-04-10` | Saves **`itinerary`** from Dictionary to `"Travel"` | *(none)* → **Box 1** | `0` | `2026-04-11` (`+1d`) |
| 2 | `2026-04-11` | Opens `"Review today"`, taps **`Remembered`** | **Box 1 → Box 2** | `1` | `2026-04-14` (`+3d`) |
| 3 | `2026-04-14` | Opens `"Review today"`, taps **`Remembered`** | **Box 2 → Box 3** | `2` | `2026-04-21` (`+7d`) |
| 4 | `2026-04-21` | Opens `"Review today"`, taps **`Remembered`** | **Box 3 → Box 3** *(capped)* | `3` | `2026-04-28` (`+7d`) |
| 5 | `2026-04-28` | Opens `"Review today"`, taps **`Forgot`** | **Box 3 → Box 1** | `0` | `2026-04-29` (`+1d`) |
| 6 | `2026-05-01` | Missed `2026-04-29` (2 days overdue); opens `"Review today"` (still listed because `2026-04-29 <= 2026-05-01`) and taps **`Remembered`** | **Box 1 → Box 2** | `1` | `2026-05-04` (`2026-05-01 + 3d`, from actual review date) |

### 5.2 Progress Metric Definitions

Every number displayed on the Home / Progress screen is directly derivable from the Room tables in [Section 5.4](#54-local-relational-schema-11-room-entities). All date parameters (`:todayEpochDay`, `:startOfTodayMs`, `:endOfTodayMs`) are supplied by `ClockProvider` so both real dates and simulated demo dates stay consistent:

| Displayed Metric | Exact Definition | Counting Rule (Distinct vs. Attempts) | Reporting Period | Query Derivation |
| :--- | :--- | :--- | :--- | :--- |
| **Words due today** | Saved words currently due or overdue for Leitner review | Distinct saved words (1 row per saved word in `space_repetition`) | Current local date snapshot | `SELECT COUNT(*) FROM space_repetition WHERE next_review_date <= :todayEpochDay` |
| **Words reviewed today** | Words practiced at least once today across Daily Review, Flashcards, or Quick Quizzes | **Distinct words** (`itinerary` practiced twice today = `1` word) | Current local calendar day (`[startOfTodayMs, endOfTodayMs]`) | `SELECT COUNT(DISTINCT word_id) FROM practice_result WHERE answered_at BETWEEN :startOfTodayMs AND :endOfTodayMs` |
| **Today's attempts** *(secondary caption)* | Total individual flashcard/quiz/review answers recorded today | All attempts (`itinerary` practiced twice today = `2` attempts) | Current local calendar day | `SELECT COUNT(*) FROM practice_result WHERE answered_at BETWEEN :startOfTodayMs AND :endOfTodayMs` |
| **Total words reviewed** *(secondary stat)* | Cumulative words ever practiced at least once | Distinct words | All-time | `SELECT COUNT(DISTINCT word_id) FROM practice_result` |
| **Recent quiz scores** | Latest completed Quick Quiz sessions (`list_name_snapshot`, `correct_answers/total_questions`, `score%`, `finished_at`) | Completed sessions only (`finished_at IS NOT NULL`) | All-time, top 5 most recent | `SELECT * FROM practice_session WHERE practice_type = 'QUIZ' AND finished_at IS NOT NULL ORDER BY finished_at DESC LIMIT 5` |

### 5.3 Recommended Local Persistence Approach for Kotlin Android
- **Primary database — AndroidX Room (SQLite) with Kotlin Coroutines & `Flow`** `[Mobile Design Decision]`:
  - Matches the relational structure and foreign-key integrity from the Database Lab slides directly.
  - Provides compile-time SQL verification, reactive `Flow` UI updates (when a word is saved or reviewed, Home/Review counters update automatically), and `@Transaction` atomicity.
  - Supports fast unit testing using `Room.inMemoryDatabaseBuilder`.
- **Bundled dictionary seeding:** Store the initial 60–80 curated bilingual entries in `app/src/main/assets/dictionary_seed.json` and seed them inside a single Room transaction on first database creation (or versioned seed check) so the repository stays human-readable in Git and works 100% offline.
- **Lightweight preferences — Jetpack DataStore (Preferences):** Store small key-value UI preferences (last selected search direction, optional reminder time, and debug-only Demo Clock day offset).

### 5.4 Local Relational Schema (11 Room Entities)

#### A. Bundled Bilingual Dictionary (5 tables, read-only in core scope)

| Table | Columns & Keys | Constraints & Foreign Keys |
| :--- | :--- | :--- |
| **`word`** | `id` (PK, Long), `content` (TEXT), `ipa` (TEXT) | `UNIQUE(content COLLATE NOCASE)` — English headword |
| **`meaning`** | `id` (PK, Long), `word_id` (FK), `part_of_speech` (TEXT), `vietnamese_meaning` (TEXT), `normalized_vi_meaning` (TEXT), `is_primary` (INTEGER/Bool) | `word_id → word(id) ON DELETE CASCADE`; Index on `(word_id)` and `(normalized_vi_meaning)` |
| **`example`** | `id` (PK, Long), `meaning_id` (FK), `english_sentence` (TEXT), `vietnamese_translation` (TEXT, nullable) | `meaning_id → meaning(id) ON DELETE CASCADE`; Index on `(meaning_id)` |
| **`topic`** | `id` (PK, Long), `name` (TEXT) | `UNIQUE(name COLLATE NOCASE)` |
| **`word_topic`** | `word_id` (PK, FK), `topic_id` (PK, FK) | Composite PK `(word_id, topic_id)`; both FKs `ON DELETE CASCADE` |

#### B. Personal Learner Data & Offline Progress (6 tables)

| Table | Columns & Keys | Constraints & Foreign Keys |
| :--- | :--- | :--- |
| **`search_history`** | `id` (PK, auto Long), `query_text` (TEXT), `direction` (TEXT), `word_id` (FK, nullable), `searched_at` (Long epoch ms) | `direction IN ('EN_TO_VI', 'VI_TO_EN')`; `word_id → word(id) ON DELETE SET NULL`; Index on `(searched_at DESC)` |
| **`vocabulary_playlist`** | `id` (PK, auto Long), `name` (TEXT), `created_at` (Long), `updated_at` (Long) | `UNIQUE(name COLLATE NOCASE)`, `LENGTH(TRIM(name)) BETWEEN 1 AND 40` |
| **`vocabulary_list_item`** | `list_id` (PK, FK), `word_id` (PK, FK), `added_at` (Long) | Composite PK `(list_id, word_id)` prevents duplicates; both FKs `ON DELETE CASCADE` |
| **`space_repetition`** | `word_id` (PK, FK), `box_number` (Int), `next_review_date` (Long local epochDay), `last_reviewed_at` (Long, nullable), `correct_streak` (Int) | `word_id → word(id) ON DELETE CASCADE` (enforces 1 schedule per word); `CHECK(box_number BETWEEN 1 AND 3)`, `CHECK(correct_streak >= 0)`; Index on `(next_review_date)` |
| **`practice_session`** | `id` (PK, auto Long), `list_id` (FK, nullable), `list_name_snapshot` (TEXT, nullable), `practice_type` (TEXT), `total_questions` (Int), `correct_answers` (Int), `score` (Int, 0–100), `started_at` (Long), `finished_at` (Long, nullable) | `list_id → vocabulary_playlist(id) ON DELETE SET NULL`; `practice_type IN ('FLASHCARD', 'QUIZ', 'DAILY_REVIEW')`; Index on `(practice_type, finished_at DESC)` |
| **`practice_result`** | `id` (PK, auto Long), `session_id` (FK), `word_id` (FK), `self_assessment` (TEXT, nullable), `selected_option_text` (TEXT, nullable), `correct_option_text` (TEXT, nullable), `is_correct` (INTEGER/Bool), `answered_at` (Long) | `session_id → practice_session(id) ON DELETE CASCADE`; `word_id → word(id) ON DELETE CASCADE`; `self_assessment IN ('REMEMBERED', 'FORGOT') OR NULL`; Index on `(answered_at)` and `(session_id)` |

### 5.5 Consistent Answer Recording Transaction
To replace the slides' PostgreSQL triggers cleanly on Android, every graded card or quiz answer executes a single **`PracticeRepository.recordAnswer(...)`** wrapped in Room's `database.withTransaction { ... }`:

1. **Insert `practice_result`:** Save `session_id`, `word_id`, `is_correct`, `answered_at = clock.nowMillis()`, and mode-specific fields (`self_assessment` for Flashcards/Daily Review; `selected_option_text` and `correct_option_text` for Quick Quiz).
2. **Update `practice_session` summary:** Recompute `correct_answers` (increment by 1 if `is_correct`) and running `score = round(correct_answers * 100.0 / total_questions)`. If this is the final item in the session, also set `finished_at = clock.nowMillis()`.
3. **Update `space_repetition` (if the word is currently saved):** Look up `space_repetition` by `word_id`. If present, apply the transition table in [Section 5.1](#51-leitner-spaced-repetition-rules) using `clock.todayEpochDay()` to update `box_number`, `correct_streak`, `last_reviewed_at`, and `next_review_date`.
4. **Commit atomically:** If the app crashes or is killed mid-write, SQLite rolls back the entire transaction—guaranteeing `practice_result`, `practice_session`, and `space_repetition` never drift out of sync.

---

## 6. Implementation Milestones and Demo

### 6.1 Incremental Milestones (Each Testable on Phone/Emulator)

| Milestone | Scope & Deliverables | Concrete On-Device Test |
| :--- | :--- | :--- |
| **M1 — Offline Dictionary Foundation (F1)** | Set up Kotlin + Compose + Room project, implement 5 dictionary tables + `search_history`, create `dictionary_seed.json` (60–80 words including **`itinerary`**), build Dictionary & Word Detail screens. | Turn on Airplane Mode, launch app, search `itiner` (EN→VI) and `lich trinh` (VI→EN), filter `Travel`, verify Word Detail and Recent Searches persist across restart. |
| **M2 — Personal Word Lists & Initial Schedule (F2, F5 init)** | Add `vocabulary_playlist`, `vocabulary_list_item`, and `space_repetition`; build My Lists, List Detail, and `"Save to list"` bottom sheet; implement remove-from-one vs. remove-from-final-list logic. | Create `"Travel"` and `"Exam Vocabulary"`, save **`itinerary`** to both, confirm duplicate save prevention, remove from one list (schedule kept), remove from last list (schedule deleted). |
| **M3 — Flashcards & Quick Quizzes (F3, F4)** | Add `practice_session` and `practice_result`; implement atomic `recordAnswer()` transaction, Flashcard reveal-and-grade UI, and Quiz generator with distractor filtering & small-list fallbacks. | Run Flashcards and Quick Quiz on `"Travel"` (5 words) and a 1-word list; confirm reveal-before-grade, immediate feedback, unique distractors, and Session Summary score. |
| **M4 — Daily Leitner Review, Progress & Demo Clock (F5, F6)** | Build Review Today and Home/Progress screens wired to reactive Room `Flow` queries; add `ClockProvider` with debug-only `"+1 Day"` time-shift helper for testing due dates. | Advance Demo Clock `+1 day`, verify **`itinerary`** appears in `"Review today"`, grade `Remembered` → confirm Box 2 (`+3d`), force-close app mid-session & post-session, verify F6 persistence rules. |
| **M5 — Edge-Case Hardening & Testing** | Add JUnit tests for Leitner transitions, Vietnamese diacritic normalization, and quiz distractor deduplication; add Room in-memory tests for transactions and removal rules; polish empty states and rehearse demo. | Run `./gradlew testDebugUnitTest` (100% pass) and execute a timed 4-minute full rehearsal of the classroom demo script in Airplane Mode. |

### 6.2 Classroom Demo Script (3–5 Minutes, Offline)

**Pre-demo setup (before presenting):**
- Enable **Airplane Mode** on the emulator/phone to prove 100% offline operation.
- Start from a fresh app install (empty lists, seeded bundled dictionary) using a **Debug build** that exposes the **Demo Clock** control (`Simulate +1 Day`, hidden in Release builds via `BuildConfig.DEBUG`).

**Timed walkthrough:**
1. **0:00–0:45 — Bilingual Lookup & Topics (F1):**
   - Open app on **Home** (show clean first-time empty states: `0 due today`, `0 reviewed today`).
   - Switch to **Dictionary**, search `itiner` in `EN→VI`, open **`itinerary`** to show IPA `/aɪˈtɪn.ər.ər.i/`, meaning `lịch trình chuyến đi`, and example sentence.
   - Return, toggle `VI→EN`, search `lich trinh` (no diacritics) to show bidirectional lookup finds **`itinerary`**, and show **`itinerary`** in Recent Searches.
2. **0:45–1:30 — Personal Word Lists (F2):**
   - From **`itinerary`** Word Detail, tap `"Save to list"` → create `"Travel"` and save **`itinerary`** (mention it initializes Box 1, due tomorrow).
   - Browse the `Travel` topic chip and quickly save 2–3 more words (e.g., `boarding pass`, `accommodation`, `luggage`) into `"Travel"`.
   - Tap `"Save to list"` on **`itinerary`** again to show `"Travel"` is already checked (no duplicates).
3. **1:30–2:30 — Flashcards & Quick Quiz with Feedback (F3, F4):**
   - Open **My Lists → Travel**, start **Flashcards**: show **`itinerary`** front card, tap to reveal Vietnamese meaning & example, tap **`Remembered`** (moves **Box 1 → Box 2**, due `+3 days`). Finish or exit to show Summary.
   - Start **Quick Quiz** on `"Travel"`: answer **`itinerary`** correctly (moves **Box 2 → Box 3**, due `+7 days`), deliberately answer another word (e.g., `boarding pass`) wrong to show red/green immediate feedback and correct meaning (stays in Box 1, due `+1 day`), finish the quiz, and display the final score screen.
4. **2:30–3:45 — Daily Leitner Review Without Waiting a Real Day (F5):**
   - Open **Home** (show `Words reviewed today` counting distinct words and the new `"Travel"` entry in `Recent quiz scores`).
   - Open the debug **Demo Clock** menu (long-press the Home header or tap the debug clock pill) and advance the local date by **+7 days** (making **`itinerary`** in Box 3 and the other Box 1/Box 2 words due).
   - Open **Review Today** (now showing due words with Box 1/2/3 counts), tap **`Start Daily Review`**, reveal **`itinerary`** (showing its Box 3 badge), and tap **`Forgot`** to demonstrate immediate demotion from **Box 3 → Box 1** (due `+1 day`).
5. **3:45–4:30 — Offline Persistence After Reopening (F6):**
   - Force-close the app from Android Recents (still in Airplane Mode).
   - Relaunch the app: verify `"Travel"`, **`itinerary`**'s updated Box 1 schedule, Recent Searches, `Words reviewed today`, and `Recent quiz scores` are all preserved intact.

**How due reviews are demonstrated without waiting a real day `[Mobile Design Decision]`:**
- All date-dependent queries and Leitner calculations read from an injected **`ClockProvider`** interface (`todayEpochDay(): Long`, `nowMillis(): Long`) instead of calling `LocalDate.now()` directly.
- In **Release builds**, `ClockProvider` always uses the real system clock (`offsetDays = 0`).
- In **Debug builds (`BuildConfig.DEBUG`)**, a compact `"Demo Clock (+1d / +7d / Reset)"` dialog persists `demo_day_offset` in DataStore and displays a subtle banner (e.g., `Demo Date: +7d`) so instructors can see the exact simulated date as words become due and transition across Boxes 1–3.

---

## 7. Optional Features (Post-Core / Stretch Scope)

The team can complete, test, and demo **F1–F6** completely independently of both optional features below.

### 7.1 O1. Daily Reminder (Optional — Fully Offline)
- **Behavior:** Learner enables reminders and picks a local notification time (e.g., `20:00`) in a lightweight Settings sheet, persisted in Jetpack DataStore.
- **Mechanism:** Schedule a periodic daily `WorkManager` task (or exact `AlarmManager` window). When triggered, query `space_repetition` for `due_today_count > 0`; if at least 1 word is due, post a local Android notification (`"You have N words ready to review today"`) that deep-links directly into the **Review Today** tab.
- **Extra Android requirements:** Request `POST_NOTIFICATIONS` runtime permission on Android 13+ (API 33+); handle graceful opt-out without blocking core features. No backend required.

### 7.2 O2. Error Reporting and Admin Review (Optional — Requires Backend)
- **Behavior (from Deck 1 – Slides 7–8 and Deck 2 – Slides 6 & 14):**
  - **Student role:** Taps `"Report error"` on **Word Detail**, selects a category (`Incorrect pronunciation`, `Misleading meaning`, `Broken example`), enters a short description, and submits an `error_report` (`status = PENDING`).
  - **Admin role:** Signs in to an Admin view to list `PENDING` reports, inspect the flagged `word`/`meaning`, edit the dictionary entry, and mark the report `RESOLVED` or `REJECTED` (recording `reviewed_by` and `reviewed_at`).
- **New architectural dependencies introduced:**
  1. **Authentication & RBAC:** Reintroduces `user` accounts, login/session tokens, and Student vs. Admin role enforcement.
  2. **Shared Remote Storage / Backend:** Requires a centralized server + database (e.g., REST API + PostgreSQL or Firebase/Supabase) because an Admin on one device must receive reports submitted by Students on other devices.
  3. **Dictionary Sync & Versioning:** Requires a sync mechanism (versioned delta pull or remote cache refresh) so Admin corrections update students' local Room dictionary copies while preserving offline functionality and queuing offline error submissions until connectivity returns.
