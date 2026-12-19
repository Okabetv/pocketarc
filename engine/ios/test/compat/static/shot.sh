#!/bin/bash
# shot.sh nome -> salva screenshot emulatore in prove-0.2.13/nome.png
<ANDROID_SDK>/platform-tools/adb.exe -s emulator-5580 exec-out screencap -p > "<APK_DIR>/prove-0.2.13/$1.png"
echo "<APK_DIR>/prove-0.2.13/$1.png"
