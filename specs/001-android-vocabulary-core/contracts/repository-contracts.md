# Contract: Repository, Domain & Clock Boundaries (M1 ↔ M2 ↔ M3)

**Tham chiếu:** [spec.md](../spec.md) §5 · [plan.md](../plan.md) §5 · [data-model.md](../data-model.md)  
**Mục đích:** Khóa chữ ký API và dữ liệu trao đổi giữa 3 thành viên để Quang (M2) và Thành (M3) viết logic & test song song mà không cần chờ xong toàn bộ mốc trước.

---

## 1. M1 — Ranh giới do Nguyễn Phúc Minh cung cấp (`dictionary/`, `data/`)

### 1.1 `DictionarySeedState` & `DictionaryInitializer`
- Trạng thái khởi tạo từ điển: `Loading`, `Ready`, `Error(message: String)`.
- `ensureLoaded()`: suspend idempotent; thực thi [hợp đồng seed](dictionary-seed.md).
- `retry()`: xóa trạng thái lỗi và chạy lại `ensureLoaded()`.

### 1.2 `DictionaryRepository`
- `observeTopics(): Flow<List<TopicItem>>` — danh sách chủ đề sắp theo tên.
- `search(query: String, direction: SearchDirection, topicId: Long?): Flow<List<DictionarySearchResult>>`
  - `SearchDirection`: `EN_TO_VI`, `VI_TO_EN`.
  - Mỗi `DictionarySearchResult` gồm: `wordId`, `headword`, `ipa`, `matchingMeaningIds: List<Long>`, `matchingGlossesVi: List<String>`.
  - Mỗi từ xuất hiện tối đa 1 lần; chỉ liệt kê các nghĩa khớp (bao gồm bộ lọc `meaning_topic` khi `topicId != null`).
- `getWordDetail(wordId: Long): Flow<WordDetail?>` — trả về `word` + toàn bộ `meanings` (kèm `partOfSpeech`, `topics`, `examples`, `isPrimary`, `equivalentGlossesVi`).
- `recordWordOpened(wordId: Long, direction: SearchDirection, queryText: String?)`: ghi 1 dòng `search_history` với `ClockProvider.snapshot().epochMillis` và cắt giữ tối đa 15 dòng mới nhất (`searched_at DESC, id DESC`).
- `observeRecentSearches(): Flow<List<SearchHistoryItem>>` — tối đa 15 mục mới nhất.
- `clearSearchHistory()`: chỉ xóa bảng `search_history`.
- **Hàm nội bộ phục vụ M3 QuizGenerator:**
  - `getQuizWordData(wordIds: List<Long>): List<QuizWordSeed>` — trả về nghĩa chính, toàn bộ nghĩa phụ, `equivalentGlossesVi` và `primaryTopicIds`.
  - `getAllPrimaryMeanings(): List<PrimaryMeaningCandidate>` — trả về tất cả nghĩa chính trong từ điển kèm `wordId` và `topicIds` để lọc 3 tầng distractor.

### 1.3 `AppDatabase` & `AppContainer` (Gatekeeper: Nguyễn Phúc Minh)
- Giữ phiên bản DB tăng dần `1 → 2 → 3` với `exportSchema = true`.
- Chấp nhận DAO & migration do Quang (`Migration1To2`) và Thành (`Migration2To3`) bàn giao.

---

## 2. M2 & M4(F5) — Ranh giới do Vũ Duy Quang cung cấp (`time/`, `lists/`, `review/`)

### 2.1 `ClockProvider` (`time/`)
```kotlin
data class ClockSnapshot(
    val epochMillis: Long,
    val zoneId: ZoneId,
    val localDate: LocalDate,
    val epochDay: Long,
    val startOfDayMillis: Long,      // inclusive: [startOfDay, nextDayStart)
    val nextDayStartMillis: Long     // exclusive
)

interface ClockProvider {
    fun snapshot(): ClockSnapshot
    fun observeDayKey(): Flow<Long>  // phát lại khi rollover nửa đêm, đổi múi giờ, foreground hoặc đổi Debug offset
}
```
- **M2 cung cấp:** `SystemClockProvider` (offset = 0) và `FixedClockProvider(instant, zoneId)` cho unit/instrumented tests.
- **M4 bổ sung:** `DebugOffsetClockProvider` đọc/ghi `demo_day_offset` trong Preferences DataStore (chỉ dùng trong `BuildConfig.DEBUG`; Release luôn khóa offset = 0). Các thao tác: `advanceDays(days: Long)` (`+1`, `+7`) và `resetOffset()` (đặt về `0`, không xóa Room).

### 2.2 `WordListRepository` (`lists/`)
- `observeLists(): Flow<List<WordListSummary>>` (`id`, `name`, `wordCount`, `updatedAt`).
- `observeListDetail(listId: Long): Flow<WordListDetail?>` (`id`, `name`, danh sách từ thành viên).
- `observeListMembershipForWord(wordId: Long): Flow<List<ListMembershipToggle>>` (dùng cho sheet **Save to list** trên Word Detail).
- `createList(rawName: String): Result<Long>` — validate trim `1..40` Unicode code points, kiểm tra trùng `name_key` (`NFC -> lowercase(Locale.ROOT) -> NFC`).
- `renameList(listId: Long, rawName: String): Result<Unit>` — cùng quy tắc validate & kiểm tra trùng; không sửa `practice_session.list_name_snapshot`.
- `addWordToList(listId: Long, wordId: Long): SaveWordOutcome` (`ADDED_NEW_SCHEDULE`, `ADDED_EXISTING_SCHEDULE`, `ALREADY_IN_LIST`) — chạy trong 1 Room `@Transaction`, lấy ngày từ `ClockProvider.snapshot()`, tạo `space_repetition(box=1, streak=0, lastReviewedAt=null, due=D+1)` nếu là lần lưu đầu tiên.
- `removeWordFromList(listId: Long, wordId: Long)` — trong 1 Room `@Transaction`, xóa `(list_id, word_id)`; nếu từ còn 0 membership thì xóa `space_repetition(word_id)` (giữ `practice_result`).
- `deleteList(listId: Long)` — trong 1 Room `@Transaction`, chụp danh sách `wordId` thuộc list trước khi cascade xóa list, rồi xóa `space_repetition` cho mọi `wordId` không còn trong `vocabulary_list_item`.

