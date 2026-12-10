# Quickstart & Verification Guide — Android Vocabulary Core

**Tham chiếu:** [spec.md](spec.md) §6 · [plan.md](plan.md) §6 · [data-model.md](data-model.md) · [contracts/](contracts/)

---

## 1. Yêu cầu môi trường
- **JDK:** 17
- **Gradle:** Wrapper `8.9` (`./gradlew` hoặc `.\gradlew.bat` từ thư mục gốc repo)
- **Android SDK:** Compile & Target API `35`, Min API `26`
- **Thiết bị nghiệm thu:** 1 Android Emulator hoặc điện thoại thật chạy **API 35** đã kết nối `adb`

---

## 2. Lệnh build & kiểm thử chuẩn (chạy từ thư mục gốc repo)

| Mục đích | Lệnh (macOS/Linux) | Lệnh (Windows PowerShell) | Kết quả đạt |
| :--- | :--- | :--- | :--- |
| Build Debug + Unit tests (JVM) | `./gradlew :app:assembleDebug :app:testDebugUnitTest` | `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest` | Exit code `0`, 0 test fail |
| Cài Debug lên thiết bị/emulator | `./gradlew :app:installDebug` | `.\gradlew.bat :app:installDebug` | Cài thành công `com.group10.vocabulary.debug` |
| Room, Transaction & Device tests | `./gradlew :app:connectedDebugAndroidTest` | `.\gradlew.bat :app:connectedDebugAndroidTest` | Exit code `0`, đạt toàn bộ test migration `1→2`, `2→3`, `1→3` và giao dịch |
| Build Release | `./gradlew :app:assembleRelease` | `.\gradlew.bat :app:assembleRelease` | Tạo bản APK/AAB Release sạch (ký cục bộ với keystore ngoài repo) |
| Kiểm tra Force Stop offline | `adb shell am force-stop com.group10.vocabulary.debug` | `adb shell am force-stop com.group10.vocabulary.debug` | Dừng hẳn tiến trình; mở lại từ launcher vào Home và giữ nguyên dữ liệu |

> **Lưu ý kiểm thử sạch:** Trước mỗi lượt demo hoặc kiểm thử fresh-install, xóa sạch dữ liệu Debug (`adb shell pm clear com.group10.vocabulary.debug`) để tránh Android Auto Backup khôi phục trạng thái cũ và đảm bảo `demo_day_offset = 0`.

---

## 3. Ma trận kiểm chứng bàn giao theo mốc (M1–M5)

| Mốc & Chủ sở hữu | Fixture dùng để test | Kiểm tra bắt buộc khi bàn giao |
| :--- | :--- | :--- |
| **M1 — Nguyễn Phúc Minh** | Seed 60–80 từ (ID `1001–1005`) + 1 JSON lỗi cho test Retry | - Airplane Mode bật, Wi-Fi tắt: chạy đủ **AC-F1.1–F1.4** (`itiner`, `lịch trình`, `lich trinh`, `zzzznotaword`, `???`, `%`).<br>- Từ đa nghĩa Travel + Education chỉ hiện nghĩa Travel khi lọc Travel, mở Word Detail vẫn đủ cả 2 nghĩa.<br>- JSON lỗi rollback 0 dòng + bấm **Retry** với fixture hợp lệ thành công.<br>- Export `app/schemas/.../1.json`. |
| **M2 — Vũ Duy Quang** | `FixedClockProvider(D)` + danh sách có từ chung & từ riêng | - Đạt **AC-F2.1–F2.4** và lưu lần đầu **AC-F5.1** (Box 1, streak 0, due `D+1`).<br>- Kiểm tra trùng tên Unicode: `Đà Nẵng` và `đà nẵng` bị từ chối.<br>- Xóa cả danh sách giữ lịch cho từ chung, xóa lịch cho từ riêng, giữ lịch sử luyện.<br>- Export `2.json` & chạy `MigrationTestHelper` `1→2` bảo toàn dữ liệu M1. |
| **M3 — Lê Nguyễn Thành** | 2 fixture riêng: danh sách **5 từ** (`1001–1005`) & danh sách **1 từ** | - Đạt **AC-F3.1–F3.3** và **AC-F4.1–F4.4** (reveal trước khi chấm, 3 tầng distractor, loại nghĩa phụ & `equivalentGlossesVi`, guard `<2` lựa chọn).<br>- Duplicate tap trả kết quả cũ không cộng trùng; lỗi ghi rollback.<br>- Luyện cùng ngày `D` không đổi lịch Box 1 due `D+1`.<br>- Export `3.json` & chạy `MigrationTestHelper` `2→3` và `1→3`. |
| **M4 — Vũ Duy Quang & Lê Nguyễn Thành** *(Minh ghép điều hướng)* | Fixture Box 1 sạch ở `D` (offset `0`) + fixture **5 câu** độc lập cho F6 | - Đạt **AC-F5.1–F5.4** và **AC-F6.1–F6.4**.<br>- Bấm **Demo Clock → +1 day**, thấy `itinerary` đến hạn, chấm **Remembered** → Box 2 due `D+4`.<br>- Ngắt phiên sau 2/5 câu: lưu 2 kết quả, 3 từ còn lại không đổi lịch, quiz dang dở không hiện trong Recent quiz scores.<br>- Force-stop ở màn feedback câu cuối 5/5: quiz vẫn hiện trong Recent quiz scores sau khi mở lại.<br>- Kiểm tra đổi ngày qua nửa đêm / Reset clock giữ dữ liệu đã ghi. |
| **M5 — Lê Nguyễn Thành** *(cùng Minh & Quang)* | Debug install sạch + Release APK ký cục bộ | - Xanh toàn bộ lệnh ở Mục 2.<br>- Bản Release dùng ngày thật và **không có** nút Demo Clock.<br>- Chạy trơn tru kịch bản demo Mục 4 dưới 5 phút với Wi-Fi tắt.<br>- Ghi log bằng chứng: API thiết bị, build variant, fixture, ngày bắt đầu và kết quả. |

