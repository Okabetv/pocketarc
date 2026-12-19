# go.sh [secondi]: avvia Xenoverse con preload + fix.rb e mostra il log
export MSYS_NO_PATHCONV=1; A=<ANDROID_SDK>/platform-tools/adb.exe; P=io.github.nelloascioneweb.retrodex; F=/data/data/$P/files
cd $HOME/rdx-check/qa/xeno
(echo "\$RETRODEX_LANG = 'it'"; cat <RETRODEX_REPO>/modules/retrodex-engine/android/src/main/assets/retrodex/win32_wrap.rb fix.rb $EXTRA) > pre.rb
$A shell am force-stop $P; $A push pre.rb $F/retrodex/win32_wrap.ota.rb >/dev/null
U=$($A shell stat -c %U $F | tr -d '\r'); $A shell "chown $U:$U $F/retrodex/win32_wrap.ota.rb; restorecon $F/retrodex/win32_wrap.ota.rb; input keyevent KEYCODE_WAKEUP"
$A logcat -c; $A shell "am start -n $P/com.mkxpz.MainActivity --es gamePath '$F/games/Xenoverse'" >/dev/null
sleep ${1:-40}; $A logcat -d -s mkxp:V AndroidRuntime:E DEBUG:V libc:F > log.txt; grep -v "missing file" log.txt | grep -n "Retrodex\]\|Error\|error\|from " | head -40; $A exec-out screencap -p > s.png
