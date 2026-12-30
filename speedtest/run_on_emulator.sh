#!/usr/bin/env bash
# Seeds the emulator with files, then runs the old and new builds in turn.
set -euo pipefail
COUNT=${1:-30000}; ROUNDS=${2:-4}; PKG=com.tk.quicksearch.debug
adb root; adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 2; done
until adb shell ls /data/media/0/Download >/dev/null 2>&1; do sleep 2; done
python3 speedtest/make_files.py "$COUNT" /tmp/qs.tar
adb push /tmp/qs.tar /data/local/tmp/qs.tar
adb shell 'cd /data/media/0/Download && tar xf /data/local/tmp/qs.tar && chown -R media_rw:media_rw qs && restorecon -R qs; rm /data/local/tmp/qs.tar'
time adb shell content call --uri content://media --method scan_volume --arg external_primary
echo "files seen by Android: $(adb shell content query --uri content://media/external/file --projection _id | wc -l)"
mkdir -p results
for round in $(seq "$ROUNDS"); do
  for v in old new; do
    adb install -r -g "apks/$v/app.apk" >/dev/null; adb install -r "apks/$v/test.apk" >/dev/null
    adb shell appops set $PKG MANAGE_EXTERNAL_STORAGE allow
    adb shell cmd package compile -m speed -f $PKG; sleep 10
    adb shell am instrument -w -e class com.tk.quicksearch.search.data.FileSearchSpeedTest $PKG.test/androidx.test.runner.AndroidJUnitRunner | tee "results/$v-$round.log"
    grep -q '^OK' "results/$v-$round.log"
    adb exec-out cat "/data/media/0/Android/data/$PKG/files/speed.txt" > "results/$v-$round.txt"
  done
done
python3 speedtest/compare.py results "$ROUNDS"
