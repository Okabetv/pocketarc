#!/bin/bash
# pad.sh tasto [ripetizioni] [pausa] : preme un tasto del gamepad in orizzontale
A=<ANDROID_SDK>/platform-tools/adb.exe
case $1 in
 A) x=2724;y=973;; B) x=2539;y=1158;; X) x=2539;y=788;; Y) x=2354;y=973;;
 START) x=2673;y=243;; SELECT) x=185;y=243;; L) x=185;y=109;; R) x=2673;y=109;;
 UP) x=311;y=788;; DOWN) x=311;y=1143;; LEFT) x=130;y=969;; RIGHT) x=485;y=969;;
esac
for i in $(seq 1 ${2:-1}); do $A -s emulator-5580 shell input swipe $x $y $x $y ${4:-120}; sleep ${3:-1}; done
