import subprocess,struct,re
A='<ANDROID_SDK>/platform-tools/adb.exe'
D='/data/data/io.github.nelloascioneweb.retrodex/files/games/UnbreakableTies/Pokemon Unbreakable Ties 4.9.1 (ENG)/Graphics/Pokemon/'
out=subprocess.run([A,'shell',f"cd '{D}'; for f in Front/*.png Back/*.png; do echo \"$f $(dd if=\"$f\" bs=1 skip=16 count=8 2>/dev/null | xxd -p)\"; done"],capture_output=True,text=True).stdout
sz={}
for l in out.splitlines():
    f,h=l.rsplit(' ',1)
    if len(h)==16: sz[f]=struct.unpack('>II',bytes.fromhex(h))
bl=set()
for l in open('qa/out/ut.data/data.txt',encoding='utf-8'):
    p=l.rstrip('\n').split('\t')
    if len(p)==3 and p[2].startswith('blank') and p[0] in('front','back'):
        n=re.sub(r'_0$','',p[1]); bl.add(p[0].capitalize()+'/'+n+'.png')
B=[(w*h*4,w,h,f) for f,(w,h) in sz.items() if f in bl]; N=[(w*h*4,w,h,f) for f,(w,h) in sz.items() if f not in bl and w>3000]
print(len(sz),len(B),len(N)); print('vuoti min area',sorted(B)[:4],'min larghezza',min(B,key=lambda x:x[1]))
print('pieni max area',sorted(N)[-6:],'max larghezza',sorted(N,key=lambda x:x[1])[-6:])
