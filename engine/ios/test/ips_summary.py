#!/usr/bin/env python3
"""Prints the useful part of an iOS crash report (.ips): exception, reason
and the crashed thread's stack with symbols."""
import json, sys

for path in sys.argv[1:]:
    text = open(path, encoding='utf-8', errors='replace').read()
    head, _, body = text.partition('\n')
    try:
        r = json.loads(body)
    except ValueError:
        print(text[:4000]); continue
    print('==', path)
    print('exception:', json.dumps(r.get('exception')))
    print('termination:', json.dumps(r.get('termination')))
    if r.get('asi'): print('asi:', json.dumps(r['asi'])[:2000])
    imgs = r.get('usedImages', [])
    for i, t in enumerate(r.get('threads', [])):
        if not t.get('triggered'): continue
        print('crashed thread', i, t.get('name', ''), t.get('queue', ''))
        for f in t.get('frames', [])[:60]:
            img = imgs[f['imageIndex']].get('name', '?') if f.get('imageIndex', -1) < len(imgs) else '?'
            print('  %-28s %s +%s' % (img, f.get('symbol', hex(f.get('imageOffset', 0))), f.get('symbolLocation', '')))
