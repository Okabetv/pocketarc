bash play.sh "reborn" 2>/dev/null
bash all.sh "reborn" "maps"
bash play.sh "ut" 2>/dev/null
bash play.sh "reborn" 2>/dev/null
bash media.sh "opalo reunion fireash ut reborn" "images audio data"
bash media.sh "ut" "strip"
bash media.sh "reunion" "data"
bash media.sh "reunion" "audio" "se: '.'"
cp -r out/reunion.audio out/reunion.se
bash media.sh "reunion" "audio" "se: 'Battle Rayq', big: true"
bash media.sh "ut" "strip"
bash media.sh "ut" "data"
bash media.sh "reunion" "audio" "se: 'SE/(Battle (MJ|Mas|Ray|ab|ball)|Dark Cave|Earthq|Fin du|Libera|MEGALO|Ronflex b|Rumbl|Snow step)', big: true"
bash media.sh "ut" "strip"
