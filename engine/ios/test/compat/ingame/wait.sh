# wait.sh gioco secondi  -> attende DONE, o il crash
export MSYS_NO_PATHCONV=1; A=<ANDROID_SDK>/platform-tools/adb.exe; P=io.github.nelloascioneweb.retrodex
for i in $(seq 1 $(($2/5))); do sleep 5; $A shell "[ -f /data/data/$P/files/qa/$1/done.txt ]" && { echo FINITO; break; }; [ -z "$($A shell pidof $P:engine)" ] && { echo "PROCESSO MORTO"; break; }; done
rm -rf out/$1.new; mkdir -p out; $A pull /data/data/$P/files/qa/$1 out/ >/dev/null 2>&1; ls -la out/$1; [ -f out/$1/fatal.txt ] && cat out/$1/fatal.txt
