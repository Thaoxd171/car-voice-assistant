# car-voice-assistant

## "Phát hành" = ra bản mới và trả link tải
Khi người dùng nói "phát hành":
1. Commit + push thay đổi (nếu có) lên `main`.
2. Lấy tag mới nhất (`git describe --tags --abbrev=0`), tăng số cuối (v0.1.0 → v0.1.1) trừ khi người dùng nêu version.
3. `git tag vX.Y.Z && git push origin vX.Y.Z`.
4. Theo dõi GitHub Actions (`gh run watch`) tới khi pass; lỗi thì sửa rồi tag lại.
5. Kiểm tra link trả HTTP 200, rồi báo cho người dùng:
   - Link tải: https://github.com/Thaoxd171/car-voice-assistant/releases/latest/download/car-voice-assistant.apk
   - Version vừa phát hành và thay đổi chính.

## Đọc thông tin đầu xe (Gotech)
App tự gửi báo cáo JSON lên nhánh `reports` (thư mục `reports/`) mỗi lần mở app hoặc bấm nút mic vô lăng.
Khi cần biết về đầu xe (model, Android, màn hình, app đã cài, app nào nhận VOICE_COMMAND/ASSIST, YouTube, giọng nói):
```bash
git fetch -q origin reports
git ls-tree --name-only origin/reports reports/ | tail -5      # mới nhất ở cuối
git show origin/reports:reports/<file>.json
```
Token ghi báo cáo: secret `REPORT_TOKEN` (fine-grained PAT, chỉ repo này, Contents: write), gắn vào APK lúc build.

## Nút mic vô lăng (đã xác nhận trên xe, v0.3.2)
Nút mic gửi `android.intent.action.VOICE_ASSIST` từ `com.syu.ms`, flags `0x10a00000`
(NEW_TASK | RESET_TASK_IF_NEEDED | EXCLUDE_FROM_RECENTS). VoiceActivity phải ở task riêng
(`taskAffinity` + `singleTask`), nếu không Android chỉ đưa task cũ của app ra trước.
`scripts/device-test.sh` (workflow Device test) giả lập đúng tín hiệu này trên máy ảo Android 10.