---

## 4. Kịch bản Demo lớp học (3–5 phút, 100% Offline)

**Chuẩn bị trước giờ trình bày:** Cài bản Debug sạch (`com.group10.vocabulary.debug`), chạy `pm clear`, xác nhận offset = `0`, bật **Airplane Mode** và **tắt Wi-Fi**. Gọi `D` là ngày địa phương hiển thị trên Home.

1. **0:00–0:45 — Tra từ hai chiều (F1):** Home hiển thị `0 due`, `0 reviewed`. Mở **Dictionary**, gõ `itiner`, mở `itinerary` (xem IPA, nghĩa `lịch trình chuyến đi`, câu ví dụ). Quay lại chuyển `VI→EN`, gõ `lich trinh`, mở lại `itinerary`. Xóa ô tìm để hiện Recent Searches và mở lại từ lịch sử.
2. **0:45–1:30 — Tạo danh sách & lưu từ (F2):** Từ `itinerary`, bấm **Save to list** → tạo `Travel` và lưu. Quay lại Dictionary, chọn chip `Travel`, lưu thêm `boarding pass` (`1002`) và `luggage` (`1003`). Mở lại **Save to list** của `itinerary` để chứng minh `Travel` đã được đánh dấu (không lưu trùng). Cả 3 từ đều ở Box 1, due `D+1`.
3. **1:30–2:35 — Luyện tập trong ngày lưu (F3, F4):** Vào **My Lists → Travel**. Chạy **Flashcards**, lật thẻ và chấm **Remembered** cả 3 từ (`3 / 3 remembered`). Chạy **Quick Quiz**: trả lời đúng `itinerary` và `luggage`, cố tình chọn sai `boarding pass` (hiện phản hồi chữ + màu và đáp án đúng), bấm **See Results** (`2 / 3 (67%)`). Mở **Home**: hiển thị `3 words reviewed today` (đếm phân biệt), `0 due`, và điểm quiz `Travel — 2/3 (67%)`. Lịch cả 3 từ vẫn giữ nguyên Box 1 due `D+1`.
4. **2:35–3:45 — Ôn Leitner ngày đến hạn (F5):** Trên **Home**, bấm **Demo Clock → +1 day**. Kiểm tra `3 words due today`, `0 reviewed` trong ngày mới `D+1`. Mở **Review Today** (sắp theo ID `1001 → 1002 → 1003`), bấm **Start Daily Review**: chấm `itinerary` **Remembered** (Box 2, due `D+4`), `boarding pass` **Forgot** (Box 1, due `D+2`), `luggage` **Remembered** (Box 2, due `D+4`). Hoàn tất và xác nhận `3 reviewed`, `0 due`.
5. **3:45–4:30 — Chứng minh bền vững offline (F6):** Chạy **Force stop** (Android Settings hoặc `adb shell am force-stop com.group10.vocabulary.debug`) trong khi vẫn bật Airplane Mode & tắt Wi-Fi, sau đó mở lại app từ launcher. Xác nhận Home vẫn giữ ngày `D+1`, `3 reviewed`, điểm quiz `2/3 (67%)`, danh sách `Travel`, 3 lịch ôn và Recent Searches còn nguyên vẹn.
