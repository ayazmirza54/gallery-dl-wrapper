#!/usr/bin/env bash
# Drives the app in the CI emulator and saves screenshots + logcat to shots/.
set -x
APK=$1
PKG=dev.ayazmirza.gdl
SAMPLE="https://raw.githubusercontent.com/${GITHUB_REPOSITORY}/${GITHUB_SHA}/ci/sample.jpg"
mkdir -p shots

shot() { sleep "${2:-3}"; adb exec-out screencap -p > "shots/$1.png"; }
tap() {
  # emulator system "isn't responding" popups otherwise swallow the tap
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null
  sleep 1
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null && adb pull /sdcard/ui.xml /tmp/ui.xml > /dev/null
  xy=$(python3 ci/tap.py /tmp/ui.xml "$1") && adb shell input tap $xy
}

adb install -r -g "$APK"
adb logcat -c
adb shell am start -n $PKG/.MainActivity
shot 1-home 10
adb shell am start -n $PKG/.MainActivity -a android.intent.action.SEND -t text/plain \
  --es android.intent.extra.TEXT "\"Look at this $SAMPLE\""
shot 2-configure 4
tap "Download"
shot 3-downloading 2
shot 4-done 25
tap "Downloads"
shot 5-downloads 5
adb shell input keyevent BACK
sleep 2
tap "Settings"
shot 6-settings 4
adb shell cmd uimode night yes
shot 7-settings-dark 4
adb shell input keyevent BACK
shot 8-home-dark 3

# Instagram: share a post link while logged out -> login prompt in the sheet, then the login page
adb shell cmd uimode night no
adb shell am start -n $PKG/.MainActivity -a android.intent.action.SEND -t text/plain \
  --es android.intent.extra.TEXT "https://www.instagram.com/p/C0nLx1yRk2T/?igsh=MTIzNDU2"
shot 9-instagram-configure 5
tap "Log in"
shot 10-instagram-login 15
tap "Paste session"
shot 10b-paste-session 3
adb shell input keyevent BACK
sleep 1
adb shell input keyevent BACK
shot 11-back-home 3

adb logcat -d > shots/logcat.txt
adb logcat -d -b crash > shots/crash.txt
exit 0
