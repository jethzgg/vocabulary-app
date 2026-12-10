# Contract: Bundled Dictionary Seed (`dictionary_seed.json`)

**Chủ sở hữu:** Nguyễn Phúc Minh (M1) · **Bên tiêu thụ:** Vũ Duy Quang (M2/M4), Lê Nguyễn Thành (M3/M4)  
**Tham chiếu:** [spec.md](../spec.md) §5.3 · [data-model.md](../data-model.md) · [research.md](../research.md) R2, R4

---

## 1. Vị trí & Quy mô tài nguyên
- **Đường dẫn trong APK:** `app/src/main/assets/dictionary_seed.json`
- **Số lượng tối thiểu:** `60–80` headwords Anh–Việt thuộc ít nhất `5` chủ đề, trong đó bắt buộc có `Travel` và `Exam Vocabulary` (gợi ý thêm `Technology`, `Daily Life`, `Education`).
- **Tất cả ID đều dương (`> 0`), cố định và không trùng nhau** trong từng loại thực thể (`topic.id`, `word.id`, `meaning.id`, `example.id`). ID không được thay đổi giữa các lần build hoặc migration Room.

---

## 2. Cấu trúc JSON (`schemaVersion: 1`)

```json
{
  "schemaVersion": 1,
  "topics": [
    { "id": 1, "name": "Travel" },
    { "id": 2, "name": "Exam Vocabulary" }
  ],
  "words": [
    {
      "id": 1001,
      "headword": "itinerary",
      "ipa": "/aɪˈtɪn.ər.ər.i/",
      "meanings": [
        {
          "id": 10011,
          "partOfSpeech": "noun",
          "glossVi": "lịch trình chuyến đi",
          "primary": true,
          "topicIds": [1],
          "equivalentGlossesVi": ["kế hoạch hành trình"],
          "examples": [
            {
              "id": 100111,
              "sentenceEn": "We checked our travel itinerary before leaving for the airport.",
              "translationVi": "Chúng tôi đã kiểm tra lịch trình chuyến đi trước khi ra sân bay."
            }
          ]
        }
      ]
    }
  ]
}
```

### Quy ước trường bắt buộc & tùy chọn
| Cấp | Trường | Kiểu | Bắt buộc | Quy tắc |
| :--- | :--- | :--- | :-: | :--- |
| Root | `schemaVersion` | Int | Có | Phải bằng `1`. |
| Root | `topics` | Array | Có | ≥ 5 phần tử; `id > 0` duy nhất; `name` trim không rỗng, duy nhất. |
| Root | `words` | Array | Có | `60..80` phần tử trong bản APK chính (fixture test có thể nhỏ hơn). |
| Word | `id`, `headword`, `ipa`, `meanings` | Long, String, String, Array | Có | `headword_key` sau chuẩn hoá là duy nhất; `meanings` ≥ 1 phần tử. |
| Meaning | `id`, `partOfSpeech`, `glossVi`, `primary`, `topicIds`, `examples` | Long, String, String, Bool, Array\<Long\>, Array | Có | Mỗi `word` có **đúng 1** meaning với `primary = true`; mỗi `topicId` phải tồn tại trong `topics[]`; nghĩa chính có ≥ 1 example. |
| Meaning | `equivalentGlossesVi` | Array\<String\> | Không | Danh sách cách diễn đạt tiếng Việt tương đương dùng để loại trừ distractor trùng nghĩa trong F4 (lưu JSON mảng vào `equivalent_glosses_json`). |
| Example | `id`, `sentenceEn` | Long, String | Có | Không rỗng sau trim. |
| Example | `translationVi` | String | Không | Cho phép `null`. |

---

## 3. Bộ ID Fixture Cố Định (Bắt buộc cho Demo & Test liên mốc)

Các mốc M2, M3, M4, M5 và kịch bản demo phụ thuộc trực tiếp vào **5 ID Travel cố định** sau:

| `word.id` | `headword` | `ipa` | Nghĩa chính (`glossVi`) | Topic nghĩa chính | Vai trò kiểm thử & demo |
| :-: | :--- | :--- | :--- | :--- | :--- |
| `1001` | `itinerary` | `/aɪˈtɪn.ər.ər.i/` | `lịch trình chuyến đi` | `Travel` | Từ ví dụ xuyên suốt F1–F6 & demo 3 từ |
| `1002` | `boarding pass` | `/ˈbɔː.dɪŋ pɑːs/` | `thẻ lên máy bay` | `Travel` | Demo 3 từ & ca trả lời sai trong Quick Quiz |
| `1003` | `luggage` | `/ˈlʌɡ.ɪdʒ/` | `hành lý` | `Travel` | Demo 3 từ |
| `1004` | `accommodation` | `/əˌkɒm.əˈdeɪ.ʃən/` | `chỗ ở` | `Travel` | Fixture 5 từ cho kiểm thử ngắt phiên F6 |
| `1005` | `passport` | `/ˈpɑːs.pɔːt/` | `hộ chiếu` | `Travel` | Fixture 5 từ cho kiểm thử ngắt phiên F6 |

**Bổ sung bắt buộc cho kiểm thử AC-F1.2 & AC-F4.2:**
- Seed phải có ít nhất **1 từ đa nghĩa** mang 1 nghĩa thuộc `Travel` và 1 nghĩa thuộc `Education` để kiểm thử lọc chủ đề cấp nghĩa (`meaning_topic`).
- Mọi từ trong tập demo (`1001–1005`) phải còn ít nhất **3 distractor hợp lệ** sau khi áp dụng bộ lọc F4 (loại nghĩa phụ + `equivalentGlossesVi` + trùng chuẩn hoá).

---

## 4. Chuẩn hoá khóa tìm kiếm & Vòng đời Import
- **`headword_key` (EN→VI):** `trim`, gộp khoảng trắng liên tiếp, NFC, lowercase `Locale.ROOT`.
- **`normalized_vi_meaning` (VI→EN):** `trim`, gộp khoảng trắng liên tiếp, lowercase `Locale.ROOT`, chuyển `đ → d`, tách NFD rồi loại bỏ toàn bộ ký tự dấu tổ hợp (`\p{Mn}`).
- **Vòng đời import (R2):**
  1. Đọc & kiểm tra toàn bộ quy tắc hợp đồng trên JSON **trước khi mở ghi DB**.
  2. Mở 1 Room `@Transaction`, kiểm tra lại `wordDao.count() > 0` — nếu đã có từ điển thì kết thúc ngay (`Ready`), không chèn trùng.
  3. Chèn theo thứ tự cha → con: `topic` → `word` → `meaning` → `meaning_topic` → `example`.
  4. Mọi lỗi parse, validate hoặc lỗi SQLite đều rollback toàn bộ transaction, không để lại dữ liệu dở dang, và phát trạng thái `Error` (**Dictionary could not be loaded** + nút **Retry**).
  5. Cho phép inject `SeedSource` trong test để giả lập JSON hỏng ở lần mở đầu và thay bằng JSON hợp lệ khi bấm **Retry**.
