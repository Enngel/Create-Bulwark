package com.en001.bulwark.shape;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShapeFitTest {
    private static final double[][] FACINGS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    @Test
    void onlyAnExactNonemptyMeasureCanBuildABlockSkin() {
        Measure estimate = Measure.box(0, 0, 0, 8, 8, 8);
        Measure exact = blocks(List.of(new int[]{0, 0, 0}, new int[]{7, 7, 7}));

        assertFalse(estimate.hasExactBlocks());
        assertFalse(blocks(List.of()).hasExactBlocks());
        assertTrue(exact.hasExactBlocks());
        assertNotEquals(estimate.fingerprint(), exact.fingerprint());
    }

    static List<Measure> ships() {
        List<Measure> out = new ArrayList<>();
        out.add(blocks(boat(40, 7, 9, -12, -2, -4)));
        out.add(blocks(boat(9, 5, 61, -3, 0, -50)));
        out.add(blocks(tower(5, 30, 5, 0, -3, 0)));
        out.add(blocks(lShape()));
        Random rnd = new Random(7);
        for (int s = 0; s < 6; s++) {
            List<int[]> b = new ArrayList<>();
            int n = 50 + rnd.nextInt(600);
            int ex = 3 + rnd.nextInt(40), ey = 2 + rnd.nextInt(20), ez = 3 + rnd.nextInt(40);
            int ox = -rnd.nextInt(ex + 1), oy = -rnd.nextInt(ey + 1), oz = -rnd.nextInt(ez + 1);
            for (int i = 0; i < n; i++) {
                b.add(new int[]{ox + rnd.nextInt(ex), oy + rnd.nextInt(ey), oz + rnd.nextInt(ez)});
            }
            out.add(blocks(b));
        }
        out.add(blocks(List.of(new int[]{0, 0, 0})));
        return out;
    }

    @Test
    void closedShapesCoverEveryBlockOfEveryShip() {
        for (Measure m : ships()) {
            for (ShapeKind k : new ShapeKind[]{ShapeKind.SPHERE, ShapeKind.DOME, ShapeKind.CAPSULE, ShapeKind.ROUNDED_BOX, ShapeKind.BAND}) {
                for (double pad : new double[]{0.25, 1.0, 3.0}) {
                    ShapeSpec s = ShapeFit.ship(k, m, pad, FACINGS[0], Math.PI / 3);
                    assertEquals(1.0, m.coverage(s), 0.0, k + " pad " + pad + " leaves " + java.util.Arrays.deepToString(m.uncovered(s, 5)));
                }
            }
        }
    }

    @Test
    void wallsShadowTheWholeShipFromEveryDirection() {
        for (Measure m : ships()) {
            for (double[] f : FACINGS) {
                ShapeSpec s = ShapeFit.ship(ShapeKind.WALL, m, 1.0, f, 0);
                assertEquals(1.0, m.coverage(s), 0.0, "wall facing " + java.util.Arrays.toString(f));
            }
        }
    }

    @Test
    void capIsAFullSphereAtHalfAngle180AndPartialBelow() {
        Measure m = ships().get(0);
        assertEquals(1.0, m.coverage(ShapeFit.ship(ShapeKind.CAP, m, 1.0, FACINGS[0], Math.PI)), 0.0);
        double front = m.coverage(ShapeFit.ship(ShapeKind.CAP, m, 1.0, FACINGS[0], Math.PI / 3));
        assertTrue(front > 0.0 && front < 1.0, "a 60 degree lance protects only the front: " + front);
    }

    @Test
    void lanceConeIsAPointedFrontAheadOfTheBowAndOpenBehind() {
        double angle = Math.toRadians(35);
        for (Measure m : ships().subList(0, 4)) {
            ShapeSpec s = ShapeFit.ship(ShapeKind.CONE, m, 1.0, FACINGS[4], angle);
            double cov = m.coverage(s);
            assertTrue(cov < 1.0, "the lance protects the front only: " + cov);
            assertTrue(s.contains(s.cx(), s.cy(), s.cz() + 1.0), "protects the axis ahead of the ship's centre");
            double bow = -Double.MAX_VALUE;
            for (int i = 0; i < m.count(); i++) {
                bow = Math.max(bow, m.z(i) + 1);
            }
            assertTrue(s.cz() + s.dz() * s.ax() > bow, "the tip is ahead of the bow");
            assertTrue(s.angle() <= angle + 1e-9, "never blunter than its data angle");
        }
        ShapeSpec g = ShapeFit.ground(ShapeKind.CONE, 12, FACINGS[4], angle, 0.6);
        assertTrue(g.contains(0.5, 0.5, 3.0), "protects just ahead of the generator, toward the lens");
        assertTrue(!g.contains(0.5, 0.5, -3.0), "open behind the generator");
        ShapeSpec cap = ShapeFit.ground(ShapeKind.CAP, 12, FACINGS[2], Math.toRadians(70), 0.6);
        assertTrue(cap.contains(0.5, 11, 0.5) && !g.contains(0.5, 11, 0.5), "umbrella covers overhead, the lance does not");
    }

    @Test
    void layeredInnerShellStillCoversTheShip() {
        for (Measure m : ships()) {
            ShapeSpec inner = ShapeFit.ship(ShapeKind.SPHERE, m, 1.0, FACINGS[0], 0);
            double outerR = inner.ax() + 2.0;
            ShapeSpec layered = ShapeSpec.sphere(inner.cx(), inner.cy(), inner.cz(), outerR).withInner(inner.ax() / outerR);
            assertEquals(1.0, m.coverage(layered.scaled(layered.inner())), 1e-12);
        }
    }

    @Test
    void groundShapesSitOnTheGenerator() {
        for (ShapeKind k : new ShapeKind[]{ShapeKind.SPHERE, ShapeKind.DOME, ShapeKind.CAPSULE, ShapeKind.ROUNDED_BOX, ShapeKind.BAND}) {
            ShapeSpec s = ShapeFit.ground(k, 12, FACINGS[4], Math.PI / 3, 0.6);
            assertTrue(k == ShapeKind.DOME ? s.contains(0.5, 0.75, 0.5) : s.containsBlock(0, 0, 0), k + " must protect its own generator");
        }
        ShapeSpec wall = ShapeFit.ground(ShapeKind.WALL, 12, FACINGS[4], 0, 0.6);
        assertTrue(wall.contains(0.5, 1, 0.5), "the generator stands behind its wall");
        assertTrue(wall.cz() > 0.5, "the wall stands in front, along the lens facing");
    }

    @Test
    void hullSkinSizeControlsClearanceAroundTheShip() {
        assertEquals(0.25, ShapeServer.hullDistance(4, 0, 0.5), 1e-9);
        assertEquals(0.5, ShapeServer.hullDistance(4, 0, 1.0), 1e-9);
        assertEquals(1.5, ShapeServer.hullDistance(4, 0, 3.0), 1e-9);
        assertEquals(0.5, ShapeServer.hullDistance(100, 0, 1.0), 1e-9);
        assertEquals(0.25, ShapeServer.hullDistance(0, 0, 0.5), 1e-9);
    }

    @Test
    void meshesAreWatertightOutwardOnTheSurfaceAndWithinBudget() {
        List<ShapeSpec> specs = List.of(
                ShapeSpec.sphere(0.5, 0.5, 0.5, 9),
                ShapeSpec.capsule(1, 2, 3, new double[]{0, 0, 1}, 12, 5),
                ShapeSpec.capsule(1, 2, 3, new double[]{1, 0, 0}, 4, 7),
                ShapeSpec.roundedBox(0, 3, 0, 10, 4, 7, 2),
                ShapeSpec.roundedBox(0, 3, 0, 10, 4, 7, 0));
        for (ShapeSpec s : specs) {
            for (int budget : new int[]{900, 6000}) {
                ShapeMesh m = ShapeMesher.mesh(s, budget, 0.25);
                assertTrue(m.count() > 50 && m.count() <= budget, s.kind() + " count " + m.count());
                assertEquals(0, openEdges(m), s.kind() + " must be closed (budget " + budget + ")");
                assertSurfaceAndOutward(s, m);
                assertEquals(s.area(), m.area(), s.area() * 0.08, s.kind() + " area");
            }
        }
    }

    @Test
    void openShapesHaveOnlyTheirBoundaryOpenAndPointOutward() {
        List<ShapeSpec> specs = List.of(
                ShapeSpec.dome(0.5, 0.5, 0.5, 14),
                ShapeSpec.cap(0, 0, 0, 10, new double[]{0, 0, 1}, Math.PI / 3),
                ShapeSpec.cap(0, 0, 0, 10, new double[]{0, 1, 0}, Math.toRadians(70)),
                ShapeSpec.band(0, 4, 0, 11, 4),
                ShapeSpec.wall(0, 4, 6, new double[]{0, 0, 1}, 10, 5),
                ShapeSpec.cone(0.5, 0.5, 0.5, new double[]{0, 0, 1}, 14, 8),
                ShapeSpec.cone(2, 3, 1, new double[]{1, 0, 0}, 9, 9));
        for (ShapeSpec s : specs) {
            ShapeMesh m = ShapeMesher.mesh(s, 3000, 0.25);
            assertTrue(m.count() > 20 && m.count() <= 3000, s.kind() + " count " + m.count());
            assertTrue(openEdges(m) > 0, s.kind() + " is an open shell");
            assertSurfaceAndOutward(s, m);
            assertEquals(s.area(), m.area(), s.area() * 0.08, s.kind() + " area");
        }
    }

    @Test
    void layeredMeshHasTwoShells() {
        ShapeSpec s = ShapeSpec.sphere(0, 0, 0, 10).withInner(0.8);
        ShapeMesh m = ShapeMesher.mesh(s, 4000, 0.25);
        int inner = 0;
        for (int v = 0; v < m.count() * 3; v++) {
            double r = Math.sqrt(m.px()[v] * m.px()[v] + m.py()[v] * m.py()[v] + m.pz()[v] * m.pz()[v]);
            if (Math.abs(r - 8) < 0.05) {
                inner++;
            } else {
                assertEquals(10, r, 0.05);
            }
        }
        assertTrue(inner > 0);
    }

    private static void assertSurfaceAndOutward(ShapeSpec s, ShapeMesh m) {
        for (int t = 0; t < m.count(); t++) {
            double gx = 0, gy = 0, gz = 0;
            for (int k = 0; k < 3; k++) {
                int v = t * 3 + k;
                gx += m.px()[v] / 3;
                gy += m.py()[v] / 3;
                gz += m.pz()[v] / 3;
            }
            double nx = m.nx()[t], ny = m.ny()[t], nz = m.nz()[t];
            if (s.kind().closed()) {
                assertTrue(!s.contains(gx + nx * 0.3, gy + ny * 0.3, gz + nz * 0.3), s.kind() + " normal points outward at triangle " + t);
            } else if (s.kind() == ShapeKind.WALL) {
                assertTrue(nx * s.dx() + ny * s.dy() + nz * s.dz() > 0.99, "wall faces its normal");
            } else {
                double cx = gx - s.cx(), cy = gy - s.cy(), cz = gz - s.cz();
                double radial = s.kind() == ShapeKind.BAND ? cx * nx + cz * nz : cx * nx + cy * ny + cz * nz;
                assertTrue(radial > 0, s.kind() + " normal points away from the centre");
            }
            for (int k = 0; k < 3; k++) {
                int v = t * 3 + k;
                double vx = m.vnx()[v], vy = m.vny()[v], vz = m.vnz()[v];
                assertEquals(1.0, Math.sqrt(vx * vx + vy * vy + vz * vz), 1e-3, "unit vertex normal");
                assertTrue(vx * nx + vy * ny + vz * nz > 0.0, s.kind() + " vertex normal agrees with the face");
                assertTrue(surfaceError(s, m.px()[v], m.py()[v], m.pz()[v]) < 2e-3, s.kind() + " vertex lies on the surface");
            }
        }
    }

    static double surfaceError(ShapeSpec s, double x, double y, double z) {
        double px = x - s.cx(), py = y - s.cy(), pz = z - s.cz();
        double l = Math.sqrt(px * px + py * py + pz * pz);
        switch (s.kind()) {
            case SPHERE:
                return Math.abs(l - s.ax());
            case DOME:
                return Math.abs(l - s.ax()) + Math.max(0, -py);
            case CAP: {
                double a = l < 1e-9 ? 0 : Math.acos(Math.max(-1, Math.min(1, (px * s.dx() + py * s.dy() + pz * s.dz()) / l)));
                return Math.abs(l - s.ax()) + Math.max(0, a - s.angle()) * s.ax();
            }
            case CAPSULE: {
                double t = Math.max(-s.len(), Math.min(s.len(), px * s.dx() + py * s.dy() + pz * s.dz()));
                double qx = px - s.dx() * t, qy = py - s.dy() * t, qz = pz - s.dz() * t;
                return Math.abs(Math.sqrt(qx * qx + qy * qy + qz * qz) - s.r());
            }
            case ROUNDED_BOX: {
                double qx = Math.abs(px) - (s.ax() - s.r()), qy = Math.abs(py) - (s.ay() - s.r()), qz = Math.abs(pz) - (s.az() - s.r());
                double ox = Math.max(qx, 0), oy = Math.max(qy, 0), oz = Math.max(qz, 0);
                double sd = Math.sqrt(ox * ox + oy * oy + oz * oz) + Math.min(Math.max(qx, Math.max(qy, qz)), 0) - s.r();
                return Math.abs(sd);
            }
            case BAND:
                return Math.abs(Math.sqrt(px * px + pz * pz) - s.ax()) + Math.max(0, Math.abs(py) - s.ay());
            case CONE: {
                double t = px * s.dx() + py * s.dy() + pz * s.dz();
                double rho = Math.sqrt(Math.max(0, l * l - t * t));
                double want = s.r() * (1 - t / s.ax());
                return Math.abs(rho - want) * Math.cos(s.angle()) + Math.max(0, -t) + Math.max(0, t - s.ax());
            }
            case WALL: {
                double[] f = s.wallFrame();
                double u = px * f[0] + py * f[1] + pz * f[2], v = px * f[3] + py * f[4] + pz * f[5];
                return Math.abs(px * s.dx() + py * s.dy() + pz * s.dz()) + Math.max(0, Math.abs(u) - s.ax()) + Math.max(0, Math.abs(v) - s.ay());
            }
            default:
                return 0;
        }
    }

    private static int openEdges(ShapeMesh m) {
        Map<Long, Integer> ids = new HashMap<>();
        int[] id = new int[m.count() * 3];
        for (int v = 0; v < id.length; v++) {
            long key = (Math.round(m.px()[v] * 1024.0) * 73856093L) ^ (Math.round(m.py()[v] * 1024.0) * 19349663L)
                    ^ (Math.round(m.pz()[v] * 1024.0) * 83492791L);
            id[v] = ids.computeIfAbsent(key, k -> ids.size());
        }
        Map<Long, Integer> edges = new HashMap<>();
        for (int t = 0; t < m.count(); t++) {
            for (int k = 0; k < 3; k++) {
                int a = id[t * 3 + k], b = id[t * 3 + (k + 1) % 3];
                long e = ((long) Math.min(a, b) << 32) | Math.max(a, b);
                edges.merge(e, 1, Integer::sum);
            }
        }
        int open = 0;
        for (int c : edges.values()) {
            if (c == 1) {
                open++;
            }
        }
        return open;
    }

    private static List<int[]> boat(int lx, int ly, int lz, int ox, int oy, int oz) {
        List<int[]> b = new ArrayList<>();
        for (int x = 0; x < lx; x++) {
            for (int y = 0; y < ly; y++) {
                for (int z = 0; z < lz; z++) {
                    double taper = 1.0 - 0.5 * (1.0 - (double) y / ly) - 0.4 * Math.max(0, (double) x / lx - 0.7);
                    if (Math.abs(z - lz / 2.0) <= lz / 2.0 * taper) {
                        b.add(new int[]{ox + x, oy + y, oz + z});
                    }
                }
            }
        }
        return b;
    }

    private static List<int[]> tower(int lx, int ly, int lz, int ox, int oy, int oz) {
        List<int[]> b = new ArrayList<>();
        for (int x = 0; x < lx; x++) {
            for (int y = 0; y < ly; y++) {
                for (int z = 0; z < lz; z++) {
                    if (x == 0 || z == 0 || x == lx - 1 || z == lz - 1) {
                        b.add(new int[]{ox + x, oy + y, oz + z});
                    }
                }
            }
        }
        return b;
    }

    private static List<int[]> lShape() {
        List<int[]> b = new ArrayList<>();
        for (int x = -20; x < 20; x++) {
            b.add(new int[]{x, 0, 0});
        }
        for (int z = 1; z < 25; z++) {
            b.add(new int[]{19, 0, z});
        }
        b.add(new int[]{-20, 9, 0});
        return b;
    }

    static Measure blocks(List<int[]> list) {
        int n = list.size();
        int[] xs = new int[n], ys = new int[n], zs = new int[n];
        for (int i = 0; i < n; i++) {
            xs[i] = list.get(i)[0];
            ys[i] = list.get(i)[1];
            zs[i] = list.get(i)[2];
        }
        return new Measure(xs, ys, zs, n, false);
    }
}
