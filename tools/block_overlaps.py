import json
import sys

import numpy as np

import block_sheets as bs

SIDES = {"north": (2, 0, -1), "south": (2, 1, 1), "west": (0, 0, -1), "east": (0, 1, 1), "up": (1, 1, 1), "down": (1, 0, -1)}
SAME_PLANE, MIN_AREA, LOOK = 0.004, 0.02, 0.05


def clip(P, Q):
    for i in range(len(Q)):
        a, b = Q[i], Q[(i + 1) % len(Q)]
        side = [(b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0]) for p in P]
        out = []
        for j, p in enumerate(P):
            q, s, t = P[(j + 1) % len(P)], side[j], side[(j + 1) % len(P)]
            if s >= 0:
                out.append(p)
            if (s > 0 > t) or (s < 0 < t):
                out.append(p + (q - p) * (s / (s - t)))
        P = out
        if len(P) < 3:
            return 0, None
    P = np.array(P)
    return abs(P[:, 0] @ np.roll(P[:, 1], -1) - P[:, 1] @ np.roll(P[:, 0], -1)) / 2, P


def turned(p, e, k):
    p = list(p)
    if "rotation" in e:
        r = e["rotation"]
        p = bs.rotv(p, r["axis"], r["angle"], r["origin"])
    if k.get("scale"):
        f, o = k["scale"]
        p = [(p[i] - o[i]) * f[i] + o[i] for i in range(3)]
    for r in k.get("rots", []):
        p = bs.rotv(p, r[0], r[1], r[2])
    off = k.get("off", (0, 0, 0))
    p = [p[i] + off[i] for i in range(3)]
    if k.get("y"):
        p = bs.rotv(p, "y", -k["y"], (8, 8, 8))
    return np.array(p, float)


def inside(q, box):
    o, edges = box
    for v in edges:
        n = v @ v
        if n < 1e-9 or not 1e-4 < (q - o) @ v / n < 1 - 1e-4:
            return False
    return True


def ccw(R):
    s = sum(R[i][0] * R[(i + 1) % 4][1] - R[(i + 1) % 4][0] * R[i][1] for i in range(4))
    return R if s > 0 else R[::-1]


def overlaps(parts):
    faces, boxes = [], []
    for ref, k in parts:
        with open("%s/assets/create_bulwark/models/%s.json" % (bs.RES, ref), encoding="utf-8") as f:
            elements = json.load(f)["elements"]
        for i, e in enumerate(elements):
            lo, hi = e["from"], e["to"]
            o = turned(lo, e, k)
            boxes.append((o, [turned([hi[j] if j == a else lo[j] for j in range(3)], e, k) - o for a in range(3)]))
            label = "%s/%s" % (ref.split("/")[-1], e.get("name", i))
            for d in e["faces"]:
                ax, far, sign = SIDES[d]
                a, b = [x for x in range(3) if x != ax]
                P = []
                for u, v in ((0, 0), (1, 0), (1, 1), (0, 1)):
                    p = [0, 0, 0]
                    p[ax], p[a], p[b] = (hi if far else lo)[ax], (lo, hi)[u][a], (lo, hi)[v][b]
                    P.append(turned(p, e, k))
                unit = [0, 0, 0]
                unit[ax] = sign
                N = turned([lo[j] + unit[j] for j in range(3)], e, k) - o
                N /= np.linalg.norm(N)
                faces.append((float(N @ P[0]), len(boxes) - 1, label + " " + d, P, N))
    faces.sort(key=lambda x: x[0])
    for a, (da, ia, la, P, N) in enumerate(faces):
        for db, ib, lb, Q, M in faces[a + 1:]:
            if db - da > SAME_PLANE:
                break
            u = P[1] - P[0]
            if ia == ib or N @ M < .9999 or np.linalg.norm(u) < 1e-6:
                continue
            u = u / np.linalg.norm(u)
            v = np.cross(N, u)
            area, poly = clip(*(ccw([np.array([(p - P[0]) @ u, (p - P[0]) @ v]) for p in R]) for R in (P, Q)))
            if area < MIN_AREA:
                continue
            c = poly.mean(0)
            probes = [P[0] + u * x + v * y + N * LOOK for x, y in [c] + [c * .2 + p * .8 for p in poly]]
            if any(not any(inside(q, b) for b in boxes) for q in probes):
                yield la, lb, area


def main(names):
    found = 0
    for n in names or list(bs.BLOCKS):
        for state, parts in zip(("rest", "lit"), bs.BLOCKS[n]):
            for a, b, area in overlaps(parts):
                found += 1
                print("%s (%s): %s and %s overlap by %.2f px2" % (n, state, a, b, area))
    print("overlaps: %d in %d blocks" % (found, len(names or bs.BLOCKS)))
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
