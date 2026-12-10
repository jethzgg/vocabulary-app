# Phase 0 Research — Android Vocabulary Core

**Ngày** 2026-12-10 · **Phạm vi** F1–F6, theo [đặc tả](spec.md) và [kế hoạch](plan.md)

## R1 — Bộ công cụ và biến thể Android

- **Quyết định** Giữ bộ phiên bản trong spec. AGP 8.7.2, Gradle 8.9, JDK 17, Kotlin/Compose compiler 2.1.20, KSP2 2.1.20-2.0.1, Room 2.7.2 và SDK 35. Dùng `:app` và Debug ID `com.group10.vocabulary.debug`. Bật `androidx.room` cùng phiên bản Room để export `app/schemas/`.
- **Lý do** Tài liệu AGP và Kotlin xác nhận các phiên bản chính nằm trong phạm vi tương thích. Bản BOM và thư viện AndroidX đã kiểm tra có artifact công bố cho baseline này. Cặp Debug/Release tách không gian lưu trữ để mô phỏng ngày không ảnh hưởng dữ liệu Release. Kiểm tra tài liệu và artifact chưa thay thế clean build trong M1.
- **Phương án đã xét** Dùng bộ phiên bản mới hơn hoặc rolling dependencies sẽ thêm việc xác nhận tương thích. Dùng nhiều module hoặc backend không phục vụ mốc MVP hiện tại.

