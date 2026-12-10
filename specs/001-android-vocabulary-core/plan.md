# Implementation Plan: Android Vocabulary Core (F1–F6)

**Nhánh Git** `main` · **Feature Spec Kit** `001-android-vocabulary-core` · **Ngày** 2026-12-10  
**Đầu vào** [spec.md](spec.md), bản dùng cho kế hoạch của [SPEC.md](../../SPEC.md)

## Summary

Triển khai một app Android offline cho một người học, từ tra từ Anh–Việt theo nghĩa, lưu danh sách và luyện Flashcards/Quick Quiz đến ôn Leitner và xem tiến độ. Cấu trúc `meaning_topic` và lịch sử luyện tập dựa trên hai bộ slide VPW. Mô hình một hồ sơ cục bộ, bộ từ điển trong APK và quy tắc chỉ đổi lịch đối với từ đã đến hạn là các quyết định Android trong đặc tả.

Tích hợp theo thứ tự **M1 → M2 → M3 → M4 → M5**. Quang phụ trách nền Android và từ điển. Thanh phụ trách danh sách, lịch ôn và đồng hồ. Minh phụ trách phiên luyện, tiến độ và tích hợp. Nhắc ôn và kiểm duyệt thuộc phạm vi sau F1–F6.

## Technical Context

| Hạng mục | Phương án |
| --- | --- |
| Ngôn ngữ và công cụ | Kotlin 2.1.20, JDK 17, Gradle wrapper 8.9, AGP 8.7.2, Kotlin Compose plugin 2.1.20 và KSP2 2.1.20-2.0.1. |
| Nền Android | Một module `:app`, namespace và application ID `com.group10.vocabulary`, Debug thêm `.debug`. Min SDK 26, compile/target SDK 35, nghiệm thu trên thiết bị hoặc emulator API 35. |
| Thư viện | Room 2.7.2, Compose BOM 2025.04.00 và Material 3, Activity Compose 1.10.1, Navigation Compose 2.8.9, Lifecycle Runtime Compose 2.8.7, DataStore Preferences 1.1.4. Khóa phiên bản trong `gradle/libs.versions.toml`. |
| Lưu trữ | Một Room/SQLite database. Schema v1 có từ điển và lịch sử tra cứu, v2 thêm danh sách và lịch ôn, v3 thêm phiên và kết quả. DataStore giữ hướng tra gần nhất và offset Debug. JSON trong APK cung cấp 60–80 từ đã duyệt. |
| Kiểm thử | JUnit 4.13.2 cho quy tắc thuần Kotlin. AndroidX Test Runner 1.6.2, AndroidX Test JUnit 1.2.1 và Room Testing 2.7.2 cho giao dịch, migration và kiểm thử thiết bị. Dùng fixed clock và bộ xáo trộn có seed khi test. |
| Trải nghiệm offline | F1–F6 hoạt động từ lần mở đầu khi bật Airplane Mode và tắt Wi-Fi. Build Gradle lần đầu có thể cần tải dependency. Dữ liệu người học lưu được sau khi dừng tiến trình. |
| Phạm vi và hiệu năng | Một hồ sơ, ít nhất 5 chủ đề, tối đa 10 câu/quiz, 15 mục Recent Searches và 5 điểm quiz gần nhất. Chạy truy vấn/import ngoài luồng UI. Đo thời gian demo 3–5 phút theo đặc tả. Đặc tả không đặt ngưỡng độ trễ truy vấn. |

## Constitution Check

**Trước Phase 0:** [constitution.md](../../.specify/memory/constitution.md) hiện là mẫu chưa phê chuẩn. Kiểm tra kế hoạch theo quy tắc `AGENTS.md` do người dùng cung cấp và các ràng buộc trong [spec.md](spec.md).

