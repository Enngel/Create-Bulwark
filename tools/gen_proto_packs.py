import json
import os
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, ".."))
WORK = os.path.join(ROOT, "build", "s4_proto")
RES = os.path.join(ROOT, "src", "main", "resources")
PACKS = {"b": "Bulwark · Integrity Matrix B (column)", "c": "Bulwark · Integrity Matrix C (stack)"}


def run(*args):
    subprocess.run([sys.executable] + list(args), check=True, cwd=ROOT,
                   env=dict(os.environ, PYTHONDONTWRITEBYTECODE="1"))


def main():
    run(os.path.join(HERE, "gen_textures_s4.py"), RES, "--variants", os.path.join(WORK, "packs"))
    lamp = os.path.join(RES, "assets", "create_bulwark", "textures", "block", "status_lamp.png")
    for v, title in PACKS.items():
        src = os.path.join(WORK, "packs", v)
        tex = os.path.join(src, "assets", "create_bulwark", "textures", "block")
        bb = os.path.join(WORK, "matrix_%s.bbmodel" % v)
        groups = os.path.join(WORK, "export_%s" % v)
        run(os.path.join(HERE, "proto_matrix_ops.py"), v, "--write", bb, tex, lamp)
        run(os.path.join(HERE, "bb_groups.py"), bb, groups)
        run(os.path.join(HERE, "bb_export.py"), "--only", "integrity_matrix", groups, src)
        out = os.path.join(RES, "resourcepacks", "matrix_" + v)
        shutil.rmtree(out, ignore_errors=True)
        shutil.copytree(os.path.join(src, "assets"), os.path.join(out, "assets"))
        with open(os.path.join(out, "pack.mcmeta"), "w", encoding="utf-8", newline="\n") as f:
            json.dump({"pack": {"pack_format": 34, "description": title}}, f, indent=2)
            f.write("\n")
        print("gen_proto_packs:", os.path.relpath(out, ROOT))


if __name__ == "__main__":
    main()
