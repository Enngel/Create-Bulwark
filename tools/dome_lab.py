import json
import math
import os
import sys

import numpy as np

Q = 4096.0


def quant(v):
    return np.round(np.asarray(v, dtype=np.float64) * Q) / Q


def sg_like_dome(radius, rings=16, segments=32, center=(0.5, 0.5, 0.5)):
    cx, cy, cz = center
    grid = []
    for i in range(rings + 1):
        theta = math.pi / 2 * i / rings
        h = math.sin(theta) * radius
        y = cy + math.cos(theta) * radius
        grid.append([(cx + math.cos(2 * math.pi * j / segments) * h, y,
                      cz + math.sin(2 * math.pi * j / segments) * h) for j in range(segments)])
    tris = []
    c = np.array(center)

    def add(a, b, d):
        a, b, d = map(np.array, (a, b, d))
        n = np.cross(b - a, d - a)
        if np.dot(n, n) < 1e-12:
            return
        cen = (a + b + d) / 3
        if np.dot(n, cen - c) < 0:
            b, d = d, b
        tris.append((a, b, d))

    apex = grid[0][0]
    for j in range(segments):
        add(apex, grid[1][(j + 1) % segments], grid[1][j])
    for i in range(2, rings + 1):
        for j in range(segments):
            j1 = (j + 1) % segments
            a, b = grid[i - 1][j], grid[i - 1][j1]
            cc, d = grid[i][j], grid[i][j1]
            add(b, d, cc)
            add(b, cc, a)
    return quant(np.array(tris))


def subdivide(tris, center, radius):
    c = np.array(center)
    out = []

    def mid(p, q):
        m = (p + q) * 0.5
        d = m - c
        return c + d * radius / np.linalg.norm(d)

    for a, b, cc in tris:
        ab, bc, ca = mid(a, b), mid(b, cc), mid(cc, a)
        out += [(a, ab, ca), (ab, b, bc), (ca, bc, cc), (ab, bc, ca)]
    return np.array(out)


def emit(tris, additive, fixed):
    s = []
    for a, b, c in tris:
        s += [a, b, c, c] if fixed else [a, b, c]
        if additive:
            s += [a, c, b, b] if fixed else [a, c, b]
    return np.array(s)


def quads(stream):
    n = len(stream) // 4 * 4
    q = stream[:n].reshape(-1, 4, 3)
    t1 = q[:, [0, 1, 2]]
    t2 = q[:, [2, 3, 0]]
    out = np.concatenate([t1, t2])
    area = np.linalg.norm(np.cross(out[:, 1] - out[:, 0], out[:, 2] - out[:, 0]), axis=1)
    return out[area > 1e-9]


def coverage(drawn, center, radius, samples=20000, seed=7):
    rng = np.random.default_rng(seed)
    v = rng.normal(size=(samples * 3, 3))
    v = v[v[:, 1] > 0.02][:samples]
    v /= np.linalg.norm(v, axis=1, keepdims=True)
    c = np.array(center)
    a = drawn[:, 0] - c
    b = drawn[:, 1] - c
    d = drawn[:, 2] - c
    counts = np.zeros(len(v), dtype=np.int32)
    for k in range(0, len(drawn), 512):
        A, B, D = a[k:k + 512], b[k:k + 512], d[k:k + 512]
        s1 = np.einsum('ti,pi->tp', np.cross(A, B), v)
        s2 = np.einsum('ti,pi->tp', np.cross(B, D), v)
        s3 = np.einsum('ti,pi->tp', np.cross(D, A), v)
        front = np.einsum('ti,pi->tp', A + B + D, v) > 0
        inside = (((s1 >= 0) & (s2 >= 0) & (s3 >= 0)) | ((s1 <= 0) & (s2 <= 0) & (s3 <= 0))) & front
        counts += inside.sum(axis=0)
    hist = {str(k): int((counts == k).sum()) for k in range(0, 4)}
    hist["4+"] = int((counts >= 4).sum())
    return {"samples": int(len(v)), "hole_pct": round(100 * (counts == 0).mean(), 2),
            "exact_pct": round(100 * (counts == 1).mean(), 2), "overdraw_pct": round(100 * (counts >= 2).mean(), 2),
            "hist": hist}