| Quy tắc đang áp dụng | Cách kiểm tra trước khi lên thiết kế |
| --- | --- |
| Duyệt trước khi thay đổi, giữ phạm vi nhỏ | Bộ tài liệu này có phạm vi đã duyệt. Một module Android và một database đáp ứng toàn bộ F1–F6. |
| KISS, DRY, YAGNI | Dùng chung đồng hồ, lịch ôn, màn hình luyện và đường ghi kết quả. Hệ thống tài khoản và backend thuộc hạng mục tùy chọn. |
| An toàn dữ liệu và đầu vào | Xác thực JSON seed và dữ liệu người dùng tại ranh giới, bind tham số tìm kiếm, dùng giao dịch và ràng buộc khóa cho các cập nhật liên quan. Khóa ký app giữ ngoài repo. |
| Kiểm thử và review | Mỗi mốc có kiểm thử hành vi theo Arrange–Act–Assert. Mục tiêu coverage theo `AGENTS.md` là ≥80%, với kiểm thử unit, tích hợp và luồng thiết bị. Kiểm tra diff và CI trước khi merge. |

**Kết quả trước nghiên cứu:** Đủ điều kiện lập thiết kế theo các quy tắc đang áp dụng. Trạng thái phê chuẩn constitution được ghi riêng.

## Project Structure

### Documentation (this feature)

```text
specs/001-android-vocabulary-core/
├── spec.md                         # Bản tham chiếu từ SPEC.md
├── plan.md
├── research.md
├── data-model.md
├── contracts/
│   ├── core-ui.md
│   ├── dictionary-seed.md
│   └── repository-contracts.md
└── quickstart.md
```

### Source Code (repository root)

Các đường dẫn dưới đây dự kiến được tạo khi triển khai.

```text
settings.gradle.kts
build.gradle.kts
gradle.properties
gradle/libs.versions.toml
gradle/wrapper/
gradlew
gradlew.bat
app/
├── build.gradle.kts
├── schemas/                        # Room schema được export theo version
└── src/
    ├── main/
    │   ├── AndroidManifest.xml
    │   ├── assets/dictionary_seed.json
    │   └── java/com/group10/vocabulary/
    │       ├── MainActivity.kt
    │       ├── data/AppDatabase.kt
    │       ├── dictionary/
    │       ├── lists/
    │       ├── time/
    │       ├── review/
    │       ├── practice/
    │       └── progress/
    ├── test/java/com/group10/vocabulary/
    └── androidTest/java/com/group10/vocabulary/
```

**Quyết định cấu trúc:** Quang giữ cấu hình build, điều hướng và đăng ký `AppDatabase`. Thanh cung cấp entity, migration và API danh sách, lịch ôn và đồng hồ. Minh cung cấp entity, migration và API phiên luyện và tiến độ. Mỗi chủ sở hữu chịu trách nhiệm cả UI, dữ liệu và test trong phần họ bàn giao. Chi tiết tên và hành vi tại [hợp đồng repository](contracts/repository-contracts.md).

## Phases 0–1

| Giai đoạn | Tài liệu | Quyết định hoặc bằng chứng cần có |
| --- | --- | --- |
| Phase 0 — Nghiên cứu | [research.md](research.md) | Kiểm tra bộ công cụ, vòng đời seed và cơ sở dữ liệu, tính duy nhất của câu trả lời, ngày hiệu lực, phân lớp kiểm thử. |
| Phase 1 — Thiết kế | [data-model.md](data-model.md), [UI](contracts/core-ui.md), [seed](contracts/dictionary-seed.md), [repository](contracts/repository-contracts.md) | Chốt cấu trúc dữ liệu, trạng thái và ranh giới giữa ba phần việc. |
| Phase 1 — Xác minh | [quickstart.md](quickstart.md) | Các lệnh, fixture và kết quả dự kiến cho mỗi mốc, restart offline, Release và demo. |

## Mốc triển khai và bàn giao

### M1 — Android và từ điển F1 · Vu Duy Quang

1. Tạo wrapper, build catalog, manifest, `MainActivity.kt`, Home tối thiểu và đường vào Dictionary. Giữ tên package và Debug ID như Technical Context.
2. Trong `dictionary/` hoàn thành Room v1, import qua hợp đồng seed, tìm kiếm theo nghĩa, lọc chủ đề và Word Detail. Ghi lịch sử khi mở từ. Chốt năm ID Travel để các mốc sau tái dùng.
3. Bàn giao bản Debug cài được, schema v1 export, API tra từ và bộ từ. Kiểm tra **AC-F1.1–F1.4**, rollback khi import lỗi, relaunch không nhân đôi seed và một thử nghiệm rõ ràng về topic theo nghĩa. Minh có thể chuẩn bị kiểm thử distractor song song sau khi nhận cấu trúc seed.

