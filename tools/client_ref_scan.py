import struct
import sys
import zipfile

JAR = sys.argv[1]
CLIENT_PREFIXES = ("net/minecraft/client/", "com/mojang/blaze3d/", "com/en001/bulwark/client/", "com/en001/bulwark/mixin/vanilla/client/",
                   "com/en001/bulwark/mixin/sg/client/", "com/en001/bulwark/mixin/xaero/client/", "snownee/jade/")
OWN_CLIENT = ("com/en001/bulwark/client/", "com/en001/bulwark/mixin/sg/client/", "com/en001/bulwark/mixin/vanilla/client/",
              "com/en001/bulwark/mixin/xaero/client/", "com/en001/bulwark/compat/jade/")


def parse(data):
    count = struct.unpack(">H", data[8:10])[0]
    pos, cp, i = 10, [None] * count, 1
    while i < count:
        tag = data[pos]
        if tag == 1:
            n = struct.unpack(">H", data[pos + 1:pos + 3])[0]
            cp[i] = ("u", data[pos + 3:pos + 3 + n].decode("utf-8", "replace"))
            pos += 3 + n
        elif tag in (3, 4):
            pos += 5
        elif tag in (5, 6):
            pos += 9
            i += 1
        elif tag == 7:
            cp[i] = ("c", struct.unpack(">H", data[pos + 1:pos + 3])[0])
            pos += 3
        elif tag in (8, 16, 19, 20):
            pos += 3
        elif tag in (9, 10, 11):
            cp[i] = ("r", struct.unpack(">HH", data[pos + 1:pos + 5]))
            pos += 5
        elif tag in (12, 17, 18):
            cp[i] = ("nt", struct.unpack(">HH", data[pos + 1:pos + 5]))
            pos += 5
        elif tag == 15:
            pos += 4
        else:
            raise ValueError("bad tag %d" % tag)
        i += 1
    access, this, sup, nif = struct.unpack(">HHHH", data[pos:pos + 8])
    pos += 8 + 2 * nif

    def utf(idx):
        return cp[idx][1] if cp[idx] and cp[idx][0] == "u" else ""

    def cls(idx):
        return utf(cp[idx][1]) if cp[idx] and cp[idx][0] == "c" else ""

    nf = struct.unpack(">H", data[pos:pos + 2])[0]
    pos += 2
    for _ in range(nf):
        pos += 6
        na = struct.unpack(">H", data[pos:pos + 2])[0]
        pos += 2
        for _ in range(na):
            ln = struct.unpack(">I", data[pos + 2:pos + 6])[0]
            pos += 6 + ln
    nm = struct.unpack(">H", data[pos:pos + 2])[0]
    pos += 2
    methods = {}
    for _ in range(nm):
        _, ni, di, na = struct.unpack(">HHHH", data[pos:pos + 8])
        pos += 8
        mname = utf(ni) + utf(di)
        refs = set()
        for _ in range(na):
            an, ln = struct.unpack(">HI", data[pos:pos + 6])
            body = data[pos + 6:pos + 6 + ln]
            if utf(an) == "Code":
                code_len = struct.unpack(">I", body[4:8])[0]
                code = body[8:8 + code_len]
                j = 0
                while j < len(code) - 2:
                    op = code[j]
                    if op in (0xb2, 0xb3, 0xb4, 0xb5, 0xb6, 0xb7, 0xb8, 0xb9, 0xbb, 0xbd, 0xc0, 0xc1, 0x13):
                        idx = struct.unpack(">H", code[j + 1:j + 3])[0]
                        e = cp[idx] if idx < len(cp) else None
                        name = ""
                        if e and e[0] == "c":
                            name = utf(e[1])
                        elif e and e[0] == "r":
                            name = cls(e[1][0])
                        if name.startswith(CLIENT_PREFIXES):
                            refs.add(name)
                    j += 1
            pos += 6 + ln
        if refs:
            methods[mname] = refs
    return cls(this), methods


hits = 0
with zipfile.ZipFile(JAR) as z:
    for n in sorted(z.namelist()):
        if not n.endswith(".class") or n.startswith(OWN_CLIENT):
            continue
        try:
            name, methods = parse(z.read(n))
        except Exception as e:
            print("?? could not parse", n, e)
            continue
        for m, refs in sorted(methods.items()):
            hits += 1
            print("%s.%s -> %s" % (name, m.split("(")[0], ", ".join(sorted(refs))))
print("methods with client references outside client packages:", hits)
