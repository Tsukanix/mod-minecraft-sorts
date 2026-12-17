"""Écriture NBT minimale (sans dépendance) pour les gabarits de structure (.nbt gzip).

Types Python -> NBT :
  Byte(v), Short(v), Int(v), Long(v), Float(v), Double(v) : enveloppes explicites
  str -> String, dict -> Compound, list -> List (type déduit du 1er élément ; vide = End)
  int nu -> Int, float nu -> Double
"""
import gzip
import struct


class _Tag:
    __slots__ = ("v",)

    def __init__(self, v):
        self.v = v


class Byte(_Tag):
    ID = 1


class Short(_Tag):
    ID = 2


class Int(_Tag):
    ID = 3


class Long(_Tag):
    ID = 4


class Float(_Tag):
    ID = 5


class Double(_Tag):
    ID = 6


def _tag_id(v):
    if isinstance(v, _Tag):
        return v.ID
    if isinstance(v, bool):
        return 1
    if isinstance(v, int):
        return 3
    if isinstance(v, float):
        return 6
    if isinstance(v, str):
        return 8
    if isinstance(v, list):
        return 9
    if isinstance(v, dict):
        return 10
    raise TypeError(f"type NBT inconnu : {type(v)}")


def _str(s):
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def _payload(v):
    t = _tag_id(v)
    raw = v.v if isinstance(v, _Tag) else v
    if t == 1:
        return struct.pack(">b", int(raw))
    if t == 2:
        return struct.pack(">h", raw)
    if t == 3:
        return struct.pack(">i", raw)
    if t == 4:
        return struct.pack(">q", raw)
    if t == 5:
        return struct.pack(">f", raw)
    if t == 6:
        return struct.pack(">d", raw)
    if t == 8:
        return _str(raw)
    if t == 9:
        if not raw:
            return struct.pack(">bi", 0, 0)
        et = _tag_id(raw[0])
        out = [struct.pack(">bi", et, len(raw))]
        for e in raw:
            if _tag_id(e) != et:
                raise TypeError("liste NBT hétérogène")
            out.append(_payload(e))
        return b"".join(out)
    if t == 10:
        out = []
        for k, e in raw.items():
            out.append(struct.pack(">b", _tag_id(e)) + _str(k) + _payload(e))
        out.append(b"\x00")
        return b"".join(out)
    raise TypeError(t)


def ecrire(path, racine: dict):
    data = struct.pack(">b", 10) + _str("") + _payload(racine)
    with gzip.GzipFile(path, "wb", mtime=0) as f:
        f.write(data)
