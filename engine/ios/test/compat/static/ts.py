import sys,glob,re,collections,zipfile,struct
sys.path.insert(0,'.'); from rmarshal import *
src=open('zipnames.py',encoding='utf8').read(); ns={}
exec(src[src.index('B='):src.index('}',src.index('Z='))+1],ns)
g=sys.argv[1]; hl=set(map(int,sys.argv[2].split(','))) if len(sys.argv)>2 else set()
dims={}
for z in ns['Z'][g]:
    zf=zipfile.ZipFile(z)
    for i in zf.infolist():
        m=re.search(r'Graphics/Tilesets/([^/]+)\.png$',i.filename,re.I)
        if m:
            h=zf.open(i).read(32); dims[m.group(1).lower()]=struct.unpack('>II',h[16:24])
ts=load(g+'/Data/Tilesets.rxdata'); use=collections.defaultdict(list)
for f in sorted(glob.glob(g+'/Data/Map[0-9]*.rxdata')):
    n=int(re.search(r'Map(\d+)',f).group(1)); M=load(f); use[M.tileset_id].append(n)
for t in ts:
    if not t or t.id not in use: continue
    n=t.tileset_name.u(); d=dims.get(n.lower())
    u=use[t.id]; bad=[x for x in u if x in hl]
    if (d and d[1]>8192) or bad or not d: print(t.id,t.get('name').u(),'|',n,d,'mappe',len(u),u[:14],'STRANE' if bad else '',bad)
