import sys,os,zlib
sys.path.insert(0,r'%USERPROFILE%\rdx-check'); from rmarshal import *
W=r'%USERPROFILE%\rdx-check'+'\\'
for g in ['reunion','opalo','fireash','reborn','ut']:
    o=W+g+'\\_src\\'; os.makedirs(o,exist_ok=True)
    S=load(W+g+r'\Data\Scripts.rxdata') if os.path.exists(W+g+r'\Data\Scripts.rxdata') else []
    for i,s in enumerate(S):
        n=''.join(c if c.isalnum() or c in ' _-' else '_' for c in s[1].u()); open(o+'%03d_%s.rb'%(i,n),'wb').write(zlib.decompress(s[2]))
    p=W+g+r'\Data\PluginScripts.rxdata'; k=0
    if os.path.exists(p):
        for pl in load(p):
            for f in pl[2]:
                n=''.join(c if c.isalnum() or c in ' _-' else '_' for c in (pl[0].u()+'__'+f[0].u())); open(o+'P%03d_%s.rb'%(k,n[:120]),'wb').write(zlib.decompress(f[1])); k+=1
    print(g,len(S),k)
