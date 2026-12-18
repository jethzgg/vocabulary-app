# Minh M4/M5 Handoff Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (in-session, verification-heavy) to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Hoàn tất phần việc còn lại của Nguyễn Phúc Minh: chốt tích hợp điều hướng 4 tab (T057), xác minh ClockProvider → DictionaryRepository (T072), clean build + audit seed + F1 offline (T060), Release build không có Demo Clock (T064), cập nhật `tasks.md` kèm bằng chứng.

**Architecture:** Làm trên nhánh mới `feat/m4-nav-minh` tạo từ `origin/feat/m4-progress-thanh` (nhánh này đã chứa `origin/main` + M4 Progress/Home/Daily Review + T073). Không sửa `main` local, không merge, không push. `AppNavHost`/`MainActivity` trên nhánh này đã truyền đủ 4 repository; công việc của Minh chủ yếu là audit + bằng chứng nghiệm thu, chỉ sửa code khi phát hiện lệch hợp đồng.

**Tech Stack:** Android/Kotlin 2.1.20, Compose M3, Room v3, Gradle wrapper 8.9, JDK 17 (`/Users/binhthuy/Library/Java/JavaVirtualMachines/jbr-17.0.14/Contents/Home`), Android SDK `/Users/binhthuy/Library/Android/sdk`, AVD `Medium_Phone` (API 37).

**Spec:** `specs/001-android-vocabulary-core/spec.md`, `plan.md` §6 (M4/M5), `tasks.md` T057/T060/T064/T072, `contracts/core-ui.md` §1–§3, `quickstart.md` §2–§4.

## Global Constraints

- Build bằng `JAVA_HOME=/Users/binhthuy/Library/Java/JavaVirtualMachines/jbr-17.0.14/Contents/Home` và `ANDROID_HOME=/Users/binhthuy/Library/Android/sdk`; tạo `local.properties` (đã gitignore) nếu Gradle báo thiếu SDK.
- Không merge vào `main`, không push; keystore Release đặt **ngoài repo** (`~/.android/`), không commit mật khẩu/keystore.
- Commit theo Conventional Commits (`feat`, `fix`, `test`, `docs`, `chore`).
- Mọi checkbox `[X]` trong `tasks.md` phải kèm bằng chứng chạy thật; phần nào không chạy được ghi rõ `Not verified` thay vì đánh dấu xong.
- Giữ thay đổi code tối thiểu: không xóa `FallbackHomeScreen`/`PlaceholderScreen` nếu `DictionaryRecoveryTest` còn phụ thuộc `AppNavHost(model)`.

## Review Focus

- **JDK/SDK mặc định sai:** `java` mặc định là 25, Gradle 8.9 cần JDK 17 → mọi lệnh Gradle phải set `JAVA_HOME` tường minh (Task 1).
- **F1 offline chỉ là khẳng định nếu chưa chạy:** bằng chứng chấp nhận = instrumented test dictionary chạy khi Airplane Mode bật; nếu emulator không boot được thì ghi `Not verified` (Task 3).
- **Demo Clock lọt vào Release:** kiểm tra cả `BuildConfig.DEBUG=false` trong generated source lẫn UI dump không chứa chuỗi `Demo Clock` (Task 4).
- **Relaunch không về Home:** force-stop rồi mở lại phải thấy Home, không khôi phục phiên luyện dang dở (Task 2).
- **Đánh dấu task quá tay:** T059/T061–T066/T067–T071 thuộc người khác hoặc chưa có bằng chứng → giữ nguyên `[ ]` (Task 6).

---

### Task 1: Nhánh tích hợp + môi trường + baseline build

**Files:**
- Create: `local.properties` (gitignored, không commit)
- Branch: `feat/m4-nav-minh` từ `origin/feat/m4-progress-thanh`

**Interfaces:**
- Consumes: `origin/feat/m4-progress-thanh` (đã chứa `origin/main`, DB v3, `progress/`, `review/`, `practice/`, `lists/`, `time/`).
- Produces: cây làm việc build được, là nền cho Task 2–6.

