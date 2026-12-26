package com.en001.bulwark.client.visual;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

final class PreviewRaster {
    final int w, h;
    final float[] r, g, b, depth;
    private final double[] view = new double[16];
    private double tanHalf, aspect;
    double[] eye;

    PreviewRaster(int w, int h) {
        this.w = w;
        this.h = h;
        r = new float[w * h];
        g = new float[w * h];
        b = new float[w * h];
        depth = new float[w * h];
    }

    void clearSky(int top, int bottom) {
        for (int y = 0; y < h; y++) {
            double t = (double) y / Math.max(1, h - 1);
            float cr = (float) lerp((top >> 16) & 255, (bottom >> 16) & 255, t);
            float cg = (float) lerp((top >> 8) & 255, (bottom >> 8) & 255, t);
            float cb = (float) lerp(top & 255, bottom & 255, t);
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                r[i] = cr;
                g[i] = cg;
                b[i] = cb;
                depth[i] = Float.MAX_VALUE;
            }
        }
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    void camera(double[] eye, double[] target, double fovDeg) {
        this.eye = eye.clone();
        double fx = target[0] - eye[0], fy = target[1] - eye[1], fz = target[2] - eye[2];
        double fl = Math.sqrt(fx * fx + fy * fy + fz * fz);
        fx /= fl;
        fy /= fl;
        fz /= fl;
        double ux = 0, uy = 1, uz = 0;
        double sx = fy * uz - fz * uy, sy = fz * ux - fx * uz, sz = fx * uy - fy * ux;
        double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
        sx /= sl;
        sy /= sl;
        sz /= sl;
        double tx = sy * fz - sz * fy, ty = sz * fx - sx * fz, tz = sx * fy - sy * fx;
        view[0] = sx;
        view[1] = sy;
        view[2] = sz;
        view[3] = tx;
        view[4] = ty;
        view[5] = tz;
        view[6] = fx;
        view[7] = fy;
        view[8] = fz;
        tanHalf = Math.tan(Math.toRadians(fovDeg) / 2);
        aspect = (double) w / h;
    }

    double[] toCam(double x, double y, double z) {
        double dx = x - eye[0], dy = y - eye[1], dz = z - eye[2];
        return new double[]{view[0] * dx + view[1] * dy + view[2] * dz, view[3] * dx + view[4] * dy + view[5] * dz,
                view[6] * dx + view[7] * dy + view[8] * dz};
    }

    static final int NEAR_ATTR = 6;

