#!/usr/bin/env python3
"""Builds a zip like the ones made by old Windows tools (Opalo V2.11):
"made by" MS-DOS 3.1, names in code page 850 WITHOUT the UTF-8 flag, and the
Info-ZIP Unicode Path extra field (0x7075) on the non-ASCII names.

usage: make_dos_zip.py <game folder> <out.zip>
"""
import os
import struct
import sys
import zipfile
import zlib

src, out = sys.argv[1], sys.argv[2]

# Python writes non-ASCII names as UTF-8 with the flag set: force CP850.
def encode(self):
    return self.filename.encode('cp850'), self.flag_bits & ~0x800
zipfile.ZipInfo._encodeFilenameFlags = encode

extra_names = {
    'Graphics/Characters/montañero.png': b'png',
    'Graphics/Animations/Trovão.png': b'png',
    'GUÍA COMBATES.pdf': b'%PDF-1.4 test',
    'GUÍA SI EL JUEGO TE VA MAL O NO ABRE.txt': b'test',
}

def add(z, name, data):
    info = zipfile.ZipInfo(name, (2020, 1, 1, 0, 0, 0))
    info.create_system = 0
    info.create_version = 31
    info.external_attr = 0x20
    info.compress_type = zipfile.ZIP_DEFLATED
    raw = name.encode('cp850')
    if raw != name.encode('ascii', 'replace'):
        utf8 = name.encode('utf-8')
        body = b'\x01' + struct.pack('<I', zlib.crc32(raw)) + utf8
        info.extra = struct.pack('<HH', 0x7075, len(body)) + body
    z.writestr(info, data)

with zipfile.ZipFile(out, 'w') as z:
    for root, _, files in os.walk(src):
        for f in sorted(files):
            p = os.path.join(root, f)
            rel = os.path.relpath(p, src).replace(os.sep, '/')
            with open(p, 'rb') as fh:
                add(z, rel, fh.read())
    for name, data in extra_names.items():
        add(z, name, data)
print('wrote', out)
