"""Download the mods Bulwark compiles against, each at a fixed address with a fixed checksum.

    python -I tools/fetch_inputs.py <directory>

The list is tools/compile_inputs.json. A file that is already there with the right checksum is kept. Nothing with a
wrong checksum is left in the directory. The files belong to their authors: do not commit or redistribute them.
"""
import argparse
import hashlib
import json
import sys
import urllib.request
from pathlib import Path

LIST = Path(__file__).resolve().parent / "compile_inputs.json"
AGENT = {"User-Agent": "create-bulwark-build/1.0"}


def sha512(path):
    h = hashlib.sha512()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("directory", type=Path)
    dest = ap.parse_args().directory
    dest.mkdir(parents=True, exist_ok=True)
    bad = 0
    for entry in json.loads(LIST.read_text(encoding="utf-8")):
        name, url = entry["file"], entry["url"]
        if Path(name).name != name or not url.startswith("https://"):
            sys.exit(f"Refusing this entry: {name}")
        target = dest / name
        if target.is_file() and sha512(target) == entry["sha512"]:
            print("have ", name)
            continue
        part = dest / (name + ".part")
        with urllib.request.urlopen(urllib.request.Request(url, headers=AGENT), timeout=60) as src, part.open("wb") as out:
            for block in iter(lambda: src.read(1 << 20), b""):
                out.write(block)
        if sha512(part) != entry["sha512"]:
            part.unlink()
            print("WRONG CHECKSUM", name)
            bad += 1
            continue
        part.replace(target)
        print("saved", name)
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
