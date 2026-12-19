# media.sh "giochi" "parti"
export MSYS_NO_PATHCONV=1; A=<ANDROID_SDK>/platform-tools/adb.exe
for g in $1; do for p in $2; do
 $A shell "rm -rf /data/data/io.github.nelloascioneweb.retrodex/files/qa/$g"; rm -rf out/$g.$p
 bash run.sh $g $p "scene: true, pl: 0, $3" >/dev/null 2>&1
 $A logcat -v brief -s mkxp:V SDL:V SDL/APP:V AndroidRuntime:E DEBUG:V libc:F > out/$g.$p.log 2>/dev/null & L=$!
 bash wait2.sh $g 3000 $p 2>/dev/null; kill $L
 echo "== $g $p"; wc -l out/$g.$p/$p.txt out/$g.$p.log | head -2; cut -c1-200 out/$g.$p/$p.txt | head -15
done; done
