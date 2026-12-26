package com.en001.bulwark.field;

import com.en001.bulwark.shape.ShapeMesh;

public final class ShellMesh {
    private static final int MAX_CELLS_PER_AXIS = 128;

    private final int count;
    private final double[] tri;
    private final double[] normal;
    private final double minX, minY, minZ, maxX, maxY, maxZ;
    private final double cell;
    private final int nx, ny, nz;
    private final int[] cellStart;
    private final int[] cellTris;
    private final int[] mark;
    private int stamp;

    private ShellMesh(double[] tri, int count) {
        this.count = count;
        this.tri = tri;
        this.normal = new double[count * 3];
        double x0 = Double.POSITIVE_INFINITY, y0 = x0, z0 = x0, x1 = Double.NEGATIVE_INFINITY, y1 = x1, z1 = x1;
        for (int t = 0; t < count; t++) {
            int o = t * 9;
            for (int k = 0; k < 9; k += 3) {
                x0 = Math.min(x0, tri[o + k]);
                y0 = Math.min(y0, tri[o + k + 1]);
                z0 = Math.min(z0, tri[o + k + 2]);
                x1 = Math.max(x1, tri[o + k]);
                y1 = Math.max(y1, tri[o + k + 1]);
                z1 = Math.max(z1, tri[o + k + 2]);
            }
            double ux = tri[o + 3] - tri[o], uy = tri[o + 4] - tri[o + 1], uz = tri[o + 5] - tri[o + 2];
            double vx = tri[o + 6] - tri[o], vy = tri[o + 7] - tri[o + 1], vz = tri[o + 8] - tri[o + 2];
            double cx = uy * vz - uz * vy, cy = uz * vx - ux * vz, cz = ux * vy - uy * vx;
            double len = Math.sqrt(cx * cx + cy * cy + cz * cz);
            if (len > 0) {
                normal[t * 3] = cx / len;
                normal[t * 3 + 1] = cy / len;
                normal[t * 3 + 2] = cz / len;
            }
        }
        double pad = 1.0e-4;
        minX = x0 - pad;
        minY = y0 - pad;
        minZ = z0 - pad;
        maxX = x1 + pad;
        maxY = y1 + pad;
        maxZ = z1 + pad;
        double volume = Math.max(1.0e-6, (maxX - minX) * (maxY - minY) * (maxZ - minZ));
        double longest = Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ));
        cell = Math.max(Math.max(0.25, longest / MAX_CELLS_PER_AXIS), Math.cbrt(volume / Math.max(1, count)));
        nx = Math.max(1, (int) Math.ceil((maxX - minX) / cell));
        ny = Math.max(1, (int) Math.ceil((maxY - minY) / cell));
        nz = Math.max(1, (int) Math.ceil((maxZ - minZ) / cell));
        int cells = nx * ny * nz;
        int[] counts = new int[cells + 1];
        for (int pass = 0; pass < 2; pass++) {
            int[] fill = pass == 1 ? new int[cells] : null;
            for (int t = 0; t < count; t++) {
                int o = t * 9;
                double tx0 = Math.min(tri[o], Math.min(tri[o + 3], tri[o + 6]));
                double ty0 = Math.min(tri[o + 1], Math.min(tri[o + 4], tri[o + 7]));
                double tz0 = Math.min(tri[o + 2], Math.min(tri[o + 5], tri[o + 8]));
                double tx1 = Math.max(tri[o], Math.max(tri[o + 3], tri[o + 6]));
                double ty1 = Math.max(tri[o + 1], Math.max(tri[o + 4], tri[o + 7]));
                double tz1 = Math.max(tri[o + 2], Math.max(tri[o + 5], tri[o + 8]));
                int ix0 = ix(tx0), ix1 = ix(tx1), iy0 = iy(ty0), iy1 = iy(ty1), iz0 = iz(tz0), iz1 = iz(tz1);
                for (int x = ix0; x <= ix1; x++) {
                    for (int y = iy0; y <= iy1; y++) {
                        for (int z = iz0; z <= iz1; z++) {
                            int c = (x * ny + y) * nz + z;
                            if (pass == 0) {
                                counts[c + 1]++;
                            } else {
                                cellTrisTmp[counts[c] + fill[c]++] = t;
                            }
                        }
                    }
                }
            }
            if (pass == 0) {
                for (int c = 0; c < cells; c++) {
                    counts[c + 1] += counts[c];
                }
                cellTrisTmp = new int[counts[cells]];
            }
        }
        cellStart = counts;
        cellTris = cellTrisTmp;
        cellTrisTmp = null;
        mark = new int[count];
    }

    private int[] cellTrisTmp;

    public static ShellMesh of(ShapeMesh m) {
        double[] t = new double[m.count() * 9];
        for (int i = 0; i < m.count() * 3; i++) {
            t[i * 3] = m.px()[i];
            t[i * 3 + 1] = m.py()[i];
            t[i * 3 + 2] = m.pz()[i];
        }
        return new ShellMesh(t, m.count());
    }

    public static ShellMesh of(double[] tris, int count) {
        return new ShellMesh(tris, count);
    }

    public int triangles() {
        return count;
    }

    public double minX() {
        return minX;
    }

    public double minY() {
        return minY;
    }

    public double minZ() {
        return minZ;
    }

    public double maxX() {
        return maxX;
    }

    public double maxY() {
        return maxY;
    }

    public double maxZ() {
        return maxZ;
    }

    public double normal(int t, int k) {
        return normal[t * 3 + k];
    }

    public double[] clip(double ax, double ay, double az, double bx, double by, double bz) {
        if (count == 0 || !(Math.abs(ax) + Math.abs(ay) + Math.abs(az) + Math.abs(bx) + Math.abs(by) + Math.abs(bz) < 1.0e9)) {
            return null;
        }
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double[] span = slab(ax, ay, az, dx, dy, dz);
        if (span == null) {
            return null;
        }
        if (++stamp == Integer.MAX_VALUE) {
            java.util.Arrays.fill(mark, 0);
            stamp = 1;
        }
        double t0 = span[0], t1 = span[1];
        double sx = ax + dx * t0, sy = ay + dy * t0, sz = az + dz * t0;
        int x = ix(sx), y = iy(sy), z = iz(sz);
        int stepX = dx > 0 ? 1 : dx < 0 ? -1 : 0, stepY = dy > 0 ? 1 : dy < 0 ? -1 : 0, stepZ = dz > 0 ? 1 : dz < 0 ? -1 : 0;
        double nextX = stepX == 0 ? Double.POSITIVE_INFINITY : (minX + (x + (stepX > 0 ? 1 : 0)) * cell - ax) / dx;
        double nextY = stepY == 0 ? Double.POSITIVE_INFINITY : (minY + (y + (stepY > 0 ? 1 : 0)) * cell - ay) / dy;
        double nextZ = stepZ == 0 ? Double.POSITIVE_INFINITY : (minZ + (z + (stepZ > 0 ? 1 : 0)) * cell - az) / dz;
        double deltaX = stepX == 0 ? Double.POSITIVE_INFINITY : cell / Math.abs(dx);
        double deltaY = stepY == 0 ? Double.POSITIVE_INFINITY : cell / Math.abs(dy);
        double deltaZ = stepZ == 0 ? Double.POSITIVE_INFINITY : cell / Math.abs(dz);
        double bestT = Double.POSITIVE_INFINITY;
        int best = -1;
        while (true) {
            int c = (x * ny + y) * nz + z;
            for (int k = cellStart[c]; k < cellStart[c + 1]; k++) {
                int t = cellTris[k];
                if (mark[t] == stamp) {
                    continue;
                }
                mark[t] = stamp;
                double h = hit(t, ax, ay, az, dx, dy, dz);
                if (h >= 0 && h <= 1 && h < bestT) {
                    bestT = h;
                    best = t;
                }
            }
            double cellExit = Math.min(nextX, Math.min(nextY, nextZ));
            if (best >= 0 && bestT <= cellExit) {
                break;
            }
            if (cellExit > t1) {
                break;
            }
            if (nextX <= nextY && nextX <= nextZ) {
                x += stepX;
                nextX += deltaX;
                if (x < 0 || x >= nx) {
                    break;
                }
            } else if (nextY <= nextZ) {
                y += stepY;
                nextY += deltaY;
                if (y < 0 || y >= ny) {
                    break;
                }
            } else {
                z += stepZ;
                nextZ += deltaZ;
                if (z < 0 || z >= nz) {
                    break;
                }
            }
        }
        if (best < 0) {
            return null;
        }
        return new double[]{bestT, ax + dx * bestT, ay + dy * bestT, az + dz * bestT,
                normal[best * 3], normal[best * 3 + 1], normal[best * 3 + 2]};
    }

    double[] clipEveryTriangle(double ax, double ay, double az, double bx, double by, double bz) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double bestT = Double.POSITIVE_INFINITY;
        int best = -1;
        for (int t = 0; t < count; t++) {
            double h = hit(t, ax, ay, az, dx, dy, dz);
            if (h >= 0 && h <= 1 && h < bestT) {
                bestT = h;
                best = t;
            }
        }
        return best < 0 ? null : new double[]{bestT, ax + dx * bestT, ay + dy * bestT, az + dz * bestT,
                normal[best * 3], normal[best * 3 + 1], normal[best * 3 + 2]};
    }

    private double[] slab(double ax, double ay, double az, double dx, double dy, double dz) {
        double t0 = 0, t1 = 1;
        double[] o = {ax, ay, az}, d = {dx, dy, dz}, lo = {minX, minY, minZ}, hi = {maxX, maxY, maxZ};
        for (int k = 0; k < 3; k++) {
            if (Math.abs(d[k]) < 1.0e-12) {
                if (o[k] < lo[k] || o[k] > hi[k]) {
                    return null;
                }
                continue;
            }
            double a = (lo[k] - o[k]) / d[k], b = (hi[k] - o[k]) / d[k];
            if (a > b) {
                double s = a;
                a = b;
                b = s;
            }
            t0 = Math.max(t0, a);
            t1 = Math.min(t1, b);
            if (t0 > t1) {
                return null;
            }
        }
        return new double[]{t0, t1};
    }

    private static final double SEAM = 1.0e-7;

    private double hit(int t, double ox, double oy, double oz, double dx, double dy, double dz) {
        int o = t * 9;
        double ax = tri[o], ay = tri[o + 1], az = tri[o + 2];
        double e1x = tri[o + 3] - ax, e1y = tri[o + 4] - ay, e1z = tri[o + 5] - az;
        double e2x = tri[o + 6] - ax, e2y = tri[o + 7] - ay, e2z = tri[o + 8] - az;
        double px = dy * e2z - dz * e2y, py = dz * e2x - dx * e2z, pz = dx * e2y - dy * e2x;
        double det = e1x * px + e1y * py + e1z * pz;
        if (Math.abs(det) < 1.0e-14) {
            return -1;
        }
        double inv = 1.0 / det;
        double sx = ox - ax, sy = oy - ay, sz = oz - az;
        double u = (sx * px + sy * py + sz * pz) * inv;
        if (u < -SEAM || u > 1 + SEAM) {
            return -1;
        }
        double qx = sy * e1z - sz * e1y, qy = sz * e1x - sx * e1z, qz = sx * e1y - sy * e1x;
        double v = (dx * qx + dy * qy + dz * qz) * inv;
        if (v < -SEAM || u + v > 1 + SEAM) {
            return -1;
        }
        return (e2x * qx + e2y * qy + e2z * qz) * inv;
    }

    private int ix(double v) {
        return Math.min(nx - 1, Math.max(0, (int) Math.floor((v - minX) / cell)));
    }

    private int iy(double v) {
        return Math.min(ny - 1, Math.max(0, (int) Math.floor((v - minY) / cell)));
    }

    private int iz(double v) {
        return Math.min(nz - 1, Math.max(0, (int) Math.floor((v - minZ) / cell)));
    }
}
