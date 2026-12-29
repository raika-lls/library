#!/bin/bash
# Проверка на эмуляторе: тесты androidTest, затем случайные нажатия и отчёт LeakCanary.
app=kz.team.bookdiary
status=0
adb logcat -G 16M
# Системные окна эмулятора «не отвечает» не должны перекрывать приложение
adb shell settings put global hide_error_dialogs 1
adb shell mkdir -p /data/local/tmp/shots
gradle connectedDebugAndroidTest assembleRelease || status=1

# В тестах LeakCanary выключен, поэтому утечки ищем в обычном запуске приложения
adb logcat -c
adb install -r app/build/outputs/apk/debug/app-debug.apk
# Готовый аккаунт: случайные нажатия идут по экранам приложения, а не по форме входа
echo '<map><string name="user">monkey</string><string name="password:monkey">00:00</string><string name="data:monkey">{"coins":77,"books":{"m1":{"id":"m1","title":"Ескі кітап","author":"Автор","year":0,"pages":10}},"shelves":{"m1":"READING"}}</string></map>' > prefs.xml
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

# Версия для показа: сжата R8, без LeakCanary. Запускаем её с готовым аккаунтом и измеряем память
adb uninstall $app
adb install app/build/outputs/apk/release/app-release.apk
adb root; sleep 3; adb wait-for-device
adb shell "mkdir -p /data/data/$app/shared_prefs && cp /data/local/tmp/prefs.xml /data/data/$app/shared_prefs/bookdiary.xml && chown -R \$(stat -c %u:%g /data/data/$app) /data/data/$app/shared_prefs && restorecon -R /data/data/$app"
memory() { echo "memory $1: $(adb shell dumpsys meminfo $app | grep 'TOTAL PSS')"; }
echo "=== release ==="
adb shell am start -W -n $app/.MainActivity
sleep 8
adb shell screencap -p /data/local/tmp/shots/12-release.png
adb shell uiautomator dump /data/local/tmp/ui.xml
if adb shell cat /data/local/tmp/ui.xml | grep -q 'text="77"'; then echo "saved account opened"; else echo "SAVED ACCOUNT NOT FOUND"; status=1; fi
# Старая запись уже перенесена в Room. Убиваем процесс: после запуска данные берутся только из файла базы
adb shell "grep -q data:monkey /data/data/$app/shared_prefs/bookdiary.xml" && { echo "ACCOUNT NOT MOVED TO ROOM"; status=1; }
adb shell am force-stop $app
adb shell am start -W -n $app/.MainActivity
sleep 8
adb shell uiautomator dump /data/local/tmp/ui.xml
if adb shell cat /data/local/tmp/ui.xml | grep -q 'text="77"'; then echo "account survived restart"; else echo "ACCOUNT LOST AFTER RESTART"; status=1; fi
memory "after start"
for n in 1 2 3; do
  adb shell monkey -p $app -c android.intent.category.LAUNCHER --throttle 50 --pct-syskeys 0 -s $n 1000 | tail -1
  memory "after $((n * 1000)) taps"
done
adb shell input keyevent KEYCODE_HOME; sleep 10; memory "in background"

adb pull /data/local/tmp/shots shots || mkdir -p shots
adb logcat -d > shots/logcat.txt
echo "=== LeakCanary ==="
grep "LeakCanary" shots/logcat.txt | cut -c1-200 | tail -40
echo "=== crashes ==="
if grep -A15 -E "FATAL EXCEPTION|ANR in $app" shots/logcat.txt; then
  status=1
  # Если приложение зависло, показываем, чем был занят главный поток
  adb shell 'for f in /data/anr/*; do grep -A45 "^\"main\"" $f; done' | cut -c1-200
fi
exit $status
