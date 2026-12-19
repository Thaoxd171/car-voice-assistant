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
