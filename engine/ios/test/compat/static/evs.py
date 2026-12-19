import json,sys
g,key=sys.argv[1:3]
for w,s in json.load(open(r'%USERPROFILE%\rdx-check\evscripts_%s.json'%g,encoding='utf-8')):
    if key in s or w.startswith(key): print('##',w); print(s)