[AGP 8.7](https://developer.android.com/build/releases/agp-8-7-0-release-notes) ·
[Kotlin/Gradle compatibility](https://kotlinlang.org/docs/gradle-configure-project.html#apply-the-plugin) ·
[Compose compiler plugin](https://kotlinlang.org/docs/compose-compiler-migration-guide.html) ·
[KSP2 release](https://github.com/google/ksp/releases/tag/2.1.20-2.0.1) ·
[Room 2.7.2](https://developer.android.com/jetpack/androidx/releases/room#2.7.2) ·
[Compose BOM POM](https://dl.google.com/dl/android/maven2/androidx/compose/compose-bom/2025.04.00/compose-bom-2025.04.00.pom) ·
[Build variants](https://developer.android.com/build/build-variants)

## R2 — Import từ điển và mở ứng dụng offline

- **Quyết định** Dùng JSON phiên bản 1 trong APK và ba trạng thái `Loading`, `Ready`, `Error`. Kiểm tra hợp đồng seed trước khi ghi. Trong giao dịch, kiểm tra lại từ điển đã được import hay chưa, rồi ghi các bảng cha trước bảng con. Khi đã có hàng trong `word`, dùng dữ liệu hiện có. Import nguyên khối và dictionary tĩnh trong phạm vi này bảo đảm dấu hiệu đó có nghĩa.
- **Lý do** Một lần ghi lỗi có thể rollback toàn bộ từ điển. Retry dùng lại đúng đường xử lý. Tách ca dữ liệu không hợp lệ trước khi ghi khỏi ca lỗi phát sinh sau một lần ghi trong transaction. Test Retry có thể thay fixture lỗi bằng fixture hợp lệ qua nguồn test, còn asset trong APK đã cài là bất biến.
- **Phương án đã xét** Đóng gói SQLite tạo sẵn giảm thời gian import nhưng mất hợp đồng JSON dễ xem và test. Tải seed từ server xung đột với yêu cầu mở lần đầu offline.

[Data source offline-first](https://developer.android.com/topic/architecture/data-layer/offline-first) ·
[Room transaction API](https://developer.android.com/reference/kotlin/androidx/room/package-summary) ·
[Room database builder](https://developer.android.com/reference/kotlin/androidx/room/RoomDatabase.Builder)

## R3 — Bảo toàn dữ liệu qua M2 và M3

- **Quyết định** Export schema v1, v2, v3. Dùng migration tường minh 1→2 và 2→3. Kiểm tra từng bước và cả 1→3 qua builder thật, so sánh dữ liệu và IDs đã đặt trong phiên bản nguồn. Lưu và xóa membership cùng lịch ôn trong một transaction. Xóa danh sách giữ các từ còn membership ở danh sách khác, giữ lịch sử, và làm rỗng `practice_session.list_id` theo FK.
- **Lý do** Migration chỉ bổ sung bảng và chỉ mục tại các mốc mới, nên có thể kiểm tra việc giữ nguyên dữ liệu từ điển, lịch tra cứu và lịch ôn. Composite key, FK và phương án kiểm tra membership cuối cùng giữ tính nhất quán với cấu trúc trong slide.
- **Phương án đã xét** Tạo đủ bảng v3 ngay từ M1 sẽ gắn mốc nền với hai phần chưa sẵn sàng. Xóa và tạo lại database làm mất dữ liệu kiểm thử đã tích lũy.

[Room migrations và kiểm thử](https://developer.android.com/training/data-storage/room/migrating-db-versions) ·
[MigrationTestHelper](https://developer.android.com/reference/kotlin/androidx/room/testing/MigrationTestHelper) ·
[SQLite foreign key actions](https://www.sqlite.org/foreignkeys.html#fk_actions)

## R4 — Tra cứu, tên danh sách và quiz

- **Quyết định** Dùng truy vấn Room với tham số bind và `instr(key, query)` để tìm chuỗi literal, xếp hạng theo F1. Lọc theo `meaning_topic` trước khi gộp theo từ. Bản ghi history mở Word Detail theo word ID, dùng phần hiển thị không làm nổi bật nghĩa cụ thể khi history không có ngữ cảnh nghĩa. Tên danh sách dùng NFC, lowercase `Locale.ROOT`, rồi NFC lần nữa và unique key trong DB. Quiz dùng nhóm distractor theo thứ tự F4, lọc nghĩa đúng theo dữ liệu đã duyệt, và từ chối tạo phiên nếu một câu được chọn còn dưới hai lựa chọn.
- **Lý do** Từ điển nhỏ theo spec. Chuẩn hoá trong Kotlin làm rõ hành vi Unicode và giữ cách viết hiển thị. Bind input và `instr` xử lý `%` hoặc `_` như ký tự thường. Group theo từ sau khi lọc nghĩa giữ đúng mô hình chủ đề trong slide. Ranh giới dữ liệu tương đương giúp quiz học offline.
- **Phương án đã xét** FTS hoặc thư viện phân tích đồng nghĩa thêm phụ thuộc và khâu tích hợp cho 60–80 từ. SQLite `NOCASE` chỉ gộp hoa/thường ASCII nên không đáp ứng ca `Đà Nẵng` và `đà nẵng`.

[Room Query](https://developer.android.com/reference/androidx/room/Query) ·
[SQLite instr](https://www.sqlite.org/lang_corefunc.html#instr) ·
[SQLite collations](https://www.sqlite.org/datatype3.html#collation) ·
[Unicode Normalizer](https://developer.android.com/reference/java/text/Normalizer)

## R5 — Ghi điểm một lần và lấy đồng hồ một lần

- **Quyết định** Dùng unique key `(session_id, word_id)` và tra kết quả đã ghi trong transaction. Nếu có, trả lại kết quả đó. Một câu mới cần snapshot phiên còn hiệu lực và lựa chọn hợp lệ. Dùng một lần đọc clock trong transaction để gán thời điểm hiệu lực cho câu trả lời, tính hoàn tất và xét ngày đến hạn. Ghi kết quả, tóm tắt phiên và lịch đủ điều kiện cùng nhau.
- **Lý do** Mỗi từ xuất hiện tối đa một lần trong một phiên. Khóa DB và transaction bảo vệ khi retry. Ở thời điểm giao dịch băng qua nửa đêm, lấy ngày từ cùng timestamp đã ghi giúp điểm, chỉ số và lịch có cùng nghĩa. Snapshot phiên chỉ giữ trong bộ nhớ, nên có thể trả lại kết quả cũ mà vẫn từ chối câu mới của phiên đã bỏ dở. Giao diện kiểm tra `sessionId` và `wordId` hiện tại trước khi áp dụng phản hồi.
- **Phương án đã xét** Khoá nút UI đơn thuần không bảo đảm dữ liệu. `REPLACE` có thể xoá hàng trước khi chèn, làm mất kết quả đã ghi. Dùng mẫu đọc rồi chèn với ABORT và unique key để tương thích cả SQLite trên API thấp của dự án.

[Room transaction API](https://developer.android.com/reference/kotlin/androidx/room/package-summary) ·
[SQLite conflict behavior](https://www.sqlite.org/lang_conflict.html) ·
[Android SQLite versions](https://developer.android.com/reference/android/database/sqlite/package-summary)

## R6 — Ngày hiệu lực, làm mới truy vấn và Demo Clock

- **Quyết định** Tính ngày địa phương từ một snapshot gồm instant và zone của thiết bị, rồi áp dụng offset Debug bằng ngày lịch. Biên ngày là `[startOfDay(D), startOfDay(D+1))` trong cùng múi giờ. Sample lại khi foreground, khi hệ thống báo đổi ngày/giờ/múi giờ trong lúc đang hiển thị, hoặc sau khi DataStore xác nhận thay đổi offset. Khi cửa sổ ngày đổi, thay đăng ký truy vấn và cập nhật Home/Review Today.
- **Lý do** Room theo dõi thay đổi bảng, còn qua nửa đêm có thể không phát sinh ghi DB. Một ngày địa phương có thể dài 23 hoặc 25 giờ. Debug load offset trước số liệu. Reset chỉ đặt offset về 0 và giữ các lần luyện cùng lịch đã ghi. Release dùng ngày thật và ẩn điều khiển Debug.
- **Phương án đã xét** Cộng cố định 24 giờ không cho kết quả đúng khi đổi DST. Dựa hoàn toàn vào Room invalidation làm tiến độ cũ khi ngày đổi. Alarm và background worker không cần thiết cho màn hình đang mở của F1–F6.

[Android ZoneId](https://developer.android.com/reference/java/time/ZoneId#systemDefault()) ·
[Java LocalDate day boundary](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/LocalDate.html#atStartOfDay(java.time.ZoneId)) ·
[Java ZonedDateTime plusDays](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/time/ZonedDateTime.html#plusDays(long)) ·
[Room observable queries](https://developer.android.com/training/data-storage/room/async-queries#observable) ·
[Android clock signals](https://developer.android.com/reference/android/os/SystemClock) ·
[Preferences DataStore](https://developer.android.com/reference/kotlin/androidx/datastore/preferences/core/package-summary)

## R7 — Kiểm thử theo loại bằng chứng

- **Quyết định** Test thuần Kotlin trên máy build. Test giao dịch, ràng buộc và migration bằng Room chạy với AndroidX Test. Kiểm chứng F1–F6 trên API 35, có một ca ngắt phiên năm câu riêng với demo ba từ. Thử Release bằng APK ký cục bộ và Debug bằng dữ liệu riêng. Dùng dữ liệu Debug sạch khi demo và xác nhận offset 0 trước khi bắt đầu.
- **Lý do** Kiểm thử domain có thể cố định giờ và thứ tự. Instrumentation xác minh SQLite, migration và hành vi thiết bị thực tế. Force stop và relaunch kiểm thử đường lưu lâu dài. Cài lại có thể khôi phục backup, vì vậy cần kiểm tra dữ liệu Debug thực sự trống.
- **Phương án đã xét** Chỉ chạy unit test hoặc chỉ tập demo đều bỏ sót giao dịch, migration hoặc gián đoạn tiến trình. Dùng một fixture cho mọi bài kiểm tra dễ che khuất ngày, điểm và trạng thái thực tế.

[Test từ dòng lệnh](https://developer.android.com/studio/test/command-line#run_tests_with_gradle) ·
[Room testing](https://developer.android.com/training/data-storage/room/testing-db) ·
[ADB activity manager](https://developer.android.com/tools/adb#am) ·
[Ký app từ dòng lệnh](https://developer.android.com/build/building-cmdline#sign_cmdline) ·
[Android Auto Backup restore](https://developer.android.com/identity/data/autobackup#RestoreSchedule)

## Kết quả Phase 0

Các quyết định cần cho thiết kế đã được ghi ở R1–R7. Chất lượng thực tế của bộ seed, khả năng build và kết quả trên Android là đầu ra kiểm chứng của M1–M5.
