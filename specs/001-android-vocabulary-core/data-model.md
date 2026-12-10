# Data Model — Android Vocabulary Core

[Đặc tả](spec.md) · [Kế hoạch](plan.md) · [Hợp đồng seed](contracts/dictionary-seed.md) · [Hợp đồng repository](contracts/repository-contracts.md)

## Kiểu lưu và phiên bản

ID là `Long`, thời điểm là epoch milliseconds, ngày đến hạn là `LocalDate.toEpochDay()`. Domain dùng enum cho hướng tra, mode luyện và tự đánh giá. Lưu tên enum ổn định dưới dạng text. Trường tùy chọn ghi rõ bên dưới, các trường còn lại bắt buộc.

| Version | Mốc và chủ sở hữu | Thay đổi |
| --- | --- | --- |
| 1 | M1 — Nguyễn Phúc Minh | Tạo 5 bảng từ điển và `search_history`. Dữ liệu seed đặt ID tường minh, lịch sử dùng ID tự sinh. |
| 2 | M2 — Vũ Duy Quang | Migration 1→2 thêm `vocabulary_playlist`, `vocabulary_list_item`, `space_repetition` và chỉ mục. Dữ liệu v1 giữ nguyên. |
| 3 | M3 — Lê Nguyễn Thành | Migration 2→3 thêm `practice_session`, `practice_result` và chỉ mục. Dữ liệu v1 và v2 giữ nguyên. |

Nguyễn Phúc Minh ghép đăng ký entity và migration vào `AppDatabase`. Lưu Room schema của cả ba version ở `app/schemas/`. Test cấu trúc, dữ liệu và ID trên tuyến 1→2, 2→3 và 1→3. Quan hệ dữ liệu chỉ áp dụng qua SQLite FK trong cùng DB. Các mẫu debug và migration là dữ liệu dùng riêng cho test.

## V1 — Từ điển và lịch sử tra

| Entity | Trường và khóa | Ràng buộc và hành vi |
| --- | --- | --- |
| `word` | `id` PK, `content`, `headword_key`, `ipa` | `headword_key` unique. Từ điển chỉ đọc trong F1–F6. |
| `meaning` | `id` PK, `word_id`, `part_of_speech`, `vietnamese_meaning`, `normalized_vi_meaning`, `is_primary`, `equivalent_glosses_json` | FK word CASCADE. Index `word_id`, `normalized_vi_meaning`. Mỗi word có đúng một nghĩa chính, được kiểm tra khi import. Danh sách nghĩa tương đương lưu JSON mảng. |
| `example` | `id` PK, `meaning_id`, `english_sentence`, `vietnamese_translation?` | FK meaning CASCADE, index `meaning_id`. Nghĩa chính có ít nhất một ví dụ. |
| `topic` | `id` PK, `name` | Tên chủ đề duy nhất trong seed. |
| `meaning_topic` | `meaning_id`, `topic_id` composite PK | Hai FK CASCADE, index `topic_id`. Đây là quan hệ nhiều-nhiều giữa **nghĩa** và chủ đề. |
| `search_history` | `id` auto PK, `word_id`, `query_text?`, `direction`, `searched_at` | FK word CASCADE, index `searched_at`. Hướng `EN_TO_VI` hoặc `VI_TO_EN`. Giữ 15 sự kiện gần nhất theo timestamp, ID giảm dần. |

Một kết quả tra mang `wordId` và các `matchingMeaningIds`. Lọc quan hệ chủ đề ở cấp nghĩa rồi mới gộp theo từ. Chi tiết từ vẫn đọc toàn bộ nghĩa. Recent Searches ghi hành động mở từ từ Dictionary, kết quả theo chủ đề hoặc History. Một mục History chỉ chứa word ID và ngữ cảnh truy vấn, nên mở lại toàn bộ từ ở cấp headword.

## V2 — Danh sách và lịch ôn

| Entity | Trường và khóa | Ràng buộc và hành vi |
| --- | --- | --- |
| `vocabulary_playlist` | `id` auto PK, `name`, `name_key`, `created_at`, `updated_at` | Unique `name_key`. Name trim và 1–40 Unicode code point. Key chuẩn NFC → lowercase `Locale.ROOT` → NFC. |
| `vocabulary_list_item` | `list_id`, `word_id` composite PK, `added_at` | Hai FK CASCADE, index `word_id`. Một từ có thể thuộc nhiều danh sách. |
| `space_repetition` | `word_id` PK, `box_number`, `next_review_date`, `last_reviewed_at?`, `correct_streak` | FK word CASCADE, index ngày đến hạn. Chỉ một dòng cho từ có ít nhất một membership. Box trong 1–3, streak ≥ 0. |

