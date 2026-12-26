package com.en001.bulwark.shape;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class ShipFixtures {
    public record Ship(String name, int[] x, int[] y, int[] z, int n) {
    }

    private ShipFixtures() {
    }

    private static final class Cells {
        final Set<Long> set = new LinkedHashSet<>();

        void add(int x, int y, int z) {
            set.add(((long) (x + 4096) << 26) | ((long) (y + 4096) << 13) | (z + 4096));
        }

        void box(int x0, int y0, int z0, int x1, int y1, int z1) {
            for (int x = x0; x < x1; x++) {
                for (int y = y0; y < y1; y++) {
                    for (int z = z0; z < z1; z++) {
                        add(x, y, z);
                    }
                }
            }
        }

        Ship ship(String name) {
            int n = set.size();
            int[] xs = new int[n], ys = new int[n], zs = new int[n];
            int i = 0;
            for (long k : set) {
                xs[i] = (int) (k >> 26) - 4096;
                ys[i] = (int) ((k >> 13) & 8191) - 4096;
                zs[i] = (int) (k & 8191) - 4096;
                i++;
            }
            return new Ship(name, xs, ys, zs, n);
        }
    }

    public static Ship smallPlane() {
        Cells c = new Cells();
        c.box(0, 0, 0, 10, 2, 2);
        c.box(3, 1, -5, 6, 2, 7);
        c.box(8, 2, 0, 10, 4, 1);
        c.box(8, 1, -2, 10, 2, 4);
        return c.ship("small_plane");
    }

    public static Ship mediumPlane() {
        Cells c = new Cells();
        for (int x = 0; x <= 40; x++) {
            double r = x < 8 ? 1.0 + 1.5 * x / 8.0 : x > 30 ? 2.5 - 1.3 * (x - 30) / 10.0 : 2.5;
            int ri = (int) Math.ceil(r);
            for (int y = -ri; y <= ri; y++) {
                for (int z = -ri; z <= ri; z++) {
                    if (y * y + z * z <= r * r) {
                        c.add(x, y, z);
                    }
                }
            }
        }
        for (int z = -16; z <= 16; z++) {
            int lead = 12 + (int) Math.round(Math.abs(z) * 0.3);
            int chord = 8 - (int) Math.round(Math.abs(z) * 0.25);
            for (int x = lead; x < lead + Math.max(2, chord); x++) {
                c.add(x, -1, z);
            }
        }
        for (int z = -6; z <= 6; z++) {
            int lead = 34 + Math.abs(z) / 2;
            for (int x = lead; x < 39; x++) {
                c.add(x, 0, z);
            }
        }
        for (int y = 1; y <= 7; y++) {
            for (int x = 33 + y / 2; x < 40; x++) {
                c.add(x, y, 0);
            }
        }
        for (int side : new int[]{-7, 7}) {
            for (int x = 10; x < 18; x++) {
                for (int y = -3; y <= -2; y++) {
                    for (int z = side - 1; z <= side; z++) {
                        c.add(x, y, z);
                    }
                }
            }
        }
        c.box(6, 2, -1, 12, 4, 2);
        return c.ship("medium_plane");
    }

    private static double halfWidth(int x) {
        double u = (x - 40) / 40.0;
        return 7.0 * Math.sqrt(Math.max(0, 1 - u * u));
    }

    public static Ship largeShip() {
        Cells c = new Cells();
        for (int x = 0; x < 64; x++) {
            double hw = halfWidth(x);
            for (int y = 0; y <= 8; y++) {
                double w = hw * Math.sqrt(Math.max(0.05, y / 8.0));
                int wi = (int) Math.floor(w);
                for (int z = -wi; z <= wi; z++) {
                    c.add(x, y, z);
                }
            }
        }
        c.box(40, 9, -4, 58, 15, 5);
        c.box(44, 15, -3, 52, 18, 4);
        for (int mx : new int[]{20, 32}) {
            c.box(mx, 9, 0, mx + 1, 25, 1);
            c.box(mx, 20, -5, mx + 1, 21, 6);
        }
        for (int x = 4; x < 62; x += 2) {
            int e = (int) Math.floor(halfWidth(x));
            c.add(x, 9, e);
            c.add(x, 9, -e);
        }
        for (int gx : new int[]{14, 20, 26, 32, 38, 44}) {
            int e = (int) Math.floor(halfWidth(gx) * Math.sqrt(6 / 8.0));
            for (int k = 1; k <= 2; k++) {
                c.add(gx, 6, e + k);
                c.add(gx, 6, -e - k);
            }
        }
        return c.ship("large_ship");
    }

    public static Ship detailedShip(long seed) {
        Ship base = largeShip();
        Cells c = new Cells();
        for (int i = 0; i < base.n(); i++) {
            c.add(base.x()[i], base.y()[i], base.z()[i]);
        }
        Set<Long> solid = new java.util.HashSet<>(c.set);
        Random rnd = new Random(seed);
        List<int[]> adds = new ArrayList<>();
        int[][] dirs = {{0, 1, 0}, {0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}};
        for (int i = 0; i < base.n(); i++) {
            int x = base.x()[i], y = base.y()[i], z = base.z()[i];
            for (int[] d : dirs) {
                long k = ((long) (x + d[0] + 4096) << 26) | ((long) (y + d[1] + 4096) << 13) | (z + d[2] + 4096);
                if (solid.contains(k)) {
                    continue;
                }
                double p = d[1] == 1 ? 0.08 : 0.04;
                if (rnd.nextDouble() < p) {
                    adds.add(new int[]{x + d[0], y + d[1], z + d[2]});
                }
            }
        }
        for (int[] a : adds) {
            c.add(a[0], a[1], a[2]);
        }
        return c.ship("detailed_ship");
    }

    public static Ship cabin(int width, int height) {
        Cells c = new Cells();
        int x0 = 3 - (width - 1) / 2;
        for (int x = 0; x < 7; x++) {
            for (int y = 0; y < 5; y++) {
                for (int z = 0; z < 7; z++) {
                    boolean wall = x == 0 || x == 6 || y == 0 || y == 4 || z == 0 || z == 6;
                    boolean opening = z == 0 && x >= x0 && x < x0 + width && y >= 1 && y < 1 + height;
                    if (wall && !opening) {
                        c.add(x, y, z);
                    }
                }
            }
        }
        return c.ship("cabin_" + width + "x" + height);
    }

    public static List<Ship> all() {
        return List.of(smallPlane(), mediumPlane(), largeShip(), detailedShip(7));
    }

    public static HullSkinMesher.Mesh glued(Ship s, double offset, int maxTris) {
        return HullSkinMesher.blockFaces(HullSkinMesher.Solid.of(s.x(), s.y(), s.z(), s.n()), offset, maxTris);
    }

    public static HullSkinMesher.Mesh glued(Ship s, double offset, int maxTris, int seal) {
        return HullSkinMesher.blockFaces(HullSkinMesher.Solid.of(s.x(), s.y(), s.z(), s.n(), seal), offset, maxTris);
    }

    public static int exposedFaces(Ship s) {
        return HullSkinMesher.Solid.of(s.x(), s.y(), s.z(), s.n()).exposedFaces();
    }
}
