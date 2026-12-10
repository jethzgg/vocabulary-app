# Implementation Plan: Android Vocabulary Core (F1–F6)

**Nhánh Git:** `main` · **Feature Spec Kit:** `001-android-vocabulary-core` · **Ngày:** 2026-12-10  
**Đầu vào:** [spec.md](spec.md) (bản tham chiếu từ [SPEC.md](../../SPEC.md)) · [research.md](research.md) · [data-model.md](data-model.md)  
**Phân công 3 thành viên:** **Nguyễn Phúc Minh (M1)** · **Vũ Duy Quang (M2)** · **Lê Nguyễn Thành (M3)** *(tên đầy đủ trong slide: Lê Nguyễn Trường Thành)*

---

## 1. Summary

Triển khai ứng dụng Android học từ vựng Anh–Việt chạy **100% offline** cho một người học cục bộ, bảo toàn quy trình từ hai bộ slide *Vocabulary Practice Website (VPW)*: tra từ song ngữ EN↔VI theo nghĩa và chủ đề (`meaning_topic`), lưu vào danh sách cá nhân (vocabulary playlists), luyện Flashcards và Quick Quiz, ôn hằng ngày theo hệ thống Leitner 3 hộp (1 / 3 / 7 ngày), và theo dõi tiến độ bền vững sau khi tắt hẳn ứng dụng.

Kế hoạch chia công việc thành **5 mốc tích hợp theo thứ tự `M1 → M2 → M3 → M4 → M5`**, thiết kế ranh giới package và hợp đồng (contracts) tách bạch để **cả 3 thành viên làm song song** mà không xung đột file:
- **Nguyễn Phúc Minh (M1):** Nền tảng Android/Gradle, khung điều hướng 4 tab, `AppDatabase` (gatekeeper đăng ký entity/migration), Room v1, `dictionary_seed.json`, và toàn bộ tính năng **F1 (Bilingual Dictionary)**.
- **Vũ Duy Quang (M2):** Danh sách cá nhân (**F2**), lịch ôn Leitner & Review Today (**F5**), bộ đồng hồ dùng chung (`ClockProvider` thật / cố định / Debug Demo Clock), và Room v2 + migration `1→2`.
- **Lê Nguyễn Thành (M3):** Flashcards (**F3**), Quick Quizzes (**F4**), giao dịch ghi đáp án nguyên tử `PracticeRepository.recordAnswer`, màn hình Progress/Home (**F6**), Room v3 + migration `2→3`, và điều phối tích hợp + chạy thử demo **M5**.

Các tính năng mở rộng (**O1: Daily Reminder**, **O2: Error Reporting & Admin Review**) nằm ngoài phạm vi lõi F1–F6 và không chặn việc hoàn thiện/demo.

---

## 2. Technical Context

| Hạng mục | Phương án chốt (theo SPEC.md §6.1 & research.md R1–R7) |
| :--- | :--- |
| **Ngôn ngữ & Build** | Kotlin `2.1.20`, Kotlin Compose plugin `2.1.20`, KSP2 `2.1.20-2.0.1`, JDK `17`, Gradle wrapper `8.9`, Android Gradle Plugin (AGP) `8.7.2`. |
| **Cấu hình Android** | 1 module `:app` (Kotlin DSL), namespace & application ID `com.group10.vocabulary`, biến thể Debug dùng `.debug` (`com.group10.vocabulary.debug`). `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`. Nghiệm thu trên emulator/thiết bị API 35. |
| **Thư viện chính** | Pin toàn bộ trong `gradle/libs.versions.toml`: Compose BOM `2025.04.00` + Material 3, Activity Compose `1.10.1`, Navigation Compose `2.8.9`, Lifecycle Runtime Compose `2.8.7`, Room `2.7.2` (+ `androidx.room` plugin export schema), DataStore Preferences `1.1.4`. |
| **Lưu trữ cục bộ** | 1 Room/SQLite database với **11 entity**, nâng cấp theo 3 phiên bản (`v1`: 6 bảng từ điển + lịch sử; `v2`: +3 bảng danh sách & lịch ôn; `v3`: +2 bảng phiên & kết quả). Xuất schema JSON vào `app/schemas/`. Preferences DataStore lưu hướng tra gần nhất và `demo_day_offset` của bản Debug. Seed 60–80 từ trong `app/src/main/assets/dictionary_seed.json`. |
| **Kiểm thử** | JUnit `4.13.2` (JVM unit tests cho chuẩn hoá tìm kiếm, chuẩn hoá tên NFC, chọn distractor quiz, chuyển hộp Leitner, tính chỉ số theo ngày). AndroidX Test Runner `1.6.2`, AndroidX Test JUnit `1.2.1`, Room Testing `2.7.2` (`MigrationTestHelper` & Room in-memory cho giao dịch và nâng cấp `1→2`, `2→3`, `1→3`). |
| **Offline & Bền vững** | Toàn bộ F1–F6 hoạt động từ lần mở đầu khi bật Airplane Mode và tắt Wi-Fi. Kiểm tra bền vững bằng Android Settings **Force stop** hoặc `adb shell am force-stop com.group10.vocabulary.debug` rồi mở lại từ launcher. |
| **Ràng buộc quy mô** | 1 hồ sơ cục bộ; 60–80 headwords thuộc ≥5 chủ đề (giữ cố định ID Travel `1001–1005`); tối đa 10 câu/quiz; giữ 15 mục Recent Searches; hiển thị tối đa 5 điểm quiz hoàn tất gần nhất; demo lớp hoàn thành trong 3–5 phút. |