def crack_metric(tris, noise):
    n = len(tris)
    e = np.stack([np.linalg.norm(tris[:, 1] - tris[:, 0], axis=1), np.linalg.norm(tris[:, 2] - tris[:, 1], axis=1),
                  np.linalg.norm(tris[:, 0] - tris[:, 2], axis=1)], axis=1).min(axis=1)
    limit = np.repeat(e * 0.18, 3)
    verts = tris.reshape(-1, 3)
    disp = np.clip(np.full(len(verts), noise), -limit, limit)
    key = np.round(verts * Q).astype(np.int64)
    _, inv = np.unique(key, axis=0, return_inverse=True)
    lo = np.full(inv.max() + 1, np.inf)
    hi = np.full(inv.max() + 1, -np.inf)
    np.minimum.at(lo, inv, disp)
    np.maximum.at(hi, inv, disp)
    gap = hi - lo
    return {"triangles": int(n), "shortest_edge_min": round(float(e.min()), 4), "clamp_min": round(float(limit.min()), 4),
            "max_crack": round(float(gap.max()), 4), "verts_with_crack_pct": round(100 * float((gap > 1e-4).mean()), 2)}


def apex_uv(tris, center, ring):
    c = np.array(center)
    v = tris.reshape(-1, 3) - c
    horiz = np.hypot(v[:, 0], v[:, 2])
    u = np.arctan2(v[:, 2], v[:, 0]) * ring
    apex = horiz < 1e-6
    t = tris.reshape(-1, 3, 3)
    hz = np.hypot(t[..., 0] - c[0], t[..., 2] - c[2])
    fan = (hz < 1e-6).any(axis=1)
    uu = u.reshape(-1, 3)
    span = (uu.max(axis=1) - uu.min(axis=1))[fan]
    return {"apex_vertices": int(apex.sum()), "apex_triangles": int(fan.sum()),
            "apex_triangle_u_span_blocks_max": round(float(span.max()), 2) if len(span) else 0.0}


def write_obj(path, tris):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        for t in tris:
            for p in t:
                f.write("v %.5f %.5f %.5f\n" % (p[0], p[2], p[1]))
        for i in range(len(tris)):
            f.write("f %d %d %d\n" % (i * 3 + 1, i * 3 + 2, i * 3 + 3))


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else "build/dome_lab"
    radius = float(sys.argv[2]) if len(sys.argv) > 2 else 8.0
    os.makedirs(out, exist_ok=True)
    center = (0.5, 0.5, 0.5)
    base = sg_like_dome(radius)
    report = {"radius": radius, "base_triangles": int(len(base)), "levels": {}}
    lod = base
    for level in range(0, 3):
        if level:
            lod = subdivide(lod, center, radius)
        entry = {"triangles": int(len(lod))}
        for additive in (False, True):
            for fixed in (False, True):
                drawn = quads(emit(lod, additive, fixed))
                key = ("additive" if additive else "translucent") + ("_fixed" if fixed else "_old")
                cov = coverage(drawn, center, radius, samples=12000 if level < 2 else 6000)
                entry[key] = {"drawn_triangles": int(len(drawn)), **cov}
                if level <= 1:
                    write_obj(os.path.join(out, "L%d_%s.obj" % (level, key)), drawn)
        entry["cracks_idle_0.05"] = crack_metric(lod, 0.05)
        entry["cracks_critical_0.11"] = crack_metric(lod, 0.11)
        entry["apex_uv"] = apex_uv(lod, center, max(0.5, radius))
        report["levels"][str(level)] = entry
        if level <= 1:
            write_obj(os.path.join(out, "L%d_intended.obj" % level), lod)
    with open(os.path.join(out, "dome_lab_r%g.json" % radius), "w", encoding="utf-8") as f:
        json.dump(report, f, indent=1)
    print(json.dumps(report, indent=1))


if __name__ == "__main__":
    main()
