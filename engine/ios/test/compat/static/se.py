import sys,re,glob,os,collections; sys.path.insert(0,'$USERPROFILE/rdx-check')
from rmarshal import *
K={'Pok_mon':'reunion','OPALO':'opalo','Pokemon Fire':'fireash','Reborn':'reborn','Unbreak':'ut'}
big=collections.defaultdict(dict)
for l in open('$USERPROFILE/rdx-check/bigse.txt',encoding='utf-8',errors='replace'):
    s,n=l.rstrip('\n').split(' ',1); g=[v for k,v in K.items() if n.startswith('./'+k)][0]
    big[g][re.sub(r'\.\w+$','',n.split('Audio/SE/')[1]).lower()]=int(s)
def u(x): return x.u() if isinstance(x,RStr) else str(x)
for g,b in big.items():
    use=collections.defaultdict(collections.Counter)
    def walk(x,w,d=0):
        if isinstance(x,list):
            for y in x: walk(y,w,d+1)
        elif isinstance(x,dict):
            for y in x.values(): walk(y,w,d+1)
        elif isinstance(x,Obj):
            c=x.iv.get('@code'); p=x.iv.get('@parameters')
            if c in(250,44) and p and isinstance(p[0],Obj):
                n=re.sub(r'\.(ogg|mp3|wav)$','',u(p[0].iv.get('@name')),flags=re.I).lower()
                if n in b: use[n][w]+=1
            for k,y in x.iv.items(): walk(y,w,d+1)
    sys.setrecursionlimit(10000)
    for f in sorted(glob.glob(f'$USERPROFILE/rdx-check/{g}/Data/Map[0-9]*.rxdata'))+[f'$USERPROFILE/rdx-check/{g}/Data/CommonEvents.rxdata']:
        try: walk(load(f),os.path.basename(f)[:-7])
        except Exception as e: print(g,f,e)
    src=''.join(open(f,encoding='utf-8',errors='replace').read().lower() for f in glob.glob(f'$USERPROFILE/rdx-check/{g}/_src/*.rb'))
    print('==',g,len(b),'suoni compressi oltre 250 KB')
    for n,s in sorted(b.items(),key=lambda x:-x[1]):
        t=('script' if '"'+n.split('/')[-1]+'"' in src else '')
        if use[n] or t: print(s//1024,'KB',n,dict(use[n]),t)