- [ ] **Step 1: Tạo nhánh và `local.properties`**

```bash
git switch -c feat/m4-nav-minh origin/feat/m4-progress-thanh
printf 'sdk.dir=/Users/binhthuy/Library/Android/sdk\n' > local.properties
git status --short   # kỳ vọng sạch (local.properties bị ignore)
```

- [ ] **Step 2: Baseline build + unit test (RED nếu fail)**

```bash
export JAVA_HOME=/Users/binhthuy/Library/Java/JavaVirtualMachines/jbr-17.0.14/Contents/Home
export ANDROID_HOME=/Users/binhthuy/Library/Android/sdk
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Expected: `BUILD SUCCESSFUL`, 0 test fail. Nếu fail: dừng, đọc stack trace, sửa theo `systematic-debugging` trước khi sang Task 2 (không vá mù).

- [ ] **Step 3: Ghi baseline vào evidence file** — `docs/verification/2026-12-17-m5-minh.md`: lệnh, exit code, số test pass/fail lấy từ `app/build/reports/tests/testDebugUnitTest/index.html` hoặc `app/build/test-results/testDebugUnitTest/*.xml`.

### Task 2: T057 — Audit & chốt điều hướng 4 tab

**Files:**
- Review: `app/src/main/java/com/group10/vocabulary/navigation/AppNavHost.kt`, `app/src/main/java/com/group10/vocabulary/MainActivity.kt`
- Modify (chỉ khi có gap): 2 file trên
- Test: `app/src/androidTest/java/com/group10/vocabulary/integration/DailyReviewAndHomeJourneyTest.kt`, `dictionary/DictionaryRecoveryTest.kt`

**Interfaces:**
- Consumes: `AppContainer.wordLists/review/practice/progress/debugClock`, `HomeScreen(viewModel, onOpenDictionary, onOpenLists, onOpenReview, debugClock)`.
- Produces: checklist T057 có/không gap; nếu sửa route thì giữ nguyên helper `wordDetailRoute`, `listDetailRoute`, `practiceFlashcardRoute`, `practiceQuizRoute`, `practiceDailyReviewRoute`.

- [ ] **Step 1: Audit 6 điểm theo `contracts/core-ui.md` §1/§3** — ghi kết quả từng mục vào evidence:
  1. `MainActivity` truyền đủ `wordLists`, `review`, `practice`, `progress`, `debugClock`.
  2. `NavHost(navigation, Tab.HOME.route, ...)` → start destination Home.
  3. Bottom bar chỉ render khi `currentRoute` thuộc 4 tab (ẩn ở `word_detail`, `list_detail`, `practice`).
  4. `openTab` dùng `popUpTo(findStartDestination) { saveState = true }` + `launchSingleTop` + `restoreState` (không chồng back-stack).
  5. Word Detail mở từ List Detail/Review Today không ghi `search_history` (chỉ Dictionary ghi qua `recordWordOpened`).
  6. Practice kết thúc gọi `onReturnToOrigin` → `popBackStack()` về List Detail/Review.

- [ ] **Step 2: Nếu có gap → sửa tối thiểu rồi chạy lại Task 1 Step 2**; nếu không có gap thì không đổi code (ghi rõ "no code change needed").

- [ ] **Step 3: Chạy instrumented test điều hướng (GREEN khi 0 fail)**

```bash
# boot AVD Medium_Phone (API 37) bằng $ANDROID_HOME/emulator/emulator, chờ sys.boot_completed=1
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.group10.vocabulary.integration.DailyReviewAndHomeJourneyTest
```

Expected: 1 test pass. Nếu emulator không boot được: ghi `Not verified (no emulator)`, không đánh dấu bằng test này.

- [ ] **Step 4: Kiểm tra force-stop → Home**

```bash
adb shell am force-stop com.group10.vocabulary.debug
adb shell monkey -p com.group10.vocabulary.debug -c android.intent.category.LAUNCHER 1
adb shell uiautomator dump /sdcard/home.xml && adb shell cat /sdcard/home.xml
```

Expected: UI dump có `Home`/`due`/`reviewed`, không có `Card X of N`/`Question X of N`.

### Task 3: T060 — Clean build, audit seed, F1 offline

**Files:**
- Review: `app/src/main/assets/dictionary_seed.json`
- Test: `app/src/test/java/com/group10/vocabulary/practice/QuizGeneratorTest.kt`, `dictionary/DictionarySeedValidatorTest.kt`

**Interfaces:**
- Consumes: `QuizGeneratorTest.bundledDictionarySeedSupportsFourOptionQuizForEveryWord` (đã kiểm mọi từ trong seed sinh 4 option).
- Produces: log clean build + số liệu seed + kết quả offline.

- [ ] **Step 1: Clean build + unit test**

```bash
./gradlew clean :app:assembleDebug :app:testDebugUnitTest
```

Expected: `BUILD SUCCESSFUL`, 0 fail (bao gồm seed validator + quiz generator).

- [ ] **Step 2: Audit seed bằng dữ liệu thật**

```bash
python3 - <<'PY'
import json
d = json.load(open('app/src/main/assets/dictionary_seed.json'))
print('words:', len(d['words']), '| topics:', len(d['topics']))
print('demo ids:', [w['id'] for w in d['words'] if 1001 <= w['id'] <= 1005])
PY
```

Expected: `words: 60` (trong 60–80), `topics: 6` (≥5), demo ids `1001..1005`.

- [ ] **Step 3: F1 offline trên emulator** — bật Airplane Mode + tắt Wi-Fi (`settings put global airplane_mode_on 1` + broadcast, `svc wifi disable`), cài Debug, rồi chạy test dictionary:

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.group10.vocabulary.dictionary.DictionaryDatabaseTest
```

Expected: toàn bộ test pass khi máy đang offline (chứng minh tra `itiner`, `lịch trình`, `lich trinh`, wildcard `%`/`_`/`???`, lọc topic, giữ 15 history không cần mạng). Tắt Airplane Mode sau khi xong. Nếu không chạy được: `Not verified`.

### Task 4: T064 — Release build, ký cục bộ, không có Demo Clock

**Files:**
- Review: `app/build/generated/source/buildConfig/release/com/group10/vocabulary/BuildConfig.java`
- Keystore (ngoài repo): `~/.android/vocabulary-release.jks`

**Interfaces:**
- Consumes: `AppContainer.debugClock = if (BuildConfig.DEBUG) ... else null`, `HomeScreen`/`AppNavHost` gate `BuildConfig.DEBUG && debugClock != null`.
- Produces: `app-release-signed.apk` + log kiểm tra.

- [ ] **Step 1: Build Release**

```bash
./gradlew :app:assembleRelease
grep DEBUG app/build/generated/source/buildConfig/release/com/group10/vocabulary/BuildConfig.java
ls -l app/build/outputs/apk/release/
```

Expected: `BUILD SUCCESSFUL`, `DEBUG = false`, có `app-release-unsigned.apk`.

- [ ] **Step 2: Ký và cài lên emulator** — tạo keystore ngoài repo (nếu chưa có), ký bằng `$ANDROID_HOME/build-tools/36.0.0/apksigner`, `adb install -r`, mở `com.group10.vocabulary/.MainActivity`.

- [ ] **Step 3: Kiểm chứng Release**

```bash
adb shell uiautomator dump /sdcard/release.xml && adb shell cat /sdcard/release.xml | grep -c "Demo Clock"   # kỳ vọng 0
adb shell date          # đối chiếu "Date: ..." trên Home = ngày thật
adb shell pm list packages | grep vocabulary   # com.group10.vocabulary tách com.group10.vocabulary.debug
```

Expected: không có `Demo Clock`, Home dùng ngày thiết bị thật, package Release/Debug tách dữ liệu. Nếu emulator không có: chỉ claim Step 1, phần còn lại `Not verified`.

### Task 5: T072 — Xác minh ClockProvider → DictionaryRepository

**Files:**
- Review: `app/src/main/java/com/group10/vocabulary/data/AppContainer.kt`
- Test: `app/src/androidTest/java/com/group10/vocabulary/dictionary/DictionaryDatabaseTest.kt`

**Interfaces:**
- Consumes: `DictionaryRepository(database, nowMillis: () -> Long)`, `AppContainer.clock: ClockProvider`.
- Produces: bằng chứng `recordWordOpened` ghi `searched_at` từ clock inject, không dùng `System.currentTimeMillis` mặc định ở production.

- [ ] **Step 1: Kiểm tra wiring** — `AppContainer.kt` phải có `DictionaryRepository(database) { clock.snapshot().epochMillis }`; ghi dòng code vào evidence.

- [ ] **Step 2: Thêm assertion test (RED → GREEN)**

Trong `DictionaryDatabaseTest`, thêm test `recordWordOpenedUsesInjectedClock`: dựng `DictionaryRepository(database, nowMillis = { 123_456L })`, `seed()`, `recordWordOpened(1001L, EN_TO_VI, null)`, assert `observeRecentSearches().first().single().searchedAt == 123_456L` (dùng đúng tên field trong `SearchHistoryItem`).

- [ ] **Step 3: Chạy test**

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.group10.vocabulary.dictionary.DictionaryDatabaseTest
```

Expected: test mới pass; nếu không chạy được emulator thì giữ test trong commit nhưng ghi `Not verified` cho lần chạy.

### Task 6: Cập nhật `tasks.md`, evidence, commit

**Files:**
- Modify: `specs/001-android-vocabulary-core/tasks.md`
- Create/Modify: `docs/verification/2026-12-17-m5-minh.md`

**Interfaces:**
- Consumes: log Task 1–5.
- Produces: trạng thái task khớp bằng chứng; nhánh sẵn sàng để Minh review/merge.

- [ ] **Step 1: Tick chỉ các task có bằng chứng** — `T057`, `T060`, `T064`, `T072` (và `T073` đã được tick sẵn trên nhánh). Nếu một phần của T060/T064 chỉ `Not verified`, ghi chú ngay trong evidence và **không** tick phần chưa chứng minh (hoặc tick kèm ghi chú giới hạn, thống nhất với Minh).
- [ ] **Step 2: Không động vào** `T059`, `T061–T063`, `T065–T071` (của Quang/Thành hoặc cần demo đầy đủ).
- [ ] **Step 3: Commit từng phần** — `test: cover injected clock in dictionary history` (Task 5), `docs: record Minh M4/M5 verification evidence` (tasks.md + evidence + plan file nếu muốn giữ).
- [ ] **Step 4: Review bằng subagent read-only** theo `requesting-code-review`: diff `origin/feat/m4-progress-thanh...HEAD`, yêu cầu dừng khi 0 CRITICAL/0 HIGH; sửa và review lại nếu có.
- [ ] **Step 5: Bàn giao** — báo nhánh, lệnh đã chạy, pass/fail, phần `Not verified`; **không** merge/push, hỏi Minh muốn merge vào `main` hay mở PR.

## Self-Review

- Spec coverage: T057 (Task 2), T060 (Task 3), T064 (Task 4), T072 (Task 5), cập nhật task/evidence (Task 6); T024/T034/T073 đã xong trên nhánh nền nên không lặp lại.
- Step scan: mỗi bước có lệnh hoặc tiêu chí kiểm chứng; các bước không chạy được đều có nhánh `Not verified` thay vì claim sai.
- Type consistency: `nowMillis: () -> Long`, `SearchHistoryItem.searchedAt`, `ClockProvider.snapshot().epochMillis` dùng thống nhất với code hiện có (tên field `searchedAt` cần đối chiếu `DictionaryModels.kt` khi viết test).
- Proportion: kế hoạch chủ yếu là lệnh kiểm chứng vì phần code của M4 đã có trên nhánh nền.
