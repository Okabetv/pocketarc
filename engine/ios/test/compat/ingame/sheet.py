import sys,os,glob
from PIL import Image,ImageDraw
g=sys.argv[1]; n=int(sys.argv[2]) if len(sys.argv)>2 else 80; suf=sys.argv[3] if len(sys.argv)>3 else '_0'
W,H=200,150
fs=sorted(glob.glob(f'out/{g}/shots/*{suf}.png'))
os.makedirs(f'out/{g}/fogli',exist_ok=True)
for k in range(0,len(fs),n):
    sh=Image.new('RGB',(W*10,(H+12)*((min(n,len(fs)-k)+9)//10)),'#402040'); d=ImageDraw.Draw(sh)
    for i,f in enumerate(fs[k:k+n]):
        x,y=(i%10)*W,(i//10)*(H+12)
        sh.paste(Image.open(f).convert('RGB').resize((W-2,H)),(x,y+12)); d.text((x+2,y),os.path.basename(f)[:-4],fill='yellow')
    sh.save(f'out/{g}/fogli/{suf.strip("_")}_{k//n:02d}.png')
print(len(fs))
