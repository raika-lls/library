#!/bin/bash
# Запускает FlowTest на эмуляторе и забирает скриншоты и журнал LeakCanary.
status=0
adb logcat -G 16M
adb shell mkdir -p /data/local/tmp/shots
gradle connectedDebugAndroidTest || status=1
adb pull /data/local/tmp/shots shots || mkdir -p shots
adb logcat -d > shots/logcat.txt
grep -A15 "FATAL EXCEPTION" shots/logcat.txt | head -60
exit $status
