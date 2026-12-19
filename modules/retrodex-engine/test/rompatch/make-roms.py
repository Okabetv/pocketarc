"""Makes fake ROM pairs (original + hack) to test the ROM patchers.
Random bytes, no real game. Usage: python3 make-roms.py <dir>"""
import os, random, sys
d = sys.argv[1]
os.makedirs(d, exist_ok=True)
r = random.Random(1234)
def write(name, data):
    with open(os.path.join(d, name), "wb") as f:
        f.write(data)
# 4 MB "GBA" ROM; the hack changes scattered bytes, moves blocks, grows to 6 MB.
src = bytearray(r.getrandbits(8) for _ in range(4 << 20))
dst = bytearray(src)
for _ in range(3000):
    o = r.randrange(len(dst) - 64)
    dst[o:o + r.randrange(1, 64)] = bytes(r.getrandbits(8) for _ in range(r.randrange(1, 64)))
for _ in range(200):
    a = r.randrange(len(src) - 4096); b = r.randrange(len(dst) - 4096)
    dst[b:b + 4096] = src[a:a + 4096]
dst += bytes([0xFF]) * (1 << 20) + bytes(r.getrandbits(8) for _ in range(1 << 20))
write("src.gba", bytes(src)); write("dst.gba", bytes(dst))
wrong = bytearray(src); wrong[100] ^= 0xFF
write("wrong.gba", bytes(wrong))
# IPS works below 16 MB only and cannot grow past it: smaller pair.
s2 = bytearray(src[:2 << 20]); d2 = bytearray(s2)
for _ in range(500):
    o = r.randrange(len(d2) - 8); d2[o:o + 8] = bytes([r.getrandbits(8)] * 8)
d2 += bytes([0x00]) * 70000
write("src2.gba", bytes(s2)); write("dst2.gba", bytes(d2))

# UPS (no common reference tool on Linux): written from the format spec by
# byuu, independently from RomPatch.java.
import zlib, struct
def varint(n):
    out = bytearray()
    while True:
        x = n & 0x7f; n >>= 7
        if n == 0:
            out.append(0x80 | x); return bytes(out)
        out.append(x); n -= 1
def ups(s, t):
    out = bytearray(b"UPS1") + varint(len(s)) + varint(len(t))
    n = max(len(s), len(t)); i = 0; last = 0
    get = lambda b, k: b[k] if k < len(b) else 0
    while i < n:
        if get(s, i) == get(t, i):
            i += 1; continue
        out += varint(i - last)
        while i < n and get(s, i) != get(t, i):
            out.append(get(s, i) ^ get(t, i)); i += 1
        out.append(0); i += 1; last = i
    out += struct.pack("<II", zlib.crc32(s), zlib.crc32(t))
    out += struct.pack("<I", zlib.crc32(out))
    return bytes(out)
write("hack.ups", ups(src, dst))
