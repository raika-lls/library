#!/bin/bash
# Проверка на эмуляторе: FlowTest, затем случайные нажатия и отчёт LeakCanary.
app=kz.team.bookdiary
status=0
adb logcat -G 16M
adb shell mkdir -p /data/local/tmp/shots
gradle connectedDebugAndroidTest || status=1

# В тестах LeakCanary выключен, поэтому утечки ищем в обычном запуске приложения
adb logcat -c
adb install -r app/build/outputs/apk/debug/app-debug.apk
echo "<map><string name='user'>monkey</string></map>" > prefs.xml
adb push prefs.xml /data/local/tmp/prefs.xml
adb shell run-as $app mkdir -p shared_prefs
adb shell run-as $app cp /data/local/tmp/prefs.xml shared_prefs/bookdiary.xml
adb shell monkey -p $app -c android.intent.category.LAUNCHER --throttle 100 --pct-syskeys 0 -s 7 3000 | tail -5
# Поворот пересоздаёт Activity: старая должна уйти из памяти
adb shell am start -n $app/.MainActivity
adb shell settings put system accelerometer_rotation 0
for turn in 1 0 1 0; do adb shell settings put system user_rotation $turn; sleep 3; done
adb shell input keyevent KEYCODE_HOME
sleep 30
adb shell am start -n $app/leakcanary.internal.activity.LeakLauncherActivity
sleep 5
adb shell screencap -p /data/local/tmp/shots/11-leakcanary.png

adb pull /data/local/tmp/shots shots || mkdir -p shots
adb logcat -d > shots/logcat.txt
echo "=== LeakCanary ==="
grep "LeakCanary" shots/logcat.txt | cut -c1-200 | tail -40
echo "=== crashes ==="
if grep -A15 -E "FATAL EXCEPTION|ANR in $app" shots/logcat.txt; then status=1; fi
exit $status
