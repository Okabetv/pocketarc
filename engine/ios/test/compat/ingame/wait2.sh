# wait2.sh gioco secondi file -> attende DONE, crash o blocco (nessun progresso per 90s)
export MSYS_NO_PATHCONV=1; A=<ANDROID_SDK>/platform-tools/adb.exe; P=io.github.nelloascioneweb.retrodex; D=/data/data/$P/files/qa/$1
l=; n=0
for i in $(seq 1 $(($2/5))); do sleep 5
 $A shell "[ -f $D/done.txt ]" && { echo "$1 FINITO"; break; }
 [ -z "$($A shell pidof $P:engine)" ] && { echo "$1 PROCESSO MORTO"; $A logcat -d -t 300 | grep -i "mkxp\|fatal\|signal\|backtrace\|#0" | tail -30; break; }
 c=$($A shell "ls -l $D/*.txt $D/shots | md5sum"); [ "$c" = "$l" ] && n=$((n+1)) || n=0; l=$c
 [ $n -ge 30 ] && { echo "$1 BLOCCATO"; break; }
done
mkdir -p out; rm -rf out/pull; $A pull $D out/pull >/dev/null 2>&1; mkdir -p out/$1.$3; cp -r out/pull/. out/$1.$3/; cat out/$1.$3/fatal.txt 2>/dev/null; true
