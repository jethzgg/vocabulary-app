# Contract: Core UI, Navigation & Shared Entry Points

**Điều phối khung điều hướng:** Nguyễn Phúc Minh (M1/M4) · **Màn hình tính năng:** Minh (F1), Quang (F2/F5), Thành (F3/F4/F6)  
**Tham chiếu:** [spec.md](../spec.md) §4 · [plan.md](../plan.md) §4, §6

---

## 1. Cấu trúc điều hướng (Single Activity + 4 Bottom Tabs)

`MainActivity.kt` chứa 1 `Scaffold` với Material 3 `NavigationBar` gồm 4 tab top-level (ẩn thanh điều hướng dưới khi vào **Word Detail**, **List Detail**, hoặc **Practice Session**):

| Tab | Route | Màn hình | Mốc hoàn thiện | Chủ sở hữu |
| :-: | :--- | :--- | :--- | :--- |
| 1 | `home` *(start)* | **Home (Progress)** | M1 tối thiểu → M4 đầy đủ | Minh (M1 shell) → Thành (M4 F6) |
| 2 | `dictionary` | **Dictionary** | M1 | Nguyễn Phúc Minh |
| 3 | `lists` | **My Lists** | M2 | Vũ Duy Quang |
| 4 | `review` | **Review Today** | M4 | Vũ Duy Quang |

### Các tuyến chi tiết & phiên luyện
| Route | Tham số | Nguồn mở | Đích quay về | Chủ sở hữu |
| :--- | :--- | :--- | :--- | :--- |
| `word_detail/{wordId}?highlightMeaningIds={csv}` | `wordId: Long`, `highlightMeaningIds: String?` | Dictionary (có highlight), Recent Searches (không highlight), List Detail, Review Today | Back stack trước đó | Nguyễn Phúc Minh (+ slot Save-to-list của Quang) |
| `list_detail/{listId}` | `listId: Long` | My Lists | `lists` | Vũ Duy Quang |
| `practice/{mode}?listId={listId}` | `mode: FLASHCARD \| QUIZ \| DAILY_REVIEW`, `listId: Long?` | List Detail (`FLASHCARD`, `QUIZ`), Review Today (`DAILY_REVIEW`) | `list_detail/{listId}` (Flashcards/Quiz) hoặc `review` (Daily Review) | Lê Nguyễn Thành |

---

## 2. Hợp đồng tích hợp giữa 3 thành viên trên UI

1. **Word Detail (Minh) ↔ Save to list Bottom Sheet (Quang):**
   - Word Detail hiển thị nút **Save to list** nhận `wordId: Long`.
   - Khi chạm nút, hiển thị composable `SaveToListBottomSheet(wordId, onDismiss)` do Quang triển khai trong `lists/`: cho tick/bỏ tick danh sách hiện có, hiện trạng thái đã chọn với danh sách đã chứa từ, và có hành động **+ New list** ngay trong sheet.
   - Word Detail cũng nhận trạng thái schedule hiện tại (nếu có) để hiển thị nhãn Box 1/2/3 gọn nhẹ.
2. **Dictionary History guard (Minh vs Quang):**
   - Mở `word_detail` từ Dictionary search, Topic browse, hoặc Recent Searches **có** gọi `recordWordOpened(...)`.
   - Mở `word_detail` từ List Detail hoặc Review Today **không** ghi dòng `search_history`.
3. **List Detail (Quang) ↔ Practice Session (Thành):**
   - List Detail cung cấp 2 nút **Flashcards** và **Quick Quiz** (vô hiệu hóa khi danh sách có `0` từ kèm hướng dẫn thêm từ từ Dictionary).
   - Khi bấm **Quick Quiz**, gọi kiểm tra sinh quiz trước khi điều hướng; nếu trả `InsufficientDistinctMeanings`, ở lại List Detail và hiện thông báo **Not enough distinct meanings to start this quiz**.
4. **Review Today (Quang) ↔ Practice Session (Thành):**
   - Bấm **Start Daily Review** chụp `snapshotDueWordIds()` theo thứ tự `(next_review_date ASC, box_number ASC, word_id ASC)` và mở `practice/DAILY_REVIEW`.
   - Hoàn tất phiên Daily Review trả người dùng về `review` với số liệu tự cập nhật qua Room `Flow`.
5. **Home (Thành) ↔ Demo Clock (Quang):**
   - Ở `BuildConfig.DEBUG`, Home hiển thị nút **Demo Clock** mở hộp thoại của Quang gồm đúng 3 hành động: **+1 day**, **+7 days**, **Reset clock** + hiển thị rõ ngày hiệu lực đang mô phỏng.
   - Ở bản **Release** (`!BuildConfig.DEBUG`), không render nút hay banner **Demo Clock**.

---

## 3. Trạng thái trống, trạng thái lỗi & hành vi bảo vệ bắt buộc

| Màn hình | Trạng thái trống / lỗi bắt buộc |
| :--- | :--- |
| **App Startup / Seed** | `Loading` khi import lần đầu; `Error` hiển thị **Dictionary could not be loaded** + nút **Retry** và không mở các điểm vào tra từ khi chưa sẵn sàng. |
| **Dictionary** | Ô tìm rỗng → hiện Topic chips + Recent Searches (rỗng thì hiện chú thích chưa có lịch sử). Không có kết quả → hiện trạng thái không khớp + nút **Clear search** và **Switch direction**. |
| **My Lists** | 0 danh sách → hiện nút **Create List** và đường dẫn mở **Dictionary**. Tạo/đổi tên trùng khóa NFC → lỗi inline ngay dưới ô nhập. Xóa danh sách → hộp thoại xác nhận. |
| **List Detail** | 0 từ → giải thích cần ít nhất 1 từ, vô hiệu hóa **Flashcards** và **Quick Quiz**, có nút mở **Dictionary**. |
| **Review Today** | 0 từ đã lưu → hiện hướng dẫn tìm và lưu từ trong Dictionary. Có từ đã lưu nhưng 0 từ đến hạn → hiện **All caught up for today!** kèm ngày đến hạn kế tiếp. |
| **Practice Session** | Flashcards/Daily Review: nút **Remembered** & **Forgot** khóa cho tới khi lật thẻ. Quick Quiz: phản hồi bằng **cả chữ (Correct/Incorrect + nghĩa đúng) lẫn màu**, khóa lựa chọn sau khi chọn, yêu cầu bấm **Next** / **See Results**. Bấm **Exit** khi chưa xong → hộp thoại xác nhận thoát. Lỗi ghi DB → ở lại mục hiện tại kèm nút **Retry**, không nhảy câu. |
| **Home (Progress)** | Chưa có quiz hoàn tất → hiện thông báo trống cho phần Recent quiz scores. Sau khi force-stop và mở lại app, luôn vào **Home**, không khôi phục phiên dang dở. |
