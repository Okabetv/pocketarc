# ui.py dump | tap "testo" : legge l'albero UI dell'emulatore o tocca un elemento per testo
import subprocess, sys, re, html
ADB = '<ANDROID_SDK>/platform-tools/adb.exe'
def adb(*a): return subprocess.run([ADB, '-s', 'emulator-5580', *a], capture_output=True, text=True, errors='replace').stdout
def nodes():
    adb('shell', 'uiautomator', 'dump', '/sdcard/ui.xml')
    x = adb('exec-out', 'cat', '/sdcard/ui.xml')
    out = []
    for m in re.finditer(r'<node [^>]*>', x):
        n = m.group(0)
        t = html.unescape(re.search(r'text="([^"]*)"', n).group(1)); d = html.unescape(re.search(r'content-desc="([^"]*)"', n).group(1))
        b = list(map(int, re.findall(r'\d+', re.search(r'bounds="([^"]*)"', n).group(1))))
        if t or d: out.append((t, d, b))
    return out
cmd = sys.argv[1]
if cmd == 'dump':
    for t, d, b in nodes(): print(repr(t)[:80], repr(d)[:60], b)
elif cmd == 'tap':
    want = sys.argv[2]
    for t, d, b in nodes():
        if want in t or want in d:
            x, y = (b[0]+b[2])//2, (b[1]+b[3])//2; adb('shell', 'input', 'tap', str(x), str(y)); print('tap', t or d, x, y); break
    else: print('NON TROVATO', want)
