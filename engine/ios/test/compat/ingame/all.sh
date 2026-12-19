# all.sh "giochi" parte : giro completo, riparte dopo crash o blocco
export MSYS_NO_PATHCONV=1; A=<ANDROID_SDK>/platform-tools/adb.exe; P=io.github.nelloascioneweb.retrodex
for g in $1; do
 Q=/data/data/$P/files/qa/$g; from=0; tries=0
 CLEAN=1 bash run.sh $g "$2" "scene: true, pl: 0" >/dev/null 2>&1
 while :; do
  last=; same=0; st=
  while :; do sleep 10
   $A shell "[ -f $Q/done.txt ]" && { st=ok; break; }
   cur=$($A shell "tail -n1 $Q/cur.txt 2>/dev/null" | tr -d '\r')
   [ -z "$($A shell pidof $P:engine)" ] && { st=CRASH; break; }
   if [ "$cur" = "$last" ]; then same=$((same+1)); else same=0; last=$cur; fi
   [ $same -ge 15 ] && { st=BLOCCO; break; }
  done
  [ $st = ok ] && break
  cur=$($A shell "tail -n1 $Q/cur.txt 2>/dev/null" | tr -d '\r'); echo "$g $st alla mappa $cur"
  mkdir -p out/crash; $A logcat -d | tail -300 > out/crash/${g}_$cur.log; $A exec-out screencap -p > out/crash/${g}_$cur.png
  tries=$((tries+1)); [ $tries -gt 25 ] && break
  bash run.sh $g "$2" "scene: true, pl: 0, append: true, from: $((cur+1))" >/dev/null 2>&1
 done
 rm -rf out/$g/shots; $A pull $Q out/ >/dev/null 2>&1; $A shell "rm -rf $Q/shots"
 echo "$g finito $(date +%H:%M): mappe $(wc -l < out/$g/maps.txt), errori $(wc -l < out/$g/errors.txt 2>/dev/null), sprite $(wc -l < out/$g/sprites.txt 2>/dev/null)"
done
