# Giải bài tập Toán 6 (bản xem thử 0.1)

App Android (Kotlin, Jetpack Compose, Room) cho SBT Toán 6 – Tập 2 (Kết nối tri thức), bắt đầu với Chương VI. Phân số.
Toàn bộ đáp án, lời giải 9 phần và quy tắc chấm được soạn sẵn trong Content Package; app chạy offline, không gọi AI API.

## Module
- `core-math`: số hữu tỉ chính xác (BigInteger), đọc đáp án học sinh nhập (phân số, hỗn số, số thập phân).
- `core-grading`: bộ chấm xác định theo `grading-rules`; test chạy toàn bộ test case của gói nội dung.
- `core-content`: mô hình dữ liệu Content Package.
- `app-toan6`: giao diện (Trang chủ, Bài học, Làm bài với bàn phím toán, Kết quả, Lời giải chi tiết), lưu bài làm tự động bằng Room.

## Build
`./gradlew :app-toan6:assembleDebug` → `app-toan6/build/outputs/apk/debug/app-toan6-debug.apk`.
GitHub Actions (`.github/workflows/android.yml`) build APK, chạy test lõi, chạy app trên máy ảo và chụp màn hình.

Nội dung trong `app-toan6/src/main/assets` được sinh bởi `tools/build_app_content.py` từ kho nội dung.
