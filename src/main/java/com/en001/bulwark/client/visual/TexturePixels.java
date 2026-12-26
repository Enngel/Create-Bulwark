package com.en001.bulwark.client.visual;

import com.en001.bulwark.visual.VisualDefs.LayerDef;
import com.en001.bulwark.visual.LayerType;

import java.util.Random;
import java.util.Set;

public final class TexturePixels {
    private static final double S3 = Math.sqrt(3.0);
    private static final Set<String> PROCEDURAL_FAMILIES = Set.of("plain", "hex_lattice", "tri_lattice", "grid", "dots",
            "brick_plates", "voronoi_cells", "noise_flow", "caustics", "ribs", "bands", "weave", "circuit", "glyphs");

    public record Pixels(String key, int w, int h, byte[] a, float aspect) {
        public int sample(double u, double v) {
            int x = Math.floorMod((int) Math.floor(u * w), w);
            int y = Math.floorMod((int) Math.floor(v * h), h);
            return a[y * w + x] & 255;
        }
    }

    private TexturePixels() {
    }

    public static String family(LayerDef layer) {
        LayerType type = LayerType.byId(layer.type());
        if (type == null) {
            throw new IllegalArgumentException("Unknown layer type: " + layer.type());
        }
        return type.textureFamily();
    }

    public static String key(LayerDef layer) {
        String type = family(layer);
        float lw = layer.param("line_width", 0.08f);
        int cells = (int) layer.param("cells", 8);
        int octaves = (int) layer.param("octaves", 3);
        return type + "|" + Math.round(lw * 1000) + "|" + cells + "|" + octaves;
    }

    public static boolean fine(String family) {
        return LayerType.isFineFamily(family);
    }

    public static boolean supportsFamily(String family) {
        return PROCEDURAL_FAMILIES.contains(family);
    }