---

## 3. Constitution Check

> Ghi chú trạng thái: [`.specify/memory/constitution.md`](../../.specify/memory/constitution.md) hiện là bản mẫu chưa phê chuẩn. Kiểm tra kế hoạch theo ràng buộc của [SPEC.md](../../SPEC.md) và nguyên tắc kỹ thuật chuẩn.

| Nguyên tắc | Đánh giá trước thiết kế (Pre-Phase 0) | Đánh giá sau thiết kế (Post-Phase 1) |
| :--- | :--- | :--- |
| **Đơn giản & vừa đủ (KISS / YAGNI)** | 1 module `:app`, 1 Room DB, 1 đường ghi kết quả, không đăng nhập/backend trong lõi. | **Đạt:** Toàn bộ 11 entity, 3 file contract và 7 màn hình đều ánh xạ 1–1 tới F1–F6, không có thành phần thừa. |
| **Tách ranh giới rõ giữa 3 người** | Mỗi thành viên làm chủ cụm tính năng và package độc lập. | **Đạt:** `dictionary/` (Minh), `lists/`+`review/`+`time/` (Quang), `practice/`+`progress/` (Thành); chỉ Minh giữ quyền merge `AppDatabase.kt` & `AppNavHost.kt`. |
| **An toàn dữ liệu & toàn vẹn giao dịch** | Validate seed trước khi ghi; bind tham số SQL; dùng Room `@Transaction` thay trigger PostgreSQL. | **Đạt:** Hợp đồng quy định rõ rollback seed, atomic membership+schedule, atomic `recordAnswer` với `UNIQUE(session_id, word_id)` và 1 lần đọc `ClockSnapshot`. |
| **Kiểm thử tự động & tái lập được** | Cố định `ClockProvider` và bộ xáo trộn quiz trong test; kiểm thử migration bằng schema export thật. | **Đạt:** [quickstart.md](quickstart.md) quy định rõ lệnh Gradle, fixture tách biệt (demo 3 từ vs ngắt phiên 5 từ), kiểm thử migration `1→2`, `2→3`, `1→3` và kiểm tra Release APK. |

---

## 4. Project Structure & File Ownership

### 4.1 Tài liệu thiết kế (Feature `001-android-vocabulary-core`)

```text
specs/001-android-vocabulary-core/
├── spec.md                         # Bản đặc tả chuẩn (tham chiếu từ SPEC.md)
├── plan.md                         # Kế hoạch triển khai & phân công 3 người (file này)
├── research.md                     # Quyết định kỹ thuật Phase 0 (R1–R7)
├── data-model.md                   # Lược đồ 11 Room entity, migration v1→v2→v3, chỉ số
├── contracts/
│   ├── dictionary-seed.md          # Hợp đồng JSON seed, quy tắc validate & ID 1001–1005
│   ├── repository-contracts.md     # Hợp đồng Kotlin interface/model giữa M1, M2, M3
│   └── core-ui.md                  # Hợp đồng tuyến điều hướng, 7 màn hình, sheet & Demo Clock
└── quickstart.md                   # Hướng dẫn chạy test, kiểm chứng mốc M1–M5 & kịch bản demo
```

### 4.2 Cây mã nguồn dự kiến & Quyền sở hữu theo thành viên

