import zipfile,sys,collections,re,struct
src=open('zipnames.py',encoding='utf8').read(); ns={}
exec(src[src.index('B='):src.index('}',src.index('Z='))+1],ns)
for g,zs in ns['Z'].items():
    c=collections.Counter(); ex=collections.defaultdict(list)
    for z in zs:
        zf=zipfile.ZipFile(z)
        for i in zf.infolist():
            n=i.filename
            if not re.search(r'\.(ogg|mp3|wav|mid|png|gif|jpe?g|bmp)$',n,re.I) or i.is_dir(): continue
            if not re.search(r'(Audio|Graphics)/',n): continue
            e=n.rsplit('.',1)[1].lower()
            h=zf.open(i).read(4096)
            k='?'+h[:8].hex()
            if len(h)==0:k='VUOTO'
            elif h[:4]==b'OggS': k='ogg/'+('vorbis' if b'\x01vorbis' in h[:200] else 'opus' if b'OpusHead' in h[:200] else 'flac' if b'FLAC' in h[:200] else 'theora?' if b'theora' in h[:200] else 'altro')
            elif h[:4]==b'RIFF':
                p=12;k='wav/nofmt'
                while p+8<len(h):
                    t=h[p:p+4];s=struct.unpack('<I',h[p+4:p+8])[0]
                    if t==b'fmt ':
                        f,ch,sr,br,ba,bits=struct.unpack('<HHIIHH',h[p+8:p+24]); k=f'wav/fmt{f:#x} {bits}bit'; break
                    p+=8+s+(s&1)
            elif h[:3]==b'ID3' or (h[0]==0xff and h[1]&0xe0==0xe0): k='mp3' if h[:2]!=b'\xff\xd8' else 'jpg'
            elif h[:4]==b'MThd':k='mid'
            elif h[:8]==b'\x89PNG\r\n\x1a\n': k='png' if h[25]!=99 else ''; k+=f' ct{h[25]} d{h[24]}'+(' interl' if h[28] else '')
            elif h[:3]==b'GIF':k='gif'
            elif h[:2]==b'\xff\xd8':k='jpg'
            elif h[:2]==b'BM':k='bmp'
            elif h[:4]==b'fLaC':k='flac'
            c[(e,k)]+=1
            if len(ex[(e,k)])<400: ex[(e,k)].append(n)
    print('==',g)
    for (e,k),v in sorted(c.items()):
        odd=(e,k.split('/')[0].split(' ')[0]) not in {(x,x) for x in ('ogg','mp3','wav','mid','png','gif','jpg','bmp')} or (e=='ogg' and k!='ogg/vorbis') or (e=='wav' and not re.match(r'wav/fmt0x1 (8|16)bit',k))
        print(v,e,k, ex[(e,k)][:6] if odd else '')
