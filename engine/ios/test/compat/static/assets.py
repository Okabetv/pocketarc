import sys,os,re,glob,zlib,collections,json
sys.path.insert(0,r'%USERPROFILE%\rdx-check'); from rmarshal import *
W=r'%USERPROFILE%\rdx-check'+'\\'
ROOT={'reunion':'./Pok_mon Reunion Trilogie/','opalo':'./OPALO V2.11/Pokemon Opalo V2.11/','fireash':'./Pokemon Fire Ash 3.7.1/Pokemon Fire Ash 3.7/','reborn':'./Reborn-19.5.0-windows/','ut':'./UnbreakableTies/Pokemon Unbreakable Ties 4.9.1 (ENG)/'}
al=lambda s:''.join(chr(ord(c)+32) if 'A'<=c<='Z' else c for c in s)
EXG=['','.png','.gif','.jpg','.jpeg','.bmp']; EXA=['','.ogg','.mp3','.wav','.mid','.midi','.wma','.flac','.opus']
def run(g):
    files=[l.rstrip('\n')[len(ROOT[g]):] for l in open(W+'files_all.txt',encoding='utf-8',errors='replace') if l.startswith(ROOT[g])]
    if g=='reborn': files+= [f[6:] for f in files if f.startswith('patch/')]
    ex=set(files); asc={al(f) for f in files}; uni={f.lower() for f in files}
    refs=collections.defaultdict(set)
    def add(d,n,where):
        if n is None: return
        n=n.u() if isinstance(n,RStr) else n
        if n=='' : return
        refs[(d,n)].add(where)
    def aud(d,a,w):
        if isinstance(a,Obj): add('Audio/'+d,a.get('name'),w)
    maps={}; mapids=set(int(os.path.basename(f)[3:-7]) for f in glob.glob(W+g+'/Data/Map[0-9]*.rxdata') if re.fullmatch(r'Map\d+\.rxdata',os.path.basename(f)))
    badtr=collections.defaultdict(set); scripts=[]
    TX=[(r'\\+se\[([^\]]+)\]','Audio/SE'),(r'\\+me\[([^\]]+)\]','Audio/ME'),(r'\\+f\[([^\]]+)\]','Graphics/Pictures'),(r'\\+ff\[([^\]]+)\]','Graphics/Pictures'),(r'\\+w\[([^\]]+)\]','Graphics/Windowskins')]
    def route(r,w):
        if not isinstance(r,Obj): return
        for c in r.get('list',[]):
            p=c.parameters
            if c.code==41: add('Graphics/Characters',p[0],w+' route')
            if c.code==44: aud('SE',p[0],w+' route')
            if c.code==45: scripts.append((w+' route',p[0].u() if isinstance(p[0],RStr) else ''))
    def cmds(lst,w):
        buf=None
        txt=''
        for c in lst:
            p=c.parameters; k=c.code
            if k in(655,) and buf is not None: buf.append(p[0].u()); continue
            if buf is not None: scripts.append((w,'\n'.join(buf))); buf=None
            if k==401 and txt is not None: txt+=p[0].u()
            elif k!=401:
                for rx,d in TX:
                    for m in re.finditer(rx,txt,re.I): add(d,m.group(1).split(',')[0],w+' testo')
                txt=''
            if k==101: txt=p[0].u() if p and isinstance(p[0],RStr) else ''
            elif k==355: buf=[p[0].u()]
            elif k==111 and p[0]==12: scripts.append((w+' cond',p[1].u()))
            elif k==231: add('Graphics/Pictures',p[1],w)
            elif k in(132,241): aud('BGM',p[0],w)
            elif k in(133,249): aud('ME',p[0],w)
            elif k==245: aud('BGS',p[0],w)
            elif k==250: aud('SE',p[0],w)
            elif k==131: add('Graphics/Windowskins',p[0],w)
            elif k==222: add('Graphics/Transitions',p[0],w)
            elif k==204: add(['Graphics/Panoramas','Graphics/Fogs','Graphics/Battlebacks'][p[0]],p[1],w)
            elif k==322: add('Graphics/Characters',p[1],w)
            elif k==209: route(p[1],w)
            elif k==201 and p[0]==0 and p[1] not in mapids: badtr[p[1]].add(w)
    for m in sorted(mapids):
        M=load(W+g+'/Data/Map%03d.rxdata'%m); maps[m]=M
        if M.get('autoplay_bgm'): aud('BGM',M.bgm,'Map%03d'%m)
        if M.get('autoplay_bgs'): aud('BGS',M.bgs,'Map%03d'%m)
        for i,e in M.events.items():
            for pi,pg in enumerate(e.pages):
                w='Map%03d ev%d "%s" p%d'%(m,i,e.name.u() if isinstance(e.name,RStr) else '',pi+1)
                add('Graphics/Characters',pg.graphic.character_name,w); route(pg.move_route,w); cmds(pg.list,w)
    for e in load(W+g+'/Data/CommonEvents.rxdata'):
        if e: cmds(e.list,'CE%d'%e.id)
    ts=load(W+g+'/Data/Tilesets.rxdata'); used={M.tileset_id for M in maps.values()}
    for t in ts:
        if not t: continue
        w='Tileset%d%s'%(t.id,'' if t.id in used else ' (non usato)')
        add('Graphics/Tilesets',t.tileset_name,w)
        for a in t.autotile_names: add('Graphics/Autotiles',a,w)
        add('Graphics/Panoramas',t.panorama_name,w); add('Graphics/Fogs',t.fog_name,w); add('Graphics/Battlebacks',t.battleback_name,w)
    def anims(a,nm):
        L=a if isinstance(a,list) else (a.get('array') or a.iv.get('@array') or [])
        for x in L:
            if not isinstance(x,Obj): continue
            w='%s %s "%s"'%(nm,x.get('id'),(x.get('name') or RStr(b'')).u() if isinstance(x.get('name'),RStr) else '')
            g_=x.get('animation_name') or x.get('graphic'); add('Graphics/Animations',g_,w)
            for t in (x.get('timings') or x.get('timing') or []):
                if isinstance(t,Obj):
                    if t.get('se'): aud('SE',t.se,w)
                    elif isinstance(t.get('name'),RStr):
                        if t.get('timingType',0)==0: add('Audio/SE/Anim',t.name,w)
    anims(load(W+g+'/Data/Animations.rxdata'),'Anim')
    if os.path.exists(W+g+'/Data/PkmnAnimations.rxdata'):
        try: anims(load(W+g+'/Data/PkmnAnimations.rxdata'),'PkmnAnim')
        except Exception as e: print('pkmnanim',repr(e))
    S=load(W+g+'/Data/System.rxdata')
    for k,v in S.iv.items():
        if isinstance(v,Obj) and v.cls=='RPG::AudioFile':
            d='BGM' if 'bgm' in k else 'ME' if '_me' in k else 'SE'; aud(d,v,'System '+k)
    add('Graphics/Windowskins',S.windowskin_name,'System'); add('Graphics/Titles',S.title_name,'System')
    # results
    miss=[];uni_only=[];caseonly=0
    for (d,n),w in refs.items():
        n2=n.replace('\\','/'); E=EXA if d.startswith('Audio') else EXG
        c=[d+'/'+n2+e for e in E]
        if n2.lower().startswith(('graphics/','audio/')): c+=[n2+e for e in E]
        if d=='Audio/SE/Anim': c+=['Audio/SE/'+n2+e for e in E]
        if d.startswith('Audio'): 
            st=re.sub(r'\.(ogg|mp3|wav|midi?|wma)$','',n2,flags=re.I); c+=[d+'/'+st+e for e in E]
        if any(x in ex for x in c): continue
        if any(al(x) in asc for x in c): caseonly+=1; continue
        if any(x.lower() in uni for x in c): uni_only.append((d,n,w)); continue
        miss.append((d,n,w))
    print('=====',g,'mappe',len(maps),'file',len(files),'riferimenti',len(refs),'| solo maiuscole',caseonly,'| accento maiuscolo',len(uni_only),'| mancanti',len(miss),'| mappe di arrivo inesistenti',dict((k,len(v)) for k,v in badtr.items()),'| script evento',len(scripts))
    for d,n,w in uni_only: print('  ACCENTO',d,n,len(w),sorted(w)[:3])
    with open(W+'mancanti_%s.txt'%g,'w',encoding='utf-8') as f:
        for d,n,w in sorted(miss,key=lambda x:(x[0],x[1])): f.write('%s/%s\t%d\t%s\n'%(d,n,len(w),'; '.join(sorted(w)[:4])))
        for k,v in badtr.items(): f.write('TRASFERIMENTO a mappa %s\t%d\t%s\n'%(k,len(v),'; '.join(sorted(v)[:4])))
    json.dump(scripts,open(W+'evscripts_%s.json'%g,'w',encoding='utf-8'),ensure_ascii=False)
    print(collections.Counter(d for d,n,w in miss))
for g in (sys.argv[1:] or ROOT): run(g)
