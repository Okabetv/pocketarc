# minimal Ruby Marshal 4.8 reader
import struct
class Obj:
    __slots__=('cls','iv','ud')
    def __init__(s,c): s.cls=c; s.iv={}; s.ud=None
    def __getattr__(s,k):
        try: return s.iv['@'+k]
        except KeyError: raise AttributeError(k)
    def get(s,k,d=None): return s.iv.get('@'+k,d)
class Sym(str): pass
class RStr(bytes):
    def u(s):
        try: return s.decode('utf-8')
        except UnicodeDecodeError: return s.decode('cp1252','replace')
class HDict(dict): pass
def key(k):
    try: hash(k); return k
    except TypeError: return repr(k)
class R:
    def __init__(s,b,p=0): s.b=b;s.p=p;s.sy=[];s.ob=[]
    def byte(s): c=s.b[s.p]; s.p+=1; return c
    def int(s):
        c=s.byte(); c=c-256 if c>127 else c
        if c==0: return 0
        if c>4: return c-5
        if c<-4: return c+5
        n=abs(c); v=int.from_bytes(s.b[s.p:s.p+n],'little'); s.p+=n
        return v if c>0 else v-(1<<(8*n))
    def raw(s): n=s.int(); r=s.b[s.p:s.p+n]; s.p+=n; return r
    def load(s): s.p+=2; return s.val()
    def reg(s,o): s.ob.append(o); return o
    def val(s):
        t=chr(s.byte())
        if t=='0': return None
        if t=='T': return True
        if t=='F': return False
        if t=='i': return s.int()
        if t==':': x=Sym(s.raw().decode('utf-8','replace')); s.sy.append(x); return x
        if t==';': return s.sy[s.int()]
        if t=='@': return s.ob[s.int()]
        if t=='I':
            o=s.val(); n=s.int()
            for _ in range(n): s.val(); s.val()
            return o
        if t=='"': return s.reg(RStr(s.raw()))
        if t=='/': r=RStr(s.raw()); s.byte(); return s.reg(r)
        if t=='f': return s.reg(float(s.raw().split(b'\0')[0].replace(b'inf',b'inf')))
        if t=='l':
            sg=s.byte(); n=s.int(); v=int.from_bytes(s.b[s.p:s.p+2*n],'little'); s.p+=2*n
            return s.reg(v if sg==43 else -v)
        if t=='[':
            a=s.reg([]); 
            for _ in range(s.int()): a.append(s.val())
            return a
        if t in '{}':
            h=s.reg(HDict())
            for _ in range(s.int()): k=s.val(); h[key(k)]=s.val()
            if t=='}': s.val()
            return h
        if t=='o':
            c=s.val(); o=s.reg(Obj(c))
            for _ in range(s.int()): k=s.val(); o.iv[k]=s.val()
            return o
        if t=='S':
            c=s.val(); o=s.reg(Obj(c))
            for _ in range(s.int()): k=s.val(); o.iv['@'+k]=s.val()
            return o
        if t=='u': c=s.val(); o=Obj(c); o.ud=s.raw(); return s.reg(o)
        if t=='U': c=s.val(); o=s.reg(Obj(c)); o.ud=s.val(); return o
        if t in 'cmM': return s.reg(s.raw().decode())
        if t in 'Ce': s.val(); return s.val()
        raise Exception('type %r at %d'%(t,s.p))
def load(path): return R(open(path,'rb').read()).load()