    public static Pixels generate(LayerDef layer) {
        String type = family(layer);
        float lw = layer.param("line_width", 0.08f);
        int cells = (int) layer.param("cells", 8);
        int octaves = (int) layer.param("octaves", 3);
        String key = key(layer);
        if (!PROCEDURAL_FAMILIES.contains(type)) {
            throw new IllegalArgumentException("Unsupported procedural texture family: " + type);
        }
        int w;
        int h;
        switch (type) {
            case "hex_lattice" -> {
                w = 256;
                h = (int) Math.round(256 * 3.0 / (2 * S3));
            }
            case "tri_lattice" -> {
                w = 256;
                h = (int) Math.round(256 * S3);
            }
            case "plain" -> {
                w = 4;
                h = 4;
            }
            case "ribs", "bands" -> {
                w = 64;
                h = 64;
            }
            default -> {
                w = 256;
                h = 256;
            }
        }
        Random rnd = new Random(key.hashCode());
        double[][] pts = new double[Math.max(1, cells)][2];
        for (double[] p : pts) {
            p[0] = rnd.nextDouble();
            p[1] = rnd.nextDouble();
        }
        double[] lattice = new double[64];
        for (int i = 0; i < lattice.length; i++) {
            lattice[i] = rnd.nextDouble();
        }
        byte[] out = new byte[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double u = (x + 0.5) / w;
                double v = (y + 0.5) / h;
                double a = switch (type) {
                    case "hex_lattice" -> hex(u * 2 * S3, v * 3.0, lw);
                    case "tri_lattice" -> tri(u, v * S3, lw);
                    case "grid" -> grid(u, v, lw);
                    case "dots" -> dots(u, v);
                    case "brick_plates" -> plates(u * 2, v * 2, lw);
                    case "voronoi_cells" -> voronoi(u, v, pts, lw);
                    case "noise_flow" -> noise(u, v, lattice, octaves);
                    case "caustics" -> caustics(u, v);
                    case "ribs" -> rib(u, lw);
                    case "bands" -> rib(v, lw);
                    case "weave" -> weave(u, v, lw);
                    case "circuit" -> circuit(u, v, lw, cells, key.hashCode());
                    case "glyphs" -> glyph(u, v, lw, key.hashCode());
                    case "plain" -> 1.0;
                    default -> throw new IllegalStateException("Missing pixel generator for family: " + type);
                };
                out[y * w + x] = (byte) Math.round(Math.max(0, Math.min(1, a)) * 255);
            }
        }
        return new Pixels(key, w, h, out, (float) h / w);
    }

    private static double smooth(double e0, double e1, double x) {
        double t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
        return t * t * (3 - 2 * t);
    }

    private static double hex(double x, double y, double lw) {
        double best = Double.MAX_VALUE;
        double bx = 0, by = 0;
        for (int j = -1; j <= 2; j++) {
            for (int i = -1; i <= 2; i++) {
                double cx = i * S3 + ((j & 1) == 1 ? S3 / 2 : 0);
                double cy = j * 1.5;
                double d = (x - cx) * (x - cx) + (y - cy) * (y - cy);
                if (d < best) {
                    best = d;
                    bx = x - cx;
                    by = y - cy;
                }
            }
        }
        double hd = Math.max(Math.abs(bx), Math.max(Math.abs(bx * 0.5 + by * S3 / 2), Math.abs(-bx * 0.5 + by * S3 / 2)));
        double apothem = S3 / 2;
        double line = smooth(apothem - lw * 2.5, apothem - lw * 0.5, hd);
        return Math.max(0.10, line);
    }

    private static double lineDist(double t) {
        double f = t - Math.floor(t);
        return Math.min(f, 1 - f);
    }

    private static double tri(double x, double y, double lw) {
        double h = S3 / 2;
        double d1 = lineDist(y / h);
        double d2 = lineDist((x * 0.866 + y * 0.5) / h);
        double d3 = lineDist((-x * 0.866 + y * 0.5) / h);
        double d = Math.min(d1, Math.min(d2, d3)) * h;
        return Math.max(0.08, 1 - smooth(lw * 0.3, lw * 1.2, d));
    }

    private static double grid(double x, double y, double lw) {
        double d = Math.min(lineDist(x), lineDist(y));
        return Math.max(0.06, 1 - smooth(lw * 0.3, lw * 1.2, d));
    }

    private static double dots(double x, double y) {
        double dx = (x - Math.floor(x)) - 0.5, dy = (y - Math.floor(y)) - 0.5;
        return 1 - smooth(0.15, 0.25, Math.sqrt(dx * dx + dy * dy));
    }

    private static double plates(double x, double y, double lw) {
        double row = Math.floor(y);
        double px = x + (((int) row & 1) == 1 ? 1.0 : 0.0);
        double fx = (px / 2) - Math.floor(px / 2);
        double fy = y - row;
        double seam = Math.min(Math.min(fx, 1 - fx) * 2, Math.min(fy, 1 - fy));
        double a = 0.30 + 0.25 * (1 - fy);
        if (seam < lw * 0.6) {
            a = 0.85;
        }
        double rx = Math.min(fx, 1 - fx) * 2, ry = Math.min(fy, 1 - fy);
        if (Math.abs(rx - 0.12) < 0.05 && Math.abs(ry - 0.18) < 0.07) {
            a = 1.0;
        }
        return a;
    }

    private static double voronoi(double x, double y, double[][] pts, double lw) {
        double f1 = 9, f2 = 9;
        for (double[] p : pts) {
            for (int oy = -1; oy <= 1; oy++) {
                for (int ox = -1; ox <= 1; ox++) {
                    double dx = x - (p[0] + ox), dy = y - (p[1] + oy);
                    double d = Math.sqrt(dx * dx + dy * dy);
                    if (d < f1) {
                        f2 = f1;
                        f1 = d;
                    } else if (d < f2) {
                        f2 = d;
                    }
                }
            }
        }
        return Math.max(0.08, 1 - smooth(lw * 0.15, lw * 0.6, f2 - f1));
    }

    private static double noise(double x, double y, double[] lattice, int octaves) {
        double sum = 0, amp = 0.55, norm = 0;
        int freq = 4;
        for (int o = 0; o < Math.max(1, octaves); o++) {
            sum += amp * valueNoise(x * freq, y * freq, freq, lattice);
            norm += amp;
            amp *= 0.5;
            freq *= 2;
        }
        double n = sum / norm;
        return smooth(0.35, 0.75, n);
    }

    private static double valueNoise(double x, double y, int period, double[] l) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        double fx = x - xi, fy = y - yi;
        double a = l[hash(xi, yi, period)], b = l[hash(xi + 1, yi, period)];
        double c = l[hash(xi, yi + 1, period)], d = l[hash(xi + 1, yi + 1, period)];
        double sx = fx * fx * (3 - 2 * fx), sy = fy * fy * (3 - 2 * fy);
        return (a + (b - a) * sx) * (1 - sy) + (c + (d - c) * sx) * sy;
    }

    private static int hash(int x, int y, int period) {
        x = Math.floorMod(x, period);
        y = Math.floorMod(y, period);
        return Math.floorMod(x * 73856093 ^ y * 19349663, 64);
    }

    private static double caustics(double x, double y) {
        double t = 2 * Math.PI;
        double c = Math.abs(Math.sin(t * (2 * x + y) + Math.sin(t * y) * 1.3))
                * Math.abs(Math.sin(t * (x - 2 * y) + Math.cos(t * x) * 1.1))
                + 0.6 * Math.abs(Math.sin(t * (3 * x + 2 * y)));
        return Math.pow(Math.max(0, 1 - c / 1.6), 3) * 1.4 + 0.05;
    }

    private static double rib(double t, double lw) {
        double d = lineDist(t);
        double core = 1 - smooth(lw * 0.5, lw * 0.9, d);
        double shoulder = 0.35 * (1 - smooth(lw * 0.9, lw * 2.4, d));
        return Math.max(core, shoulder);
    }

    private static double circuit(double x, double y, double lw, int cells, long seed) {
        int n = Math.max(3, Math.min(16, cells));
        double gx = x * n, gy = y * n;
        int ix = (int) Math.floor(gx), iy = (int) Math.floor(gy);
        double fx = gx - ix, fy = gy - iy;
        double w = Math.max(0.03, Math.min(0.3, lw)) * 0.6;
        double best = 0;
        for (int oy = -1; oy <= 1; oy++) {
            for (int ox = -1; ox <= 1; ox++) {
                int cx = ix + ox, cy = iy + oy;
                double px = fx - ox - 0.5, py = fy - oy - 0.5;
                long h = cellHash(Math.floorMod(cx, n), Math.floorMod(cy, n), seed);
                boolean right = (h & 3) != 0, down = ((h >> 2) & 3) == 0, pad = ((h >> 4) & 7) < 3, via = ((h >> 7) & 7) == 0;
                double t = 0;
                if (right && py > -w && py < w && px > 0 && px < 1) {
                    t = 1 - smooth(w * 0.55, w, Math.abs(py));
                }
                if (down && px > -w && px < w && py > 0 && py < 1) {
                    t = Math.max(t, 1 - smooth(w * 0.55, w, Math.abs(px)));
                }
                double d = Math.max(Math.abs(px), Math.abs(py));
                if (pad) {
                    t = Math.max(t, 1 - smooth(w * 1.4, w * 1.9, d));
                }
                if (via) {
                    double r = Math.sqrt(px * px + py * py);
                    t = Math.max(t, (1 - smooth(w * 0.4, w * 0.8, Math.abs(r - w * 2.2))) * 0.9);
                }
                best = Math.max(best, t);
            }
        }
        return Math.max(0.04, best);
    }

    private static double glyph(double x, double y, double lw, long seed) {
        int gx = (int) Math.floor(x * 4), gy = (int) Math.floor(y * 2);
        double fx = x * 4 - gx, fy = y * 2 - gy;
        long h = cellHash(gx, gy, seed);
        double px = fx - 0.5, py = (fy - 0.5) * 0.5 * 2;
        double r = Math.sqrt(px * px + py * py), a = Math.atan2(py, px);
        double lwG = Math.max(0.02, lw * 0.5);
        double ring = 1 - smooth(lwG * 0.5, lwG, Math.abs(r - 0.38));
        int gaps = 1 + (int) (h & 3);
        double gapAt = ((h >> 2) & 63) / 64.0 * Math.PI * 2;
        double ang = Math.floorMod((long) Math.floor((a - gapAt) / (Math.PI * 2 / gaps) * 1000), 1000) / 1000.0;
        if (ang < 0.12) {
            ring = 0;
        }
        double arcR = 0.18 + ((h >> 8) & 3) * 0.03;
        double arcSpan = 0.35 + ((h >> 10) & 7) / 10.0;
        double arcStart = ((h >> 13) & 63) / 64.0 * Math.PI * 2;
        double da = Math.floorMod((long) Math.floor((a - arcStart) / (Math.PI * 2) * 1000), 1000) / 1000.0;
        double arc = da < arcSpan ? 1 - smooth(lwG * 0.5, lwG, Math.abs(r - arcR)) : 0;
        double strokes = 0;
        int nStroke = 1 + (int) ((h >> 19) & 3);
        for (int s = 0; s < nStroke; s++) {
            double sa = ((h >> (21 + s * 5)) & 31) / 32.0 * Math.PI * 2;
            double ux = Math.cos(sa), uy = Math.sin(sa);
            double along = px * ux + py * uy, across = Math.abs(-px * uy + py * ux);
            if (along > arcR && along < 0.38) {
                strokes = Math.max(strokes, 1 - smooth(lwG * 0.5, lwG, across));
            }
        }
        double dotA = ((h >> 41) & 31) / 32.0 * Math.PI * 2;
        double ddx = px - Math.cos(dotA) * 0.08, ddy = py - Math.sin(dotA) * 0.08;
        double dot = ((h >> 46) & 1) == 0 ? 1 - smooth(0.035, 0.055, Math.sqrt(ddx * ddx + ddy * ddy)) : 0;
        return Math.max(0.03, Math.max(Math.max(ring, arc), Math.max(strokes, dot)));
    }

    private static long cellHash(int x, int y, long seed) {
        long h = seed * 0x9E3779B97F4A7C15L + x * 0xC2B2AE3D27D4EB4FL + y * 0x165667B19E3779F9L;
        h ^= (h >>> 33);
        h *= 0xFF51AFD7ED558CCDL;
        h ^= (h >>> 33);
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= (h >>> 33);
        return h;
    }

    private static double weave(double x, double y, double lw) {
        double a = x + y, b = x - y;
        double da = lineDist(a), db = lineDist(b);
        double sa = 1 - smooth(lw * 0.45, lw * 0.85, da);
        double sb = 1 - smooth(lw * 0.45, lw * 0.85, db);
        boolean aOnTop = ((int) Math.floor(a) + (int) Math.floor(b) & 1) == 0;
        double strands = aOnTop ? Math.max(sa, sb * 0.62) : Math.max(sb, sa * 0.62);
        double knot = 1 - smooth(lw * 0.9, lw * 1.5, Math.sqrt(da * da + db * db));
        return Math.max(strands * 0.85, knot);
    }
}