```text
settings.gradle.kts                                   # [Minh - M1]
build.gradle.kts                                      # [Minh - M1]
gradle.properties                                     # [Minh - M1]
gradle/libs.versions.toml                             # [Minh - M1]
gradle/wrapper/                                       # [Minh - M1]
gradlew, gradlew.bat                                  # [Minh - M1]
app/
├── build.gradle.kts                                  # [Minh - M1]
├── schemas/com.group10.vocabulary.data.AppDatabase/
│   ├── 1.json                                        # [Minh - M1]
│   ├── 2.json                                        # [Quang - M2]
│   └── 3.json                                        # [Thành - M3]
└── src/
    ├── main/
    │   ├── AndroidManifest.xml                       # [Minh - M1]
    │   ├── assets/dictionary_seed.json               # [Minh - M1]
    │   └── java/com/group10/vocabulary/
    │       ├── MainActivity.kt                       # [Minh - M1]
    │       ├── navigation/AppNavHost.kt              # [Minh - M1] (nhận route từ Quang & Thành)
    │       ├── data/
    │       │   ├── AppDatabase.kt                    # [Minh - M1 gatekeeper] (đăng ký entity/migration M2, M3)
    │       │   ├── AppContainer.kt                   # [Minh - M1 gatekeeper] (DI thủ công dùng chung)
    │       │   └── UserPreferencesStore.kt           # [Minh - M1] (direction) + [Quang - M4] (debug offset)
    │       ├── dictionary/                           # [Minh - M1] Room v1, seed importer, search, Word Detail
    │       ├── time/                                 # [Quang - M2/M4] ClockProvider, FixedClock, DebugOffsetClock
    │       ├── lists/                                # [Quang - M2] Room v2, Migration1To2, My Lists, List Detail, Save sheet
    │       ├── review/                               # [Quang - M2/M4] LeitnerEngine, ReviewRepository, Review Today, Demo Clock UI
    │       ├── practice/                             # [Thành - M3] Room v3, Migration2To3, QuizGenerator, PracticeRepository, Practice UI
    │       └── progress/                             # [Thành - M4] ProgressRepository, Home Dashboard UI
    ├── test/java/com/group10/vocabulary/
    │   ├── dictionary/                               # [Minh - M1]
    │   ├── lists/                                    # [Quang - M2]
    │   ├── review/                                   # [Quang - M2/M4]
    │   ├── time/                                     # [Quang - M2/M4]
    │   ├── practice/                                 # [Thành - M3]
    │   └── progress/                                 # [Thành - M4]
    └── androidTest/java/com/group10/vocabulary/
        ├── dictionary/                               # [Minh - M1]
        ├── lists/                                    # [Quang - M2] (Migration1To2 + membership txn)
        ├── review/                                   # [Quang - M4] (due queue + rollover)
        ├── practice/                                 # [Thành - M3] (Migration2To3, 1->3 + recordAnswer txn)
        └── integration/                              # [Thành - M5] (End-to-end F1–F6 & persistence)
```

---

## 5. Phân chia công việc 3 thành viên & Lộ trình chạy song song

### 5.1 Bảng phân công trách nhiệm tổng quát

| Thành viên | Mốc chủ trì | Tính năng | Trách nhiệm chính | Điểm bàn giao & kiểm duyệt |
| :--- | :--- | :--- | :--- | :--- |
| **Nguyễn Phúc Minh** | **M1** *(+ ghép điều hướng M4, xác minh build/F1/Release ở M5)* | **F1** + Scaffold & Shared DB/Nav | Dựng dự án Gradle/Compose/Room, tạo & kiểm định `dictionary_seed.json` (60–80 từ, 5 ID Travel `1001–1005`), Room v1, tìm kiếm EN↔VI & lọc chủ đề theo nghĩa, Recent Searches (15 mục), Word Detail, khung 4 tab & Home tối thiểu. | Bàn giao repo build sạch, `1.json`, `DictionaryRepository` và slot **Save to list** trên Word Detail. Làm gatekeeper merge đăng ký `AppDatabase.kt` và `AppNavHost.kt` cho Quang & Thành. |
| **Vũ Duy Quang** | **M2** & **M4 (phần F5)** *(+ xác minh migration/lịch ôn ở M5)* | **F2** + **F5** + `time/` | Tạo `ClockProvider` (thật / fixed / Debug offset), danh sách cá nhân (tạo/đổi tên NFC/xóa xác nhận), sheet **Save to list**, giao dịch membership + schedule, Room v2 + `Migration1To2`, hàm chuyển hộp thuần Kotlin `LeitnerEngine`, màn hình Review Today & Demo Clock Debug. | Bàn giao `ClockProvider`, `WordListRepository`, `LeitnerEngine`, `ReviewRepository`, `2.json` cho Thành dùng ở M3 & M4. Xác minh xóa danh sách có từ chung/riêng và đổi ngày/rollover ở M5. |
| **Lê Nguyễn Thành** | **M3**, **M4 (phần F6)** & **M5 (điều phối)** | **F3** + **F4** + **F6** + Tích hợp cuối | Tạo Room v3 + `Migration2To3`, `QuizGenerator` (3 tầng distractor + lọc nghĩa tương đương + guard `<2` lựa chọn), giao dịch nguyên tử `PracticeRepository.recordAnswer`, màn hình Practice Session dùng chung 3 mode (`FLASHCARD`, `QUIZ`, `DAILY_REVIEW`) + Summary, màn hình Home/Progress đầy đủ. | Bàn giao `PracticeSession` + `3.json`, nối `DAILY_REVIEW` từ Review Today, triển khai Home metrics & kiểm thử force-stop. Điều phối chạy toàn bộ suite test và tổng duyệt demo 3–5 phút ở M5. |

