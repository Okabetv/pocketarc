# psheet.sh gioco -> fogli m (menu ecc.) e b (lotte, 1 foto ogni 3)
for k in m b; do rm -rf out/$1.$k; mkdir -p out/$1.$k/shots; done
for f in out/$1.play/shots/*.png; do b=$(basename $f); case $b in wild*|trainer*) n=${b##*_}; n=$((10#${n%.png})); [ $n -le 2400 ] && [ $((n%180)) = 60 ] && cp $f out/$1.b/shots/;; menu*|mart*|map*|pc*|name*|egg*|evo*) cp $f out/$1.m/shots/;; esac; done
for k in m b; do powershell -NoProfile -ExecutionPolicy Bypass -File sheet.ps1 -g $1.$k -suf "" -n 120 -w 190 -h 142; ls out/$1.$k/fogli; done