    private static List<double[][]> clipNear(double[][] tri, double near) {
        List<double[]> in = List.of(tri[0], tri[1], tri[2]);
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            double[] a = in.get(i), b = in.get((i + 1) % 3);
            boolean ain = a[2] >= near, bin = b[2] >= near;
            if (ain) {
                out.add(a);
            }
            if (ain != bin) {
                double t = (near - a[2]) / (b[2] - a[2]);
                double[] c = new double[a.length];
                for (int k = 0; k < a.length; k++) {
                    c[k] = a[k] + (b[k] - a[k]) * t;
                }
                out.add(c);
            }
        }
        List<double[][]> tris = new ArrayList<>();
        for (int i = 1; i + 1 < out.size(); i++) {
            tris.add(new double[][]{out.get(0), out.get(i), out.get(i + 1)});
        }
        return tris;
    }

    interface Shader {
        void shade(int index, double depth, double[] attr);
    }

    void triangle(double[][] cam, int cull, Shader shader) {
        for (double[][] t : clipNear(cam, 0.05)) {
            raster(t, cull, shader);
        }
    }

    private void raster(double[][] t, int cull, Shader shader) {
        int n = t[0].length - 3;
        double[] sx = new double[3], sy = new double[3], iw = new double[3];
        for (int i = 0; i < 3; i++) {
            double z = t[i][2];
            iw[i] = 1.0 / z;
            double ndcX = t[i][0] / (z * tanHalf * aspect);
            double ndcY = t[i][1] / (z * tanHalf);
            sx[i] = (ndcX * 0.5 + 0.5) * w;
            sy[i] = (0.5 - ndcY * 0.5) * h;
        }
        double area = (sx[1] - sx[0]) * (sy[2] - sy[0]) - (sx[2] - sx[0]) * (sy[1] - sy[0]);
        if (Math.abs(area) < 1e-9) {
            return;
        }
        if (cull == 1 && area > 0) {
            return;
        }
        int x0 = Math.max(0, (int) Math.floor(Math.min(sx[0], Math.min(sx[1], sx[2]))));
        int x1 = Math.min(w - 1, (int) Math.ceil(Math.max(sx[0], Math.max(sx[1], sx[2]))));
        int y0 = Math.max(0, (int) Math.floor(Math.min(sy[0], Math.min(sy[1], sy[2]))));
        int y1 = Math.min(h - 1, (int) Math.ceil(Math.max(sy[0], Math.max(sy[1], sy[2]))));
        double[] attr = new double[n];
        for (int y = y0; y <= y1; y++) {
            double py = y + 0.5;
            for (int x = x0; x <= x1; x++) {
                double px = x + 0.5;
                double w0 = ((sx[1] - px) * (sy[2] - py) - (sx[2] - px) * (sy[1] - py)) / area;
                double w1 = ((sx[2] - px) * (sy[0] - py) - (sx[0] - px) * (sy[2] - py)) / area;
                double w2 = 1 - w0 - w1;
                if (w0 < -1e-9 || w1 < -1e-9 || w2 < -1e-9) {
                    continue;
                }
                double invW = w0 * iw[0] + w1 * iw[1] + w2 * iw[2];
                double z = 1.0 / invW;
                double p0 = w0 * iw[0] * z, p1 = w1 * iw[1] * z, p2 = w2 * iw[2] * z;
                for (int k = 0; k < n; k++) {
                    attr[k] = p0 * t[0][3 + k] + p1 * t[1][3 + k] + p2 * t[2][3 + k];
                }
                shader.shade(y * w + x, z, attr);
            }
        }
    }

    void opaque(double[] pa, double[] pb, double[] pc, int color, double light) {
        double[][] cam = {cat(toCam(pa[0], pa[1], pa[2]), 0), cat(toCam(pb[0], pb[1], pb[2]), 0), cat(toCam(pc[0], pc[1], pc[2]), 0)};
        float cr = (float) (((color >> 16) & 255) * light), cg = (float) (((color >> 8) & 255) * light), cb = (float) ((color & 255) * light);
        triangle(cam, 0, (i, z, attr) -> {
            if (z < depth[i]) {
                depth[i] = (float) z;
                r[i] = cr;
                g[i] = cg;
                b[i] = cb;
            }
        });
    }

    private static double[] cat(double[] p, double... more) {
        double[] o = new double[p.length + more.length];
        System.arraycopy(p, 0, o, 0, p.length);
        System.arraycopy(more, 0, o, p.length, more.length);
        return o;
    }

    void box(double x0, double y0, double z0, double x1, double y1, double z1, int top, int side) {
        double[][] v = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] faces = {{3, 2, 6, 7}, {0, 4, 5, 1}, {0, 1, 2, 3}, {5, 4, 7, 6}, {4, 0, 3, 7}, {1, 5, 6, 2}};
        double[] light = {1.0, 0.5, 0.8, 0.7, 0.62, 0.9};
        for (int f = 0; f < 6; f++) {
            int[] q = faces[f];
            int c = f == 0 ? top : side;
            opaque(v[q[0]], v[q[1]], v[q[2]], c, light[f]);
            opaque(v[q[0]], v[q[2]], v[q[3]], c, light[f]);
        }
    }

    double groundCliff = Double.POSITIVE_INFINITY;

    void ground(double extent, int c1, int c2) {
        for (int y = 0; y < h; y++) {
            double ndcY = 1 - 2 * (y + 0.5) / h;
            for (int x = 0; x < w; x++) {
                double ndcX = 2 * (x + 0.5) / w - 1;
                double cx = ndcX * tanHalf * aspect, cy = ndcY * tanHalf;
                double dx = view[0] * cx + view[3] * cy + view[6], dy = view[1] * cx + view[4] * cy + view[7],
                        dz = view[2] * cx + view[5] * cy + view[8];
                if (dy >= -1e-6) {
                    continue;
                }
                double t = -eye[1] / dy;
                if (t <= 0) {
                    continue;
                }
                double hx = eye[0] + dx * t, hz = eye[2] + dz * t;
                if (hx >= groundCliff) {
                    continue;
                }
                int c = (((int) Math.floor(hx) + (int) Math.floor(hz)) & 1) == 0 ? c1 : c2;
                double fog = Math.min(1, Math.max(0, (t - 30) / Math.max(1, extent * 2)));
                int i = y * w + x;
                if (t < depth[i]) {
                    depth[i] = (float) t;
                    r[i] = (float) lerp(((c >> 16) & 255) * 0.92, r[i], fog * 0.85);
                    g[i] = (float) lerp(((c >> 8) & 255) * 0.92, g[i], fog * 0.85);
                    b[i] = (float) lerp((c & 255) * 0.92, b[i], fog * 0.85);
                }
            }
        }
    }

    BufferedImage image(int factor) {
        if (factor <= 1) {
            return image();
        }
        int ow = w / factor, oh = h / factor;
        BufferedImage img = new BufferedImage(ow, oh, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < oh; y++) {
            for (int x = 0; x < ow; x++) {
                double sr = 0, sg = 0, sb = 0;
                for (int j = 0; j < factor; j++) {
                    for (int k = 0; k < factor; k++) {
                        int i = (y * factor + j) * w + x * factor + k;
                        sr += Math.max(0, Math.min(255, r[i]));
                        sg += Math.max(0, Math.min(255, g[i]));
                        sb += Math.max(0, Math.min(255, b[i]));
                    }
                }
                double n = factor * factor;
                img.setRGB(x, y, ((int) (sr / n) << 16) | ((int) (sg / n) << 8) | (int) (sb / n));
            }
        }
        return img;
    }

    void layer(float[] verts, int count, boolean additive, TexturePixels.Pixels tex) {
        int quads = count / 4;
        List<double[][]> tris = new ArrayList<>(quads * 2);
        List<Double> keys = new ArrayList<>(quads * 2);
        for (int q = 0; q < quads; q++) {
            double[][] t = new double[4][];
            for (int k = 0; k < 4; k++) {
                int o = (q * 4 + k) * 9;
                double[] c = toCam(verts[o], verts[o + 1], verts[o + 2]);
                t[k] = new double[]{c[0], c[1], c[2], verts[o + 3], verts[o + 4], verts[o + 5], verts[o + 6], verts[o + 7], verts[o + 8]};
            }
            addTriangle(tris, keys, t[0], t[1], t[2]);
            if (t[2][0] != t[3][0] || t[2][1] != t[3][1] || t[2][2] != t[3][2]) {
                addTriangle(tris, keys, t[2], t[3], t[0]);
            }
        }
        Integer[] order = new Integer[tris.size()];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        if (!additive) {
            java.util.Arrays.sort(order, (x, y) -> Double.compare(keys.get(y), keys.get(x)));
        }
        for (int idx : order) {
            double[][] t = tris.get(idx);
            triangle(t, additive ? 1 : 0, (i, z, a) -> {
                if (z > depth[i] + 1e-4) {
                    return;
                }
                int texel = tex == null ? 255 : tex.sample(a[4], a[5]);
                double ta = texel / 255.0;
                if (additive) {
                    r[i] += (float) (a[0] * ta);
                    g[i] += (float) (a[1] * ta);
                    b[i] += (float) (a[2] * ta);
                } else {
                    if (ta < 0.1) {
                        return;
                    }
                    double al = Math.max(0, Math.min(1, ta * a[3] / 255.0));
                    r[i] = (float) (r[i] * (1 - al) + a[0] * ta * al);
                    g[i] = (float) (g[i] * (1 - al) + a[1] * ta * al);
                    b[i] = (float) (b[i] * (1 - al) + a[2] * ta * al);
                }
            });
        }
    }

    private static void addTriangle(List<double[][]> tris, List<Double> keys, double[] a, double[] b, double[] c) {
        tris.add(new double[][]{a, b, c});
        keys.add(a[2] + b[2] + c[2]);
    }

    void particle(double x, double y, double z, int color, double size) {
        double[] c = toCam(x, y, z);
        if (c[2] < 0.1) {
            return;
        }
        double sx = (c[0] / (c[2] * tanHalf * aspect) * 0.5 + 0.5) * w;
        double sy = (0.5 - c[1] / (c[2] * tanHalf) * 0.5) * h;
        int rad = (int) Math.max(1, Math.round(size * h / (c[2] * tanHalf * 2) * 0.12));
        rad = Math.min(rad, 3);
        for (int dy = -rad + 1; dy < rad; dy++) {
            for (int dx = -rad + 1; dx < rad; dx++) {
                int px = (int) sx + dx, py = (int) sy + dy;
                if (px < 0 || py < 0 || px >= w || py >= h) {
                    continue;
                }
                int i = py * w + px;
                if (c[2] > depth[i]) {
                    continue;
                }
                r[i] += ((color >> 16) & 255) * 0.8f;
                g[i] += ((color >> 8) & 255) * 0.8f;
                b[i] += (color & 255) * 0.8f;
            }
        }
    }

    BufferedImage image() {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < w * h; i++) {
            int cr = (int) Math.max(0, Math.min(255, r[i])), cg = (int) Math.max(0, Math.min(255, g[i])), cb = (int) Math.max(0, Math.min(255, b[i]));
            img.setRGB(i % w, i / w, (cr << 16) | (cg << 8) | cb);
        }
        return img;
    }
}
