#!/bin/bash
status=0
gradle connectedDebugAndroidTest || status=1
adb logcat -d -s QA TestRunner AndroidRuntime | tail -60
cat app/build/outputs/androidTest-results/connected/debug/*.xml | head -40
adb logcat -c
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell monkey -p kz.team.bookdiary -c android.intent.category.LAUNCHER --throttle 100 --pct-syskeys 0 -s 7 5000 | tail -8 || status=1
adb shell svc wifi disable; adb shell svc data disable
adb shell monkey -p kz.team.bookdiary -c android.intent.category.LAUNCHER --throttle 100 --pct-syskeys 0 -s 99 3000 | tail -8 || status=1
echo "=== crashes ==="
adb logcat -d | grep -A15 -E "FATAL EXCEPTION|ANR in kz.team" | head -60
exit $status