### 2.3 `LeitnerEngine` & `ReviewRepository` (`review/`)
- **Hàm thuần Kotlin (dùng chung trong M3 `recordAnswer`):**
  ```kotlin
  data class ScheduleTransition(
      val updated: Boolean,
      val boxNumber: Int,
      val correctStreak: Int,
      val nextReviewDate: Long,
      val lastReviewedAt: Long?
  )
  ```
  - Quy tắc: nếu `current.nextReviewDate > snapshot.epochDay` → trả `updated = false`, giữ nguyên toàn bộ trường.
  - Nếu `current.nextReviewDate <= snapshot.epochDay`:
    - `isCorrect == true`: `newBox = minOf(current.boxNumber + 1, 3)`, `streak = current.correctStreak + 1`, `interval = when(newBox) { 1 -> 1L; 2 -> 3L; else -> 7L }`, `due = snapshot.epochDay + interval`, `lastReviewedAt = snapshot.epochMillis`.
    - `isCorrect == false`: `newBox = 1`, `streak = 0`, `due = snapshot.epochDay + 1L`, `lastReviewedAt = snapshot.epochMillis`.
- **`ReviewRepository`:**
  - `observeDueSummary(): Flow<DueReviewSummary>` — tổng số từ đến hạn, đếm Box 1 / Box 2 / Box 3, danh sách từ đến hạn theo thứ tự `(next_review_date ASC, box_number ASC, word_id ASC)`, tổng số từ đã lưu, và `nextUpcomingReviewDate: Long?`.
  - `snapshotDueWordIds(): List<Long>` — chụp đúng thứ tự hàng đợi khi bấm **Start Daily Review**.

---

## 3. M3 & M4(F6) — Ranh giới do Lê Nguyễn Thành cung cấp (`practice/`, `progress/`)

### 3.1 `QuizGenerator` (`practice/`)
- Đầu vào: `listWordIds: List<Long>`, `dictionaryRepo`, `random: Random = Random.Default`.
- Rút tối đa `10` từ phân biệt, xáo trộn 1 lần; chọn `1..3` distractor theo 3 tầng ưu tiên F4, lọc bằng chuẩn hoá giữ dấu tiếng Việt (`NFC -> lowercase(Locale.ROOT) -> trim -> collapseSpaces -> stripTrailingPunctuation`).
- Đầu ra: `QuizGenerationResult.Success(questions: List<QuizQuestionSnapshot>)` hoặc `QuizGenerationResult.InsufficientDistinctMeanings`.

### 3.2 `PracticeRepository` (`practice/`)
- `startFlashcardSession(listId: Long): Result<ActivePracticeSession>`
- `startQuizSession(listId: Long, random: Random = Random.Default): StartQuizResult` (`Started(session)`, `EmptyList`, `InsufficientDistinctMeanings`) — chỉ tạo dòng `practice_session` sau khi mọi câu đã pass kiểm tra ≥2 lựa chọn.
- `startDailyReviewSession(orderedDueWordIds: List<Long>): Result<ActivePracticeSession>`
- `recordAnswer(sessionId: Long, wordId: Long, answer: PracticeAnswer): RecordAnswerResult`
  - `PracticeAnswer`: `FlashcardGrade(assessment: SelfAssessment)` (`REMEMBERED` | `FORGOT`) hoặc `QuizChoice(selectedOptionText: String, correctOptionText: String, isCorrect: Boolean)`.
  - Chạy trong 1 Room `@Transaction`: kiểm tra idempotent theo `(session_id, word_id)`, đọc `ClockProvider.snapshot()` đúng 1 lần, chèn `practice_result`, cập nhật `practice_session` (`correct_answers`, `score` làm tròn `HALF_UP`, đặt `finished_at` ở đáp án cuối), gọi `LeitnerEngine` cập nhật `space_repetition` nếu từ còn lưu và đến hạn.
- `abandonSession(sessionId: Long)`: hủy snapshot bộ nhớ đang chạy khi người dùng xác nhận **Exit**, giữ nguyên mọi kết quả đã commit và để `finished_at = null`.

### 3.3 `ProgressRepository` (`progress/`)
- `observeHomeProgress(): Flow<HomeProgressState>` — tự động rebind theo `ClockProvider.observeDayKey()`:
  - `effectiveDate: LocalDate`
  - `wordsDueToday: Int`
  - `wordsReviewedToday: Int` (`COUNT(DISTINCT word_id)` trong `[startOfDayMillis, nextDayStartMillis)`)
  - `todayAttempts: Int` (tùy chọn hiển thị phụ)
  - `totalWordsReviewed: Int` (tùy chọn hiển thị phụ)
  - `recentQuizScores: List<CompletedQuizScore>` (tối đa 5, `finished_at IS NOT NULL`, `ORDER BY finished_at DESC, id DESC`, đọc `list_name_snapshot`)
