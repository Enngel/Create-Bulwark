"""Compare the pictures of a client lab run with the kept ones, and say what looks different.

    python tools/client_lab/compare.py <run folder> [--sheet diff.png]     exit code 1 when a picture changed
    python tools/client_lab/compare.py <run folder> --accept               keep this run's pictures as the new reference

Pictures are compared at a quarter of their size, so moving rods, ripples and grain do not count; a different colour,
shape, brightness or a missing machine does. Only pictures named regress_* take part.
"""
import argparse, sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

KEPT = Path(__file__).resolve().parent / "reference"
SIZE = (320, 180)
CELL = 10
MEAN, WORST = 3.0, 26.0
WANDERS = {"regress_dome_worn_night": 110.0}
SKY = {"regress_machines": 70, "regress_modules": 60}


def small(path):
    return Image.open(path).convert("RGB").resize(SIZE, Image.BOX)


def difference(a, b, sky=0):
    d = np.abs(np.asarray(a, float) - np.asarray(b, float)).max(axis=2)
    d[:sky] = 0
    cells = d.reshape(SIZE[1] // CELL, CELL, SIZE[0] // CELL, CELL).mean(axis=(1, 3))
    return d.mean(), cells.max(), np.unravel_index(cells.argmax(), cells.shape), d


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("run", type=Path), p.add_argument("--accept", action="store_true"), p.add_argument("--sheet", type=Path)
    p.add_argument("--reference", type=Path, default=KEPT)
    a = p.parse_args()
    shots = {f.stem: f for f in sorted((a.run / "screenshots").glob("regress_*.png"))}
    if not shots:
        sys.exit(f"no regress_* pictures in {a.run}")
    if a.accept:
        a.reference.mkdir(exist_ok=True)
        for name, f in shots.items():
            small(f).save(a.reference / f"{name}.png", optimize=True)
        print("kept", len(shots), "pictures in", a.reference)
        return 0
    kept = {f.stem: f for f in a.reference.glob("regress_*.png")}
    changed, rows = 0, []
    for name in sorted(shots.keys() | kept.keys()):
        if name not in shots or name not in kept:
            changed += 1
            print("MISSING", name, "in the reference" if name in shots else "in this run")
            continue
        old, new = Image.open(kept[name]).convert("RGB"), small(shots[name])
        mean, worst, (y, x), d = difference(old, new, SKY.get(name, 0))
        bad = mean > MEAN or worst > WANDERS.get(name, WORST)
        changed += bad
        print("CHANGED" if bad else "same   ", f"{name}: mean {mean:.2f}, worst cell {worst:.1f} at {x * CELL * 4},{y * CELL * 4} of 1280x720")
        rows.append((name, old, new, Image.fromarray(np.clip(d * 4, 0, 255).astype("uint8")).convert("RGB")))
    if a.sheet and rows:
        s = Image.new("RGB", (SIZE[0] * 3, SIZE[1] * len(rows)))
        for i, (name, *pics) in enumerate(rows):
            for j, pic in enumerate(pics):
                s.paste(pic, (j * SIZE[0], i * SIZE[1]))
            ImageDraw.Draw(s).text((4, i * SIZE[1] + 2), f"{name}: kept, new, difference x4", fill="yellow", stroke_width=1, stroke_fill="black")
        s.save(a.sheet)
    print("changed pictures:", changed)
    return 1 if changed else 0


if __name__ == "__main__":
    sys.exit(main())
