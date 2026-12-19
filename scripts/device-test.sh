#!/usr/bin/env bash
# Giả lập các cách nút mic vô lăng có thể gọi app, ghi lại activity đang hiện, ảnh màn hình và log.
set -u
OUT=device-test-out; mkdir -p $OUT
PKG=com.thao.carvoice
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell settings put system font_scale 1.8   # giống đầu xe
adb logcat -c

top() { adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" | head -2; }
shot() { adb exec-out screencap -p > $OUT/$1.png; echo "--- $1: $(top)"; }
FAILS=0
expect_voice() {
  if top | grep -q "$PKG/.VoiceActivity"; then echo "PASS $1"; else echo "FAIL $1: không mở VoiceActivity"; FAILS=$((FAILS+1)); fi
}

echo "== 1. Mở app (MainActivity)"
adb shell am start -W -n $PKG/.MainActivity; sleep 4; shot 1_main

echo "== 2. VOICE_ASSIST khi app đang mở (FLAG_ACTIVITY_NEW_TASK)"
adb shell am start -W -a android.intent.action.VOICE_ASSIST -f 0x10000000; sleep 4; shot 2_voice_assist_app_open; expect_voice "VOICE_ASSIST khi app đang mở"

echo "== 3. Về màn hình chính rồi VOICE_ASSIST"
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell am start -W -a android.intent.action.VOICE_ASSIST -f 0x10000000; sleep 4; shot 3_voice_assist_from_home; expect_voice "VOICE_ASSIST từ màn hình chính"

echo "== 4. Phím KEYCODE_VOICE_ASSIST (231) từ màn hình chính"
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell input keyevent 231; sleep 4; shot 4_keycode_voice_assist; expect_voice "phím VOICE_ASSIST từ màn hình chính"

echo "== 5. Phím KEYCODE_VOICE_ASSIST khi app đang mở"
adb shell am start -W -n $PKG/.MainActivity; sleep 3
adb shell input keyevent 231; sleep 4; shot 5_keycode_app_open; expect_voice "phím VOICE_ASSIST khi app đang mở"

echo "== 6. android.speech.action.WEB_SEARCH từ màn hình chính"
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell am start -W -a android.speech.action.WEB_SEARCH -f 0x10000000; sleep 4; shot 6_speech_web_search
expect_voice "speech WEB_SEARCH"

echo "== Resolve VOICE_ASSIST"
adb shell cmd package resolve-activity -a android.intent.action.VOICE_ASSIST | head -5

adb logcat -d > $OUT/logcat.txt
echo "== Crash / CarVoice log"
grep -E "FATAL|AndroidRuntime|CarVoice|START u0" $OUT/logcat.txt | head -80
echo "== Kết quả: $FAILS FAIL"
exit $FAILS