### 5.2 Kế hoạch làm việc song song (Giảm thời gian chờ giữa các mốc)

```text
Tuần / Nhịp 1 (M1 đang chạy):
  [Minh ]  M1 chính: Scaffold Gradle -> Room v1 -> Seed JSON -> F1 Search & Word Detail -> PR vào main
  [Quang]  Chuẩn bị song song M2: Thiết kế + JUnit test thuần cho ClockProvider, ListNameNormalizer (NFC), LeitnerEngine
  [Thành]  Chuẩn bị song song M3: Thiết kế + JUnit test thuần cho QuizOptionNormalizer, QuizGenerator (3 tầng distractor), tính điểm HALF_UP

Tuần / Nhịp 2 (Sau khi M1 merge vào main):
  [Quang]  M2 chính: Room v2 + Migration1To2 -> My Lists / List Detail / Save-to-list sheet -> PR vào main
  [Thành]  Dựng khung Practice Session UI & ViewModel theo contract (dùng fake repo) + chuẩn bị entity v3
  [Minh ]  Review & merge PR M2 vào AppDatabase/AppNavHost; hoàn thiện tinh chỉnh seed nếu có ambiguity từ test quiz của Thành

Tuần / Nhịp 3 (Sau khi M2 merge vào main):
  [Thành]  M3 chính: Room v3 + Migration2To3 -> PracticeRepository.recordAnswer -> nối Flashcards & Quick Quiz -> PR vào main
  [Quang]  M4 (phần F5): Review Today UI, hàng đợi đến hạn, Demo Clock DataStore + foreground/midnight rollover
  [Minh ]  Review & merge PR M3 vào AppDatabase/AppNavHost; kiểm tra migration 1->2->3 với schema export

Tuần / Nhịp 4 (M4 & M5):
  [Thành]  M4 (phần F6): Nối Daily Review vào Practice Session + Home Dashboard metrics + kiểm tra force-stop
  [Minh ]  Ghép hoàn chỉnh 4 tab điều hướng; kiểm tra clean build, F1 offline, và bản Release ký cục bộ không có Demo Clock
  [Cả 3 ]  M5: Chạy đủ assembleDebug + testDebugUnitTest + connectedDebugAndroidTest + diễn tập demo 3–5 phút trên API 35 (Airplane Mode)
```

### 5.3 Quy ước nhánh Git & Ranh giới tích hợp
- Mỗi thành viên làm trên nhánh feature riêng theo mốc: `feat/m1-dictionary-minh`, `feat/m2-lists-clock-quang`, `feat/m3-practice-thanh`, `feat/m4-review-quang`, `feat/m4-progress-thanh`.
- **Chỉ 1 người sửa file dùng chung tại mỗi thời điểm:** Quang và Thành gửi entity/DAO/migration và route composable độc lập; Minh review và cập nhật `AppDatabase.kt`, `AppContainer.kt`, `AppNavHost.kt` khi merge để tránh conflict.
- Mọi PR bàn giao mốc **bắt buộc đính kèm bằng chứng nghiệm thu** theo [quickstart.md](quickstart.md) (lệnh Gradle xanh + kết quả kiểm thử trên emulator API 35).

---

## 6. Chi tiết từng mốc triển khai và tiêu chí nghiệm thu

