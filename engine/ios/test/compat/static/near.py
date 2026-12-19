import unicodedata,re,difflib
exec(open(r'%USERPROFILE%\rdx-check\assets.py',encoding='utf-8').read().split('def run')[0])
def n(s): return re.sub(r'[^a-z0-9]','',''.join(c for c in unicodedata.normalize('NFD',s.lower()) if not unicodedata.combining(c)))
for g in ROOT:
    files=[l.rstrip('\n')[len(ROOT[g]):] for l in open(W+'files_all.txt',encoding='utf-8',errors='replace') if l.startswith(ROOT[g])]
    d={}
    for f in files:
        b=f.rsplit('/',1); 
        if len(b)<2: continue
        d.setdefault(n(b[1].rsplit('.',1)[0]),[]).append(f)
    print('==',g)
    for l in open(W+'mancanti_%s.txt'%g,encoding='utf-8'):
        p=l.split('\t')[0]
        if p.startswith('TRAS'): continue
        k=n(p.rsplit('/',1)[1]); hit=d.get(k)
        if hit: print('  ',p,'->',hit[:4])
        else:
            c=difflib.get_close_matches(k,[x for x in d if d[x][0].startswith(p.split('/')[0])],2,0.88)
            if c: print('   ~',p,'~',[d[x][0] for x in c])