### M2 — Danh sách, lịch và thời gian · Le Nguyen Truong Thanh

1. Trong `lists/` thêm playlist, membership và schedule, migration 1→2, sheet **Save to list** và giao dịch lưu/xóa. Quang ghép đăng ký entity và migration vào database.
2. Trong `time/` cung cấp `ClockProvider.snapshot()` thật và bản fixed clock dùng cho test. Trong `review/` chốt hàm chuyển hộp thuần Kotlin và API cập nhật lịch có sẵn để gọi trong giao dịch ghi kết quả của Minh.
3. Bàn giao danh sách, đồng hồ và lịch ôn. Kiểm tra **AC-F2.1–F2.4**, lần lưu đầu của **AC-F5.1**, dữ liệu v1 còn sau migration, xóa cả danh sách có từ chung và từ riêng, và tên tiếng Việt trùng nhau khi chỉ khác hoa/thường.

### M3 — Flashcards và Quick Quiz F3–F4 · Nguyen Phuc Minh

1. Trong `practice/` thêm phiên, kết quả và migration 2→3. Chụp tập mục của phiên, tạo quiz offline, và ghi một kết quả bền vững cho mỗi cặp phiên–từ. Gọi chung quy tắc lịch của Thanh trong cùng giao dịch.
2. Dùng chung Practice Session cho hai mode, thiết lập điều kiện reveal, khóa lựa chọn và chuyển màn chỉ sau commit. Tính hoàn tất tại đáp án cuối được ghi nhận thành công. Với quiz, **See Results** chỉ chuyển màn.
3. Bàn giao Practice Session chấp nhận danh sách word ID và các mode nêu trong hợp đồng. Kiểm tra **AC-F3.1–F3.3**, **AC-F4.1–F4.4**, ghi lặp và rollback, luyện trước hạn không đổi lịch, và v2 còn danh sách/lịch sau migration.

### M4 — Review Today và tiến độ F5–F6 · Le Nguyen Truong Thanh và Nguyen Phuc Minh

1. Thanh cung cấp hàng đợi đến hạn, điểm vào Review Today, fixed date cho test, và đồng hồ Debug trong DataStore. Minh tích hợp Practice Session cho Daily Review và Home metrics. Quang ghép các màn vào điều hướng chung.
2. Thực thi ngày hiệu lực thống nhất, cập nhật truy vấn sau nửa đêm, đổi offset hoặc quay lại foreground. Giữ một fixture Box 1 chưa luyện cho kiểm tra D+1 và một fixture năm câu độc lập cho ngắt phiên.
3. Nghiệm thu **AC-F5.1–F5.4** và **AC-F6.1–F6.4**, lịch D+4 sau khi nhớ đúng ở D+1, điểm quiz hoàn tất ở feedback cuối, không tính điểm quiz dang dở, và Debug/Release tách dữ liệu.

### M5 — Tích hợp và chạy thử · Nguyen Phuc Minh điều phối

1. Quang chạy clean build và kiểm tra F1 offline. Thanh xác nhận migration và lịch ôn. Minh chạy luồng luyện, statistics, force stop/relaunch và tổng hợp kết quả.
2. Chạy JVM suite và Room/instrumentation suite. Báo cáo coverage theo mục tiêu ≥80% của dự án. Ghi thiết bị/API, variant, fixture, ngày bắt đầu, và kết quả từng kiểm tra.
3. Chạy demo 3–5 phút từ dữ liệu Debug sạch với Wi-Fi tắt. Kết thúc bằng 3 từ đã ôn ở D+1, điểm quiz `2/3 (67%)` trước đó còn hiển thị, và lịch D+4, D+2, D+4 cho ba từ đã định. Chi tiết trong [quickstart.md](quickstart.md).

## Complexity Tracking

Không có ngoại lệ được đề xuất đối với các quy tắc đang áp dụng. Hai migration là hệ quả của việc tăng dần schema qua các mốc và phải được kiểm thử bảo toàn dữ liệu. Việc dùng một Room database, một đường ghi kết quả và một đồng hồ chung giới hạn số thành phần cần tích hợp.
