# HTP - Free Fire Gaming Companion & Wireless ADB Booster

Ứng dụng Android (Kotlin + Jetpack Compose) hỗ trợ tối ưu trải nghiệm chơi **Free Fire** không cần root, sử dụng **Gỡ lỗi không dây (Wireless Debugging / ADB)** tích hợp trực tiếp trong app.

## Tính năng chính

1. **Ghép đôi Gỡ lỗi không dây (Wireless ADB) trong app:**
   - Tự động tìm cổng ghép đôi & kết nối qua mDNS (`NsdManager`).
   - Hỗ trợ nhập mã ghép đôi 6 số qua thanh thông báo hoặc trực tiếp trong app (`libadb-android` + TLS 1.3 SPAKE2).
2. **Tinh chỉnh hệ thống qua ADB (thật, không can thiệp file game):**
   - Đổi DPI (`wm density`) & khôi phục DPI gốc (`wm density reset`) bằng 1 chạm.
   - Chỉnh tốc độ con trỏ (`pointer_speed`), độ trễ chạm giữ (`long_press_timeout`), tỉ lệ hoạt ảnh (`0x` / `0.5x` / `1x`).
   - Bật chế độ hiệu năng cố định (`cmd power set-fixed-performance-mode-enabled`) và dọn app nền (`am kill-all`).
3. **Tâm ngắm nổi (Custom Crosshair Overlay):**
   - Vẽ tâm ngắm tùy chỉnh (chấm tròn, chữ thập, vòng + chấm, góc ngắm), chỉnh màu, kích thước, độ dày và độ mờ.
4. **Phòng tập vuốt chạm (Touch & Drag Lab):**
   - Đo tốc độ kéo tâm (`px/s`), độ thẳng đường vuốt (`%`), tần số lấy mẫu cảm ứng (`Hz`) và test phản xạ (`ms`).
5. **Độ nhạy Free Fire:**
   - Bộ tính độ nhạy gợi ý theo RAM/màn hình/lực vuốt và lưu nhiều cấu hình cá nhân.

## Tải APK
Vào mục **Releases** trên GitHub để tải file `HTP-v1.0.0-debug.apk`.
