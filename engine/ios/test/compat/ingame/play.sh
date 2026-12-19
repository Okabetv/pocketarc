# play.sh "giochi" ; mappa esterna per gioco
for g in $1; do case $g in reunion) m=32; x="scene: true, pl: 0,";; opalo) m=2; x="scene: true, pl: 0,";; fireash) m=33; x="scene: true, pl: 0,";; reborn) m=36; x="scene: true, pl: 0,";; ut) m=32; x="scene: true, pl: 0,";;
 xeno) m=68; x="scene: true, pl: 0,";; esac
 
 MSYS_NO_PATHCONV=1 <ANDROID_SDK>/platform-tools/adb.exe shell "rm -rf /data/data/io.github.nelloascioneweb.retrodex/files/qa/$g"; rm -rf out/$g.play;  bash run.sh $g play "$x bmap: $m, $2" >/dev/null 2>&1; bash wait2.sh $g 2400 play
 cut -c1-260 out/$g.play/play.txt; echo "errori: $(cut -c1-50 out/$g.play/errors.txt 2>/dev/null | wc -l)"; done
