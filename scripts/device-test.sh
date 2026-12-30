#!/usr/bin/env bash
# Giả lập các cách nút mic vô lăng có thể gọi app, ghi lại activity đang hiện, ảnh màn hình và log.
set -u
OUT=device-test-out; mkdir -p $OUT
PKG=com.thao.carvoice
echo "== Cài APK"
for i in 1 2 3; do timeout 180 adb install -r app/build/outputs/apk/debug/app-debug.apk && break; echo "cài lần $i lỗi/treo, thử lại"; adb kill-server; adb start-server; adb wait-for-device; done
adb shell settings put system font_scale 1.8   # giống đầu xe
adb shell pm grant $PKG android.permission.RECORD_AUDIO
# Bật Trợ năng của app (trên xe người dùng bật tay một lần)
adb shell settings put secure enabled_accessibility_services $PKG/$PKG.ScreenControlService
adb shell settings put secure accessibility_enabled 1
adb logcat -c

top() { adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" | head -2; }
shot() { adb exec-out screencap -p > $OUT/$1.png; echo "--- $1: $(top)"; }
FAILS=0
expect_voice() {
  if top | grep -q "$PKG/.VoiceActivity"; then echo "PASS $1"; else echo "FAIL $1: không mở VoiceActivity"; FAILS=$((FAILS+1)); fi
}

echo "== 1. Mở app (MainActivity)"
timeout 60 adb shell am start -W -n $PKG/.MainActivity; sleep 4; shot 1_main

echo "== 2. VOICE_ASSIST khi app đang mở (FLAG_ACTIVITY_NEW_TASK)"
timeout 60 adb shell am start -W -a android.intent.action.VOICE_ASSIST -f 0x10000000; sleep 4; shot 2_voice_assist_app_open; expect_voice "VOICE_ASSIST khi app đang mở"

echo "== 3. Về màn hình chính rồi VOICE_ASSIST"
adb shell input keyevent KEYCODE_HOME; sleep 2
timeout 60 adb shell am start -W -a android.intent.action.VOICE_ASSIST -f 0x10000000; sleep 4; shot 3_voice_assist_from_home; expect_voice "VOICE_ASSIST từ màn hình chính"

echo "== 4. Phím KEYCODE_VOICE_ASSIST (231) từ màn hình chính"
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell input keyevent 231; sleep 4; shot 4_keycode_voice_assist; expect_voice "phím VOICE_ASSIST từ màn hình chính"

echo "== 5. Phím KEYCODE_VOICE_ASSIST khi app đang mở"
timeout 60 adb shell am start -W -n $PKG/.MainActivity; sleep 3
adb shell input keyevent 231; sleep 4; shot 5_keycode_app_open; expect_voice "phím VOICE_ASSIST khi app đang mở"

echo "== 6. android.speech.action.WEB_SEARCH từ màn hình chính"
adb shell input keyevent KEYCODE_HOME; sleep 2
timeout 60 adb shell am start -W -a android.speech.action.WEB_SEARCH -f 0x10000000; sleep 4; shot 6_speech_web_search
expect_voice "speech WEB_SEARCH"

# Các cách đầu xe có thể đã mở app trước đó (task của MainActivity có sẵn ở nền).
for mode in "launcher:0x10200000" "installer:0x10000000" "recents:0x10100000"; do
  name=${mode%%:*}; flags=${mode#*:}
  echo "== 7.$name Mở app kiểu $name ($flags), về Home, rồi VOICE_ASSIST"
  adb shell am force-stop $PKG; sleep 1
  timeout 60 adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $PKG/.MainActivity -f $flags; sleep 3
  adb shell input keyevent KEYCODE_HOME; sleep 2
  timeout 60 adb shell am start -W -a android.intent.action.VOICE_ASSIST -f 0x10000000; sleep 3; shot 7_${name}_home
  expect_voice "VOICE_ASSIST sau khi mở app kiểu $name (app ở nền)"
  echo "== 8.$name App đang mở kiểu $name rồi VOICE_ASSIST"
  adb shell am force-stop $PKG; sleep 1
  timeout 60 adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $PKG/.MainActivity -f $flags; sleep 3
  timeout 60 adb shell am start -W -a android.intent.action.VOICE_ASSIST -f 0x10000000; sleep 3; shot 8_${name}_open
  expect_voice "VOICE_ASSIST khi app đang mở kiểu $name"
  echo "== 8b.$name Đúng tín hiệu thật của nút mic xe FYT (com.syu.ms, flags 0x10a00000)"
  adb shell input keyevent KEYCODE_HOME; sleep 2
  timeout 60 adb shell am start -W -a android.intent.action.VOICE_ASSIST -f 0x10a00000; sleep 3; shot 8b_${name}_fyt
  expect_voice "VOICE_ASSIST cờ thật của xe kiểu $name"
  echo "== 9.$name Bấm nút mic lần 2 (VoiceActivity đã có sẵn)"
  adb shell input keyevent KEYCODE_HOME; sleep 2
  timeout 60 adb shell am start -W -a android.intent.action.VOICE_ASSIST -f 0x10000000; sleep 3
  expect_voice "VOICE_ASSIST lần 2 kiểu $name"
done
# Cất nhật ký vào file rồi mới xoá, để phần kiểm lỗi cuối bài vẫn thấy mọi ca trước.
keep_log() { adb logcat -d >> $OUT/logcat.txt; adb logcat -c; }
check() { if eval "$2"; then echo "PASS $1"; else echo "FAIL $1"; FAILS=$((FAILS+1)); fi; }
A11Y=$PKG/$PKG.ScreenControlService
a11y_on() { adb shell settings get secure enabled_accessibility_services | grep -q "$PKG"; }
wait_service() { for _ in $(seq 20); do adb logcat -d -s CarVoice | grep -q "Trợ năng đã bật" && return 0; sleep 1; done; echo "(dịch vụ chưa chạy sau 20 giây)"; }

echo "== 10. Tự bỏ qua quảng cáo trên YouTube giả"
timeout 180 adb install -r fakeyoutube/build/outputs/apk/debug/fakeyoutube-debug.apk
keep_log
adb shell am force-stop $PKG   # như đầu xe dừng app; bật lại từ đầu
sleep 3   # Android gỡ Trợ năng của app vừa bị dừng hơi chậm: bật lại ngay thì bị gỡ mất
echo "Trợ năng sau khi app bị dừng: [$(adb shell settings get secure enabled_accessibility_services)]"
adb shell settings delete secure enabled_accessibility_services; sleep 1
adb shell settings put secure enabled_accessibility_services $A11Y
adb shell settings put secure accessibility_enabled 1
wait_service
echo "Trợ năng trước khi thử quảng cáo: [$(adb shell settings get secure enabled_accessibility_services)]"
for mode in button text none; do
  keep_log
  adb shell am force-stop com.google.android.youtube
  timeout 60 adb shell am start -W -n com.google.android.youtube/com.thao.fakeyoutube.AdActivity --es mode $mode
  sleep 12; shot 10_ad_$mode
  L=$(adb logcat -d -s FakeYT CarVoice); echo "$L" | grep -E "FakeYT|Bỏ qua|bỏ qua"
  n=$(echo "$L" | grep -c SKIP_CLICKED)
  want=1; [ $mode = none ] && want=0
  check "quảng cáo kiểu $mode: bấm Bỏ qua $n lần (cần $want)" "[ $n -eq $want ]"
  check "quảng cáo kiểu $mode: không bấm vào quảng cáo, không bấm lúc đếm ngược" "! echo \"\$L\" | grep -qE 'AD_CLICKED|SKIP_TOO_EARLY'"
done

echo "== 11. Trợ năng bị tắt, app CHƯA có quyền tự bật: nút mic phải hiện nhắc"
adb shell am force-stop $PKG
adb shell settings delete secure enabled_accessibility_services
timeout 60 adb shell am start -W -a android.intent.action.VOICE_ASSIST -f 0x10a00000; sleep 4; shot 11_a11y_off
adb shell uiautomator dump /sdcard/ui11.xml >/dev/null 2>&1
UI=$(adb shell cat /sdcard/ui11.xml)
check "hiện nhắc Trợ năng đang TẮT" "echo \"\$UI\" | grep -q 'Trợ năng đang TẮT'"
check "có nút Bật Trợ năng" "echo \"\$UI\" | grep -qE 'text=\"(Bật Trợ năng|BẬT TRỢ NĂNG)\"'"
check "chưa có quyền thì không tự bật" "! a11y_on"

echo "== 12. Trợ năng bị tắt, app ĐÃ có quyền tự bật: bấm nút mic là bật lại"
adb shell pm grant $PKG android.permission.WRITE_SECURE_SETTINGS
adb shell am force-stop $PKG
adb shell settings delete secure enabled_accessibility_services
keep_log
timeout 60 adb shell am start -W -a android.intent.action.VOICE_ASSIST -f 0x10a00000; sleep 5; shot 12_a11y_restored
check "Trợ năng được bật lại trong Cài đặt" a11y_on
check "dịch vụ chạy lại thật" "adb logcat -d -s CarVoice | grep -q 'Trợ năng đã bật'"

echo "== Event log trong app"
adb shell run-as $PKG cat shared_prefs/event_log.xml 2>/dev/null | head -c 3000; echo

echo "== Resolve VOICE_ASSIST"
adb shell cmd package resolve-activity -a android.intent.action.VOICE_ASSIST | head -5

keep_log
echo "== Crash / CarVoice log"
grep -E "FATAL|AndroidRuntime|CarVoice|START u0" $OUT/logcat.txt | head -80
if grep -q "FATAL EXCEPTION" $OUT/logcat.txt && grep -A3 "FATAL EXCEPTION" $OUT/logcat.txt | grep -q "$PKG"; then
  echo "FAIL app bị dừng vì lỗi (FATAL EXCEPTION)"; grep -A20 "FATAL EXCEPTION" $OUT/logcat.txt | head -40; FAILS=$((FAILS+1))
else echo "PASS không có lỗi làm app dừng"; fi
if grep -q "Trợ năng đã bật" $OUT/logcat.txt; then echo "PASS dịch vụ Trợ năng chạy"; else echo "FAIL dịch vụ Trợ năng không chạy"; FAILS=$((FAILS+1)); fi
echo "== Trạng thái màn hình nút mic (máy ảo không có Google: phải báo lỗi gọn, không dừng app)"
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml | grep -o 'text="[^"]*"' | head -10
echo "== Kết quả: $FAILS FAIL"
exit $FAILS
