import zlib,os,glob,re,sys
sys.path.insert(0,'.'); from rmarshal import *
mids={l.strip().rsplit('/',1)[1][:-4].lower():1 for l in open('zip_fireash_0.txt',encoding='utf8') if l.strip().lower().endswith('.mid')}
oth={l.strip().rsplit('/',1)[1].rsplit('.',1)[0].lower() for l in open('zip_fireash_0.txt',encoding='utf8') if '/BGM/' in l and not l.strip().lower().endswith('.mid')}
print('anche in altro formato',[m for m in mids if m in oth])
use={}
for f in glob.glob('fireash/Data/Map[0-9]*.rxdata'):
    b=open(f,'rb').read().lower()
    for m in mids:
        if m not in oth and re.search(rb'"."?'.replace(b'"."?',b'')+b'[\x00-\x7f]'+re.escape(m.encode())+b'(?=[:;i@])',b): use.setdefault(m,[]).append(f[-10:-7])
for m,v in use.items(): print(m,len(v),v[:30])
