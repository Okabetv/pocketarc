import sys,glob,re,zlib,struct,os
sys.path.insert(0,'.'); from rmarshal import *
def png(fn):
    b=open(fn,'rb').read();p=8;d=b''
    while p<len(b):
        n,t=struct.unpack('>I4s',b[p:p+8])
        if t==b'IHDR': w,h,bd,ct=struct.unpack('>IIBB',b[p+8:p+18])
        if t==b'IDAT': d+=b[p+8:p+8+n]
        p+=12+n
    d=zlib.decompress(d); c={2:3,6:4}[ct]; s=w*c; prev=bytearray(s); rows=[]
    for y in range(h):
        f=d[y*(s+1)]; r=bytearray(d[y*(s+1)+1:(y+1)*(s+1)])
        if f==1:
            for i in range(c,s): r[i]=(r[i]+r[i-c])&255
        elif f==2:
            for i in range(s): r[i]=(r[i]+prev[i])&255
        elif f==3:
            for i in range(s): r[i]=(r[i]+(((r[i-c] if i>=c else 0)+prev[i])>>1))&255
        elif f==4:
            for i in range(s):
                a=r[i-c] if i>=c else 0; q=prev[i]; e=prev[i-c] if i>=c else 0; pp=a+q-e; pa,pb,pc=abs(pp-a),abs(pp-q),abs(pp-e)
                r[i]=(r[i]+(a if pa<=pb and pa<=pc else q if pb<=pc else e))&255
        rows.append(r); prev=r
    return w,h,c,rows
g=sys.argv[1]
for f in sorted(glob.glob(f'qa/out/{g}/shots/*.png')):
    if not re.match(r'\d{4}_\d+\.png$',os.path.basename(f)): continue
    w,h,c,rows=png(f); n=dk=0; seen={}
    for y in range(2,h,6):
        for x in range(2,w,6):
            px=rows[y][x*c:x*c+3]; n+=1; dk+= max(px)<40; seen[bytes(px)]=seen.get(bytes(px),0)+1
    top=max(seen.values())/n
    if dk/n>.93 or top>.93:
        m=int(os.path.basename(f)[:4]); M=load(g+'/Data/Map%03d.rxdata'%m); t=M.data.raw if hasattr(M.data,'raw') else M.data
        try:
            raw=bytes(t.ud)
            dim,xs,ys,zs,sz=struct.unpack('<5I',raw[:20]); v=struct.unpack('<%dH'%sz,raw[20:20+2*sz]); nz=sum(1 for q in v if q>=48)
            print(f[-10:],f'scuro {dk/n:.2f} uniforme {top:.2f}',f'mappa {xs}x{ys} caselle piene {nz/(xs*ys):.2f} eventi {len(M.events)}')
        except Exception as e: print(m,type(t),e)
