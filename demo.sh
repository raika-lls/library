app=kz.team.bookdiary
adb shell settings put global hide_error_dialogs 1
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 0
adb shell am force-stop $app
python3 ../demo/demo.py
adb push /tmp/prefs.xml /data/local/tmp/prefs.xml
adb shell run-as $app cp /data/local/tmp/prefs.xml shared_prefs/bookdiary.xml
adb shell input keyevent KEYCODE_BACK
adb shell am start -n $app/.MainActivity
sleep 8
adb shell input tap 540 2150
sleep 3
adb exec-out screencap -p > shots/12-shelf-a.png
adb shell input swipe 540 1800 540 500 600
sleep 3
adb exec-out screencap -p > shots/13-shelf-b.png
