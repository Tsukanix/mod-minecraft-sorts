"""Retire le paquet vide que VLC ajoute à la fin d'une piste Vorbis (le jeu dit « Can't decode audio packet » et perd la fin).

Aucun réencodage : seule la dernière page change. Lancer : python ogg_fin.py piste.ogg [...]
"""
import struct, sys

TABLE = []
for i in range(256):
    r = i << 24
    for _ in range(8):
        r = ((r << 1) ^ 0x04C11DB7 if r & 0x80000000 else r << 1) & 0xFFFFFFFF
    TABLE.append(r)

def crc(b):
    c = 0
    for v in b:
        c = ((c << 8) & 0xFFFFFFFF) ^ TABLE[(c >> 24) ^ v]
    return c

def trim(path):
    b, pages, p = open(path, 'rb').read(), [], 0
    while p < len(b):
        assert b[p:p + 4] == b'OggS', path
        n = b[p + 26]
        size = 27 + n + sum(b[p + 27:p + 27 + n])
        pages.append(bytearray(b[p:p + size]))
        p += size
    last = pages[-1]
    n = last[26]
    if n == 0 or last[26 + n] != 0 or (n > 1 and last[25 + n] == 255):
        return False  # pas de paquet vide à la fin
    if n > 1:
        last[26] = n - 1
        del last[26 + n]
    else:
        granule = last[6:14]
        pages.pop()
        last = pages[-1]
        last[6:14] = granule
        last[5] |= 4
    last[22:26] = b'\0\0\0\0'
    last[22:26] = struct.pack('<I', crc(last))
    open(path, 'wb').write(b''.join(pages))
    return True

if __name__ == '__main__':
    for f in sys.argv[1:]:
        print(f, 'corrigé' if trim(f) else 'rien à faire')
