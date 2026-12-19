# uso: run.sh gioco "parti" [opzioni cfg]
export MSYS_NO_PATHCONV=1
A=<ANDROID_SDK>/platform-tools/adb.exe; P=io.github.nelloascioneweb.retrodex; F=/data/data/$P/files
case $1 in reunion) G="games/Pok_mon Reunion Trilogie";; opalo) G="games/OPALO V2.11/Pokemon Opalo V2.11";; fireash) G="games/Pokemon Fire Ash 3.7.1/Pokemon Fire Ash 3.7";; reborn) G="games/Reborn-19.5.0-windows";; ut) G="games/UnbreakableTies/Pokemon Unbreakable Ties 4.9.1 (ENG)";;
 xeno) G="games/Xenoverse";; esac
cd $HOME/rdx-check/qa
$A shell am force-stop $P
(echo "\$RETRODEX_LANG = 'it'"; cat <RETRODEX_REPO>/modules/retrodex-engine/android/src/main/assets/retrodex/win32_wrap.rb; [ $1 = xeno ] && cat xeno/fix.rb xeno/qa_extra.rb; cat qa_core.rb; cat qa_*.rb | sed '1,/^# ==== QA harness/d' > /dev/null; for f in x_*.rb; do cat $f; done; [ $1 = xeno ] && cat xeno/qa_late.rb; case " $2 " in *" play "*|*" data "*|*" strip "*) cat y_play.rb;; esac; case " $2 " in *" audio "*|*" images "*) cat y_media.rb;; esac; case " $2 " in *" snap "*) cat y_snap.rb;; esac; case " $2 " in *" strip "*) cat y_strip.rb;; esac) > preload.rb
parts=$(for p in $2; do printf ':%s,' $p; done)
echo "{game: '$1', parts: [$parts], $3}" > cfg.rb
U=$($A shell stat -c %U $F | tr -d '\r')
$A shell "mkdir -p $F/qa $F/retrodex"
$A push preload.rb $F/retrodex/win32_wrap.ota.rb >/dev/null; $A push cfg.rb $F/qa/cfg.rb >/dev/null
$A shell "chown -R $U:$U $F/qa $F/retrodex; restorecon -R $F/qa $F/retrodex; input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard"
$A shell "rm -f $F/qa/$1/done.txt; [ -z \"$CLEAN\" ] || rm -rf $F/qa/$1"
$A logcat -c
$A shell "am start -n $P/com.mkxpz.MainActivity --es gamePath '$F/$G'"
