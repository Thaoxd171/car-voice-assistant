# Car Voice Assistant (Trợ lý giọng nói cho đầu màn hình ô tô)

App Android cho đầu màn hình ô tô Gotech (Android thường, không phải Android Automotive).

## Mục đích

Mục tiêu cuối: bấm nút mic trên vô lăng → app nghe tiếng Việt → điều khiển app khác (trước mắt: tìm kiếm trên YouTube).

**Bước 1 (bản hiện tại):** chỉ kiểm tra nút mic trên vô lăng có mở được app này hay không.
Khi được mở từ nút vô lăng, app hiện chữ to **"Đã nhận nút vô lăng"**, tên action nhận được
(`VOICE_COMMAND`, `ASSIST`, `SEARCH_LONG_PRESS`, `VOICE_ASSIST` hoặc `VOICE_SEARCH_HANDS_FREE`) và giờ hiện tại. Chưa có nhận giọng nói.

## Cài trên xe (không cần USB)

1. Mở trình duyệt trên đầu xe, vào link (luôn là bản mới nhất):

   https://github.com/Thaoxd171/car-voice-assistant/releases/latest/download/car-voice-assistant.apk

2. Tải xong, mở file `car-voice-assistant.apk`.
3. Nếu bị chặn: cho phép trình duyệt **"Cài ứng dụng không rõ nguồn gốc"** (Cài đặt → Bảo mật, hoặc theo hộp thoại hiện ra), rồi mở lại file.
4. Bấm **Cài đặt**. Bản mới cài đè lên bản cũ được (cùng chữ ký), không cần gỡ.

## Đặt app làm mặc định cho nút mic vô lăng

Hiện nút mic đang mở Google voice search. Để nút mở app này:

1. Bấm nút mic trên vô lăng. Nếu hiện hộp **"Mở bằng"**, chọn **Trợ lý giọng nói xe** rồi chọn **Luôn luôn**.
2. Nếu nút vẫn mở thẳng Google (không hỏi): vào **Cài đặt → Ứng dụng → Google → Mở theo mặc định → Xoá mặc định**, rồi bấm lại nút mic để hộp "Mở bằng" hiện ra.
3. Nếu đầu xe có mục **Cài đặt → Ứng dụng → Ứng dụng mặc định → Trợ lý kỹ thuật số / Ứng dụng hỗ trợ**: chọn app này ở đó.
4. Cách cuối (nếu các cách trên không có): tắt (Disable) app Google để nút mic phải hỏi app khác.

Màn hình chính của app có nút **"Mở Cài đặt ứng dụng mặc định"** để vào nhanh.

## Trợ năng: tự bỏ qua quảng cáo

Bật một lần: mở app → **Bật Trợ năng** → chọn **Trợ lý giọng nói xe** → gạt Bật. Khi YouTube hiện nút "Bỏ qua", app tự bấm.

Trên đầu xe Gotech, Trợ năng bị tắt lại sau một thời gian (báo cáo xe 26-12-2026). Để app tự bật lại, cấp quyền **một lần** từ máy tính đã nối adb với đầu xe:

```bash
adb shell pm grant com.thao.carvoice android.permission.WRITE_SECURE_SETTINGS
```

Chưa cấp quyền: bấm nút mic lúc Trợ năng tắt sẽ hiện nhắc màu đỏ và nút bật.

## Debug: xem nút vô lăng gửi intent gì

Kết nối adb với đầu xe (qua Wi-Fi: `adb connect <ip-đầu-xe>:5555`, nếu đầu xe bật ADB qua mạng), rồi:

```bash
adb logcat | grep -i "START u0"
```

Bấm nút mic trên vô lăng, dòng `START u0 {act=...}` cho biết action và app được mở.
Trên Windows PowerShell dùng: `adb logcat | Select-String -Pattern "START u0"`.

App cũng ghi log riêng với tag `CarVoice`: `adb logcat -s CarVoice`.

## Phát hành bản mới

```bash
git tag v0.1.1
git push origin v0.1.1
```

GitHub Actions (`.github/workflows/release.yml`) tự build APK debug, tạo Release và đính file `car-voice-assistant.apk`.
`versionName` lấy từ tag, `versionCode` lấy từ số lần chạy workflow (luôn tăng).

## Cấu trúc

- `app/src/main/java/com/thao/carvoice/MainActivity.kt` – màn hình chính: tên app, phiên bản, hướng dẫn.
- `app/src/main/java/com/thao/carvoice/VoiceActivity.kt` – nhận intent từ nút vô lăng.
- `app/src/main/java/com/thao/carvoice/Ui.kt` – giao diện chung (nền tối, chữ to).
- `app/debug.keystore.p12` – keystore debug cố định (mật khẩu `android`) để các bản cài đè được lên nhau. Chỉ dùng cho bản debug.

## Báo cáo đầu xe lên GitHub

Mỗi lần mở app hoặc bấm nút mic vô lăng, app gửi một file JSON (model, Android, màn hình, app đã cài,
app nào nhận nút mic / tìm kiếm / giọng nói, YouTube, micro...) vào nhánh
[`reports`](https://github.com/Thaoxd171/car-voice-assistant/tree/reports/reports).
Không gửi số serial, Android ID, tài khoản, Wi-Fi hay vị trí.

Quyền ghi dùng secret `REPORT_TOKEN` của repo (fine-grained token chỉ cho repo này, quyền Contents: Read and write),
được gắn vào APK lúc build. Muốn chặn gửi: xoá/thu hồi token trên GitHub.

## Tự cập nhật

Mỗi lần mở app (hoặc bấm **Kiểm tra cập nhật**), app hỏi GitHub bản mới nhất. Có bản mới thì app tự tải APK
và mở màn hình cài đặt của Android, chỉ cần bấm **Cài đặt**. Lần đầu Android hỏi cho phép app
"Cài ứng dụng không rõ nguồn": bật lên rồi quay lại app.
Bấm **Huỷ** thì app không tự hỏi lại bản đó cho tới khi mở lại app hoặc bấm **Kiểm tra cập nhật**.