### M1 — Nền tảng Android, Room v1 & Từ điển song ngữ (F1) · **Nguyễn Phúc Minh**
1. **Dựng dự án & Build baseline:** Tạo `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, Gradle wrapper `8.9`, `app/build.gradle.kts` (`com.group10.vocabulary`, `.debug` cho Debug, `minSdk 26`, `targetSdk 35`, bật export schema Room vào `app/schemas/`), `AndroidManifest.xml`, `MainActivity.kt`.
2. **Khung điều hướng & Home tối thiểu:** Dựng `AppNavHost.kt` với 4 tab Bottom Navigation (`Home`, `Dictionary`, `My Lists`, `Review Today`); ở M1, Home hiển thị trạng thái mở đầu và nút **Open Dictionary**; 2 tab còn lại giữ placeholder nhẹ chờ M2/M4.
3. **Seed JSON & Room v1 (`dictionary/`):**
   - Tạo `app/src/main/assets/dictionary_seed.json` đúng [hợp đồng seed](contracts/dictionary-seed.md): 60–80 headwords, ≥5 chủ đề (`Travel`, `Exam Vocabulary`, v.v.), cố định ID `1001–1005` (`itinerary`, `boarding pass`, `luggage`, `accommodation`, `passport`), có `equivalentGlossesVi` cho các từ dễ trùng nghĩa trong quiz.
   - Tạo 6 entity v1 (`word`, `meaning`, `example`, `topic`, `meaning_topic`, `search_history`), xuất `app/schemas/.../1.json`.
   - Cài đặt `DictionarySeedImporter` 3 trạng thái (`Loading` / `Ready` / `Error`), validate toàn bộ JSON trước khi ghi trong 1 Room `@Transaction`; nếu lỗi thì rollback sạch và hiện **Dictionary could not be loaded** kèm nút **Retry**.
4. **Tra cứu, lọc chủ đề & lịch sử (`dictionary/`):**
   - Chuẩn hoá tìm kiếm: trim, gộp khoảng trắng, dùng SQLite `instr(...)` với tham số bind để `%`, `_`, `???` là ký tự literal; VI→EN bỏ dấu và đổi `đ → d`.
   - Xếp hạng EN→VI (exact → prefix → substring → headword → id) và VI→EN (exact gloss → substring → headword → id).
   - Lọc theo `meaning_topic` ở cấp nghĩa rồi gộp theo từ, hiển thị danh sách nghĩa khớp; trên Word Detail hiển thị toàn bộ nghĩa/từ loại/chủ đề/ví dụ và highlight nghĩa đã dẫn tới; chừa slot nút **Save to list** để M2 gắn sheet.
   - Ghi `search_history` khi mở Word Detail từ kết quả tìm kiếm, duyệt chủ đề hoặc Recent Searches (giữ 15 mục mới nhất theo `searched_at DESC, id DESC`); lưu hướng tra gần nhất vào DataStore.
5. **Bàn giao & Nghiệm thu M1:**
   - Đạt **AC-F1.1 đến AC-F1.4** trong Airplane Mode (Wi-Fi tắt).
   - Xác minh import lỗi rollback sạch + Retry thành công với fixture hợp lệ, relaunch không nhân đôi seed, lọc chủ đề đa nghĩa (1 từ có nghĩa Travel và nghĩa Education), và lịch sử tra cứu còn sau force-stop.

---

### M2 — Danh sách cá nhân, Lịch ôn khởi tạo & Đồng hồ (F2 + F5 init) · **Vũ Duy Quang**
1. **Bộ đồng hồ dùng chung (`time/`):**
   - Cài đặt `ClockProvider.snapshot(): ClockSnapshot` (gồm `instant`, `zoneId`, `epochMillis`, `localDate`, `epochDay`) cùng `SystemClockProvider` và `FixedClockProvider` cho test theo [hợp đồng repository](contracts/repository-contracts.md).
2. **Room v2 & Migration `1→2` (`lists/`):**
   - Tạo 3 entity (`vocabulary_playlist`, `vocabulary_list_item`, `space_repetition`) và `Migration1To2`, xuất `app/schemas/.../2.json`.
   - Phối hợp Minh đăng ký entity và migration vào `AppDatabase.kt`.
3. **Nghiệp vụ danh sách & giao dịch lịch (`lists/` + `review/`):**
   - Chuẩn hoá tên danh sách: trim, 1–40 Unicode code points; khóa duy nhất `name_key = NFC(lowercase(Locale.ROOT, NFC(trimmed)))` (bắt trùng `Đà Nẵng` và `đà nẵng`).
   - Giao dịch nguyên tử: lưu lần đầu tạo membership + `space_repetition(box=1, streak=0, last_reviewed_at=null, next_review_date=D+1)`; lưu trùng vào cùng danh sách giữ nguyên membership & lịch; xóa khỏi 1 danh sách giữ lịch nếu còn ở danh sách khác; xóa khỏi danh sách cuối hoặc xóa cả danh sách chụp tập từ bị ảnh hưởng trước cascade và chỉ xóa `space_repetition` của các từ không còn thuộc danh sách nào (giữ nguyên `practice_result` khi có).
   - Viết `LeitnerEngine.evaluate(currentSchedule, effectiveDate, effectiveMillis, isCorrect)` thuần Kotlin theo đúng bảng chuyển hộp SPEC.md §5.1 (chỉ đổi lịch khi `next_review_date <= D`; luyện sớm giữ nguyên box/streak/due/`last_reviewed_at`).
4. **Giao diện M2 (`lists/`):**
   - Màn hình **My Lists** (tạo, đổi tên kèm kiểm tra lỗi trùng inline, xóa có hộp thoại xác nhận, trạng thái trống có nút **Create List** và mở Dictionary).
   - Màn hình **List Detail** (xem từ, xóa từ khỏi danh sách, mở Word Detail, hiển thị 2 nút **Flashcards** và **Quick Quiz** — vô hiệu hóa kèm giải thích khi danh sách rỗng; gắn callback chờ M3).
   - Bottom sheet **Save to list** tích hợp vào nút trên Word Detail (tick/bỏ tick danh sách, tạo nhanh danh sách mới).
5. **Bàn giao & Nghiệm thu M2:**
   - Đạt **AC-F2.1 đến AC-F2.4** và phần lưu lần đầu của **AC-F5.1** với `FixedClockProvider(D)`.
   - Chạy `MigrationTestHelper` cho `1→2` xác nhận dữ liệu từ điển + `search_history` từ v1 còn nguyên ID và nội dung.

---

### M3 — Flashcards, Quick Quiz & Giao dịch ghi kết quả (F3–F4) · **Lê Nguyễn Thành**
1. **Room v3 & Migration `2→3` (`practice/`):**
   - Tạo 2 entity (`practice_session`, `practice_result` với `UNIQUE(session_id, word_id)` và `list_id` FK `ON DELETE SET NULL` + `list_name_snapshot`), viết `Migration2To3`, xuất `app/schemas/.../3.json`.
   - Phối hợp Minh đăng ký vào `AppDatabase.kt`; viết test migration `2→3` và `1→3`.
2. **Bộ sinh Quick Quiz & chuẩn hoá đáp án (`practice/`):**
   - Lấy tối đa 10 từ phân biệt từ danh sách, xáo trộn 1 lần bằng `Random` có thể inject seed cho test.
   - Chọn 1–3 distractor theo thứ tự ưu tiên: (1) nghĩa chính từ khác trong cùng danh sách → (2) nghĩa chính chia sẻ topic với nghĩa chính của từ mục tiêu (`meaning_topic`) → (3) nghĩa chính còn lại trong từ điển đóng gói.
   - Chuẩn hoá so sánh đáp án: NFC → lowercase `Locale.ROOT` → trim → gộp khoảng trắng → bỏ dấu câu cuối (**giữ nguyên dấu tiếng Việt**). Loại mọi nghĩa của từ mục tiêu, mọi mục trong `equivalent_glosses_json` và đáp án đã chọn trùng chuẩn hoá.
   - Kiểm tra toàn bộ câu trước khi tạo `practice_session`; nếu bất kỳ câu nào còn `<2` lựa chọn thì không tạo phiên, ở lại List Detail và hiện **Not enough distinct meanings to start this quiz**.
3. **Giao dịch ghi đáp án nguyên tử (`PracticeRepository.recordAnswer`):**
   - Giữ snapshot phiên trong bộ nhớ (mỗi từ tối đa 1 lần, không khôi phục sau process death).
   - Trong 1 Room `@Transaction`: (1) kiểm tra `(session_id, word_id)` — nếu đã tồn tại thì trả kết quả cũ không ghi thêm (idempotent); từ chối phiên không tồn tại / đã xong / đã bỏ; (2) đọc `ClockProvider.snapshot()` **đúng 1 lần**, chèn `practice_result`, tính lại `correct_answers`, `score` (làm tròn `HALF_UP`), đặt `finished_at` ở đáp án cuối; (3) nếu từ còn được lưu và `next_review_date <= D`, gọi `LeitnerEngine` của Quang để cập nhật `space_repetition` bằng cùng snapshot đồng hồ; lỗi ghi sẽ rollback toàn bộ.
4. **Giao diện dùng chung Practice Session & Summary (`practice/`):**
   - Một flow dùng chung cho `FLASHCARD`, `QUIZ`, và sẵn sàng cho `DAILY_REVIEW`:
     - **Flashcards:** Hiện `Card X of N`, mặt trước headword + IPA, chỉ bật **Remembered** / **Forgot** sau khi tap lật thẻ; chỉ chuyển thẻ sau khi commit thành công; lỗi ghi ở lại thẻ hiện tại với nút **Retry**; bấm **Exit** giữa chừng hiện hộp thoại xác nhận.
     - **Quick Quiz:** Hiện headword + IPA + 2–4 nút lựa chọn; sau khi chọn phải commit trước rồi mới hiện phản hồi bằng cả **text và màu**, khóa lựa chọn, yêu cầu bấm **Next** hoặc **See Results** (nếu force-stop ngay ở màn feedback câu cuối thì quiz vẫn đã hoàn tất vì `finished_at` đã commit).
     - **Session Summary:** Hiện tổng kết đúng theo từng mode (`X / N remembered` hoặc `tên danh sách — X / N (Y%)`), nút **Practice again** và **Back to list**.
5. **Bàn giao & Nghiệm thu M3:**
   - Đạt **AC-F3.1–F3.3** và **AC-F4.1–F4.4** trên 2 fixture tách biệt (danh sách 5 từ và danh sách 1 từ).
   - Xác minh duplicate tap idempotent, rollback khi lỗi ghi, luyện cùng ngày không làm đổi lịch Box 1 due `D+1`, và migration `2→3` + `1→3` bảo toàn dữ liệu M1–M2.

---

### M4 — Review Today, Demo Clock & Tiến độ Home (F5–F6) · **Vũ Duy Quang & Lê Nguyễn Thành** *(Minh ghép điều hướng)*
1. **Vũ Duy Quang (`review/` + `time/`):**
   - Hoàn thiện hàng đợi đến hạn `next_review_date <= D`, sắp xếp theo `(next_review_date ASC, box_number ASC, word_id ASC)`, tính tổng và đếm theo từng Box 1 / Box 2 / Box 3.
   - Dựng màn hình **Review Today** (tổng số từ đến hạn, phân bổ Box 1–3, danh sách xem trước mở Word Detail không ghi lịch sử tra cứu, nút **Start Daily Review** chụp snapshot danh sách ID theo đúng thứ tự; 2 trạng thái trống: chưa lưu từ nào vs **All caught up for today!** kèm ngày đến hạn kế tiếp).
   - Cài đặt `DebugOffsetClockProvider` lưu `demo_day_offset` trong DataStore (đọc xong trước khi hiển thị dữ liệu phụ thuộc ngày), nút **Demo Clock** chỉ hiện ở `BuildConfig.DEBUG` với 3 hành động: **+1 day**, **+7 days**, **Reset clock** (đặt offset về 0, giữ nguyên toàn bộ kết quả & lịch trong Room).
   - Rebind truy vấn ngày hiệu lực khi đổi ngày qua nửa đêm, đổi múi giờ/giờ hệ thống, quay lại foreground, hoặc thay đổi offset Debug.
2. **Lê Nguyễn Thành (`practice/` + `progress/`):**
   - Nối **Start Daily Review** vào `PracticeSession` với mode `DAILY_REVIEW` (hoàn tất trả về Review Today).
   - Dựng `ProgressRepository` và màn hình **Home** đầy đủ theo F6: **Words due today**, **Words reviewed today** (`COUNT(DISTINCT word_id)` trong `[startOfDay(D), startOfDay(D+1))`), tối đa 5 **Recent quiz scores** (`finished_at IS NOT NULL`, `ORDER BY finished_at DESC, id DESC`, giữ `list_name_snapshot`), cùng tùy chọn phụ **Today's attempts** và **Total words reviewed**.
   - Xác minh hành vi khi thoát/force-stop giữa phiên và ở màn feedback câu cuối.
3. **Nguyễn Phúc Minh (`navigation/`):**
   - Ghép hoàn chỉnh cả 4 tab (**Home**, **Dictionary**, **My Lists**, **Review Today**) và điều hướng qua lại mượt mà không để thừa back-stack.
4. **Nghiệm thu M4:**
   - Đạt **AC-F5.1–F5.4** và **AC-F6.1–F6.4**.
   - Dùng fixture Box 1 sạch ở ngày `D` (offset 0): bấm **+1 day** thấy `itinerary` đến hạn, chấm **Remembered** thấy lên Box 2 due `D+4`.
   - Dùng fixture 5 câu độc lập cho kiểm thử ngắt phiên F6. Xác minh bản Debug và Release tách dữ liệu (`.debug`) và Release không có Demo Clock.

---

### M5 — Tích hợp toàn diện, Kiểm thử & Diễn tập Demo · **Lê Nguyễn Thành điều phối (cùng Minh & Quang)**
1. **Phân công kiểm định chéo:**
   - **Nguyễn Phúc Minh:** Chạy clean build (`./gradlew clean :app:assembleDebug`), kiểm tra F1 offline, lắp & kiểm chứng bản `:app:assembleRelease` ký cục bộ (không có Demo Clock, dùng ngày thật).
   - **Vũ Duy Quang:** Chạy toàn bộ test migration (`1→2`, `2→3`, `1→3`), kiểm tra xóa danh sách chung/riêng, đổi ngày qua nửa đêm và Demo Clock.
   - **Lê Nguyễn Thành:** Chạy full JVM + instrumented test suite, kiểm tra F3/F4/F6, thực hiện force-stop/relaunch offline, tổng hợp báo cáo kiểm thử (API thiết bị, build variant, fixture, ngày bắt đầu, kết quả) và dẫn dắt diễn tập demo 3–5 phút.
2. **Nghiệm thu cuối (xem chi tiết tại [quickstart.md](quickstart.md)):**
   - Xanh 100% `./gradlew :app:assembleDebug :app:testDebugUnitTest` và `./gradlew :app:connectedDebugAndroidTest` trên API 35.
   - Diễn tập trôi chảy kịch bản demo 3–5 phút với Airplane Mode bật & Wi-Fi tắt: ngày `D` lưu 3 từ (`itinerary`, `boarding pass`, `luggage`) → Flashcards `3/3` → Quiz `2/3 (67%)` → **Demo Clock +1 day** → ôn 3 từ (Box 2 due `D+4`, Box 1 due `D+2`, Box 2 due `D+4`) → Force stop & mở lại giữ đủ dữ liệu.

---

## 7. Quản trị rủi ro tích hợp & Complexity Tracking

| Rủi ro | Biện pháp kiểm soát | Người chịu trách nhiệm |
| :--- | :--- | :--- |
| Xung đột merge tại `AppDatabase.kt` / `AppNavHost.kt` | Chỉ Minh sửa 2 file này khi merge PR từ Quang và Thành; mỗi feature khai báo route và DAO độc lập theo `contracts/`. | Nguyễn Phúc Minh |
| Lỗi migration Room làm mất dữ liệu từ điển hoặc lịch | Xuất schema `1.json`, `2.json`, `3.json` vào `app/schemas/` và bắt buộc chạy `MigrationTestHelper` cho tuyến `1→2`, `2→3`, `1→3`. | Vũ Duy Quang & Lê Nguyễn Thành |
| Trùng nghĩa hoặc thiếu distractor khi sinh quiz | Rà soát `dictionary_seed.json` kèm `equivalentGlossesVi` ngay từ M1; Thành viết unit test kiểm tra mọi từ trong seed đều sinh được ≥3 distractor hợp lệ. | Nguyễn Phúc Minh & Lê Nguyễn Thành |
| Lệch ngày/chỉ số khi đổi Demo Clock hoặc qua nửa đêm | Toàn bộ truy vấn ngày và `recordAnswer` dùng chung `ClockProvider.snapshot()` và rebind Flow khi đổi `effectiveEpochDay`. | Vũ Duy Quang & Lê Nguyễn Thành |

**Complexity Tracking:** Không có ngoại lệ so với kiến trúc tối giản 1 module `:app`, 1 Room database và 3 ranh giới package rõ ràng. Hai bước migration `1→2` và `2→3` là cần thiết để từng thành viên hoàn thiện và nghiệm thu độc lập theo mốc M1 → M2 → M3 mà vẫn bảo toàn dữ liệu người dùng.