Cập nhật membership và lịch trong cùng giao dịch. Lưu lần đầu tạo Box 1, streak 0, `last_reviewed_at` null và due D+1. Lưu trùng giữ trạng thái cũ. Xóa cả danh sách chụp tập từ bị ảnh hưởng trước cascade và chỉ xóa lịch của từ không còn membership. Lưu lại từ đã bị xóa khỏi mọi danh sách tạo lịch mới và giữ lịch sử luyện.

### Chuyển trạng thái lịch

| Điều kiện tại ngày hiệu lực D | Trạng thái mới |
| --- | --- |
| Từ không có schedule | Ghi kết quả luyện nếu hợp lệ. Không tạo lịch từ thao tác chấm. |
| `next_review_date > D` | Ghi kết quả luyện. Giữ nguyên box, streak, due và `last_reviewed_at`. |
| Đến hạn, Remembered hoặc quiz đúng | Tăng box tối đa 3, streak +1, ghi thời điểm ôn. Due là D + khoảng theo box mới, tương ứng 1, 3 hoặc 7 ngày. |
| Đến hạn, Forgot hoặc quiz sai | Box 1, streak 0, ghi thời điểm ôn, due D+1. |

Queue tính theo `next_review_date <= D`, sắp theo ngày đến hạn, box rồi word ID tăng dần. Xóa lịch hoặc chuyển lịch sang tương lai làm từ rời queue kế tiếp. Daily Review bắt đầu với snapshot ID theo thứ tự này.

## V3 — Phiên và kết quả

| Entity | Trường và khóa | Ràng buộc và hành vi |
| --- | --- | --- |
| `practice_session` | `id` auto PK, `list_id?`, `list_name_snapshot?`, `practice_type`, `total_questions`, `correct_answers`, `score`, `started_at`, `finished_at?` | FK list SET NULL, index list ID và `(practice_type, finished_at)`. Mode `FLASHCARD`, `QUIZ`, `DAILY_REVIEW`. Giữ tên lúc mở phiên. Daily Review không có list. |
| `practice_result` | `id` auto PK, `session_id`, `word_id`, `self_assessment?`, `selected_option_text?`, `correct_option_text?`, `is_correct`, `answered_at` | Unique `(session_id, word_id)`, FK session/word CASCADE, index word và timestamp. Thẻ dùng `REMEMBERED` hoặc `FORGOT`, phần quiz lưu cặp đáp án và để self-assessment null. |

Tổng câu cố định khi tạo phiên có ít nhất một mục. Giữ một snapshot trong bộ nhớ với mỗi word ID một lần. Không tạo session nếu quiz không thể tạo tất cả các câu đã chọn. Điểm phần trăm làm tròn nửa lên từ số đúng và tổng câu theo spec. Kết quả chấp nhận thứ N trong phiên N câu đặt `finished_at` cùng giao dịch.

### Trạng thái phiên và trường hợp đổi tên danh sách

- **Đang luyện:** có snapshot hoạt động và chưa có `finished_at`.
- **Hoàn tất:** `finished_at` được commit cùng đáp án cuối. Quiz lọt vào Recent quiz scores ngay cả khi chưa mở màn hình kết quả.
- **Đã rời hoặc bị dừng:** không còn snapshot hoạt động, `finished_at` còn null. Các kết quả commit vẫn có giá trị. Không ghi thêm đáp án mới và không khôi phục phiên.
- **Retry đáp án đã ghi:** trả lại kết quả cũ theo cặp phiên–từ, giữ nguyên điểm và lịch. Giao diện chỉ áp dụng cho mục đang hiển thị.
- **Đổi tên/xóa list:** tên mới chỉ hiện ở danh sách đang tồn tại và phiên mới. Quiz cũ đọc snapshot. Xóa list bỏ tham chiếu list trong phiên, giữ snapshot và result.

## Chỉ số và DataStore

| Giá trị | Cách lấy |
| --- | --- |
| Words due today | Số dòng schedule hợp lệ đến hạn tại effective epoch day. |
| Words reviewed today | Số `DISTINCT(word_id)` trong các result đã commit thuộc [đầu ngày D, đầu ngày D+1). Cả lượt luyện trước hạn đều được tính. |
| Recent quiz scores | 5 phiên quiz hoàn tất mới nhất theo `finished_at DESC, id DESC`. |
| Số lượt hôm nay / tổng từ đã luyện | Tùy chọn hiển thị. Số lượt dùng cùng cửa sổ ngày, tổng từ là distinct trên toàn bộ result. |
| Hướng tra và offset Debug | Preferences DataStore. Hướng mặc định EN→VI. Offset mặc định 0. Đọc offset đã lưu trước khi cho dùng các màn dựa trên ngày. |

Giao dịch chấm lấy một `ClockSnapshot` làm thời điểm hiệu lực. Cùng instant và zone tạo các trường timestamp, epoch day và biên truy vấn. Reset clock chỉ ghi offset 0 trong Debug, giữ các hàng Room đã ghi.
