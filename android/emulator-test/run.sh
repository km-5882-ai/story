#!/bin/bash
# 가상 휴대폰에서 설치용 앱을 처음부터 끝까지 써 본다. 카카오톡 자리에는 받은 파일을 기록만 하는 대역을 깐다.
cd "$(dirname "$0")"; OUT=${OUT:-/tmp/shots}; mkdir -p "$OUT"; D="node drive.js"; APP=com.antlinc.story; FAIL=0
ok(){ if [[ "$2" == *"$3"* ]]; then echo "PASS $1"; else echo "FAIL $1 :: $2"; FAIL=1; fi; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; }
open(){ adb shell am start -W -n $APP/.MainActivity >/dev/null; sleep 6; }
B=$(ls -d $ANDROID_HOME/build-tools/* | sort -V | tail -1); J=$ANDROID_HOME/platforms/android-36/android.jar
$B/aapt2 link -I $J --manifest AndroidManifest.xml -o /tmp/f.apk && javac -d /tmp/fc -cp $J --release 17 $(find src -name '*.java') && $B/d8 --lib $J --output /tmp $(find /tmp/fc -name '*.class') && (cd /tmp && zip -q f.apk classes.dex) && $B/zipalign -f 4 /tmp/f.apk /tmp/fake.apk
[ -f /tmp/k.jks ] || keytool -genkeypair -keystore /tmp/k.jks -alias a -keyalg RSA -storepass 123456 -dname CN=t 2>/dev/null
$B/apksigner sign --ks /tmp/k.jks --ks-pass pass:123456 /tmp/fake.apk
adb install -r /tmp/fake.apk; adb install -r ../app/build/outputs/apk/debug/app-debug.apk
open; shot 1-home; $D "location.href+isSecureContext+' app:'+!!APP" "[innerWidth,innerHeight,document.documentElement.scrollHeight]" "pickType()"
ok "인터넷이 막혀 있음" "$($D "fetch('https://example.com').then(r=>r.status,e=>'blocked')")" '"blocked"'
$D "document.getElementById('start').click()"; sleep 4; shot 2-permission
adb shell uiautomator dump /sdcard/u.xml >/dev/null; ok "마이크 허용을 물음" "$(adb shell cat /sdcard/u.xml)" permission_allow
adb shell input keyevent BACK; sleep 1; adb shell am force-stop $APP; adb shell pm grant $APP android.permission.RECORD_AUDIO
open; $D "document.getElementById('start').click()" 7000 "document.getElementById('time').textContent"; shot 3-recording
ok "녹음 중 화면 켜둠" "$(adb shell dumpsys window windows | grep -A25 $APP/ )" KEEP_SCREEN_ON
adb shell input keyevent BACK; sleep 1; ok "녹음 중 뒤로 가기 무시" "$($D "!document.getElementById('recording').hidden")" true
$D "document.getElementById('stop').click()" 2500; shot 4-saved; ok "저장됨" "$($D "document.getElementById('savedText').textContent")" 저장했어요
SIZE=$($D "last.blob.size" | tail -1 | grep -oE '[0-9]+$'); adb logcat -c; $D "document.getElementById('send').click()"; sleep 5; shot 5-kakao
L=$(adb logcat -d -s FakeKakao); echo "$L" | tail -1; ok "카톡 대역이 바로 열려 같은 크기의 파일을 받음" "$L" "bytes=$SIZE size=$SIZE"
ok "고르는 창 없이 카톡이 맨 위" "$(adb shell dumpsys activity activities | grep -m1 -i ResumedActivity)" RecentExcludeIntentFilterActivity
adb shell input keyevent BACK; sleep 2; ok "돌아오면 넘겼다고 알림" "$($D "document.getElementById('savedText').textContent")" 넘겼어요
$D "document.getElementById('toHome').click()" 500 "document.getElementById('start').click()"; sleep 9; adb shell am force-stop $APP
open; $D "openList()" 1000; shot 6-list; ok "앱이 갑자기 꺼져도 두 이야기가 남음" "$($D "document.querySelectorAll('#items li').length")" "=> 2"
ok "다시 듣기" "$($D "document.querySelector('#items li:last-child .line').click()" 1500 "!!player&&!player.error&&player.currentTime>0")" "=> true"
adb shell input keyevent BACK; sleep 1; ok "뒤로 가면 처음으로" "$($D "!document.getElementById('home').hidden")" true
adb shell input keyevent BACK; sleep 2; ok "한 번 더 누르면 앱에서 나감" "$(adb shell dumpsys activity activities | grep -m1 -i ResumedActivity | grep -c $APP)" 0
adb uninstall com.kakao.talk >/dev/null; open; $D "openList()" 1000 "document.querySelector('#items li .solid').click()" 1500; shot 7-nokakao
ok "카톡이 없으면 자녀에게 안내" "$($D "document.getElementById('dT').textContent")" "카카오톡이 없어요"
adb logcat -d | grep -E "FATAL|AndroidRuntime" | head; exit $FAIL
