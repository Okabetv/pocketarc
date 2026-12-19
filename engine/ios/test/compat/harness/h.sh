S=<SCRATCH>
export MSYS_NO_PATHCONV=1
PK=io.github.nelloascioneweb.retrodex
a(){ <ANDROID_SDK>/platform-tools/adb.exe -s emulator-5554 "$@"; }
shot(){ a exec-out screencap -p > $S/shots/$1.png; }
rl(){ a logcat -d | grep -a -E 'mkxp|Retrodex|ruby' | grep -vE 'resolv' | cut -c34-400 | tail -${1:-20}; }
p(){ a shell input tap $1 $2; sleep ${3:-0.6}; }
GD=/data/data/$PK/files/games
put(){ a push "$1" /data/local/tmp/x > /dev/null; a shell "cat /data/local/tmp/x > '$2'; rm /data/local/tmp/x"; }
RB=<RETRODEX_REPO>/modules/retrodex-engine/android/src/main/assets/retrodex/win32_wrap.rb
mkpre(){ { echo "\$RETRODEX_LANG = '${LANGX:-it}'"; cat <RETRODEX_REPO>/modules/retrodex-engine/android/src/main/assets/retrodex/win32_wrap.rb | tr -d '\r'; [ -f $S/extra.rb ] && cat $S/extra.rb; } > $S/pre.rb; put $S/pre.rb /data/data/$PK/files/retrodex/win32_wrap.ota.rb; }
# launch game folder name
lg(){ a shell am force-stop $PK; sleep 1; mkpre; a logcat -c; a shell am start -n $PK/com.mkxpz.MainActivity --es gamePath "'$GD/$1'" >/dev/null; sleep ${2:-20}; }
# tap gamepad buttons (landscape 2220x1080)
t(){ for x in "$@"; do case $x in A) q="2105 815";; B) q="1947 973";; X) q="1947 658";; Y) q="1790 815";; L) q="158 92";; R) q="2062 92";; SELECT) q="158 207";; START) q="2062 207";; U) q="263 662";; D) q="263 962";; LE) q="110 815";; RI) q="410 815";; esac; a shell input swipe $q $q ${MS:-120}; sleep ${W:-0.8}; done; }
ZG="POKEMON Z V2.13/POKEMON Z V2.13/Pokemon Z V2.13"
m(){ powershell -NoProfile -ExecutionPolicy Bypass -File "<SCRATCH>/mont.ps1" $1 $2; }
cr(){ powershell -NoProfile -ExecutionPolicy Bypass -File "<SCRATCH>/crop.ps1" "$@"; }
# run ruby in the running game: rr 'code'  (waits for result)
rr(){ printf '%s' "$1" > $S/cmd.rb; a shell rm -f /data/data/$PK/files/retrodex/cmd.out; a push $S/cmd.rb /data/local/tmp/cmd.rb >/dev/null; a shell "cp /data/local/tmp/cmd.rb /data/data/$PK/files/retrodex/cmd.rb; chmod 666 /data/data/$PK/files/retrodex/cmd.rb"; for i in $(seq 1 ${RW:-20}); do sleep 0.5; if a shell "test -f /data/data/$PK/files/retrodex/cmd.out"; then a shell cat /data/data/$PK/files/retrodex/cmd.out; echo; return; fi; done; echo TIMEOUT; }
