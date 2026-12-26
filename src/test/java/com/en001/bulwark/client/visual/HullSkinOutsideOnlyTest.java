package com.en001.bulwark.client.visual;

import com.en001.bulwark.shape.HullSkinMesher;
import com.en001.bulwark.shape.ShipFixtures;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullSkinOutsideOnlyTest {
    private static final FieldSettings BOTH_SIDES = new FieldSettings(false, 1.0, 1.0, 48, 128, false, 12, 240, true, 1.0,
            1.5, true, 384, false);
    private static final double[] IN_ROOM = {3.5, 2.5, 3.5}, OUTSIDE = {3.5, 2.5, -10};

    @BeforeAll
    static void load() throws IOException {
        FieldVisualTest.load();
    }

    private static FieldPreview.Sim sim(HullSkinMesher.Mesh mesh) {
        FieldPreview.Sim s = FieldVisualTest.sim(FieldPreview.NS + ":hull_skin", "");
        s.st.mesh.setShape(HullSkinRenderBenchTest.clientMesh(mesh, 99), null, s.status.weakZone(), true, true);
        return s;
    }

    private static int triangles(FieldPreview.Sim s, double[] eye, FieldSettings set) {
        s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
        s.world.cam = eye;
        HullSkinRenderBenchTest.Counter out = new HullSkinRenderBenchTest.Counter();
        s.st.animate(s.world, s.status, s.look, 2000, set);
        FieldRenderer.drawField(s.st, s.look, s.identity, s.status, 2000, set, false, true, out);
        return (int) (out.vertices / 4);
    }

    private static int depthPoints(FieldPreview.Sim s, double[] eye, boolean bothSides) {
        int[] points = {0};
        FieldDepth.emit(s.st.mesh, s.st, bothSides, true, eye[0], eye[1], eye[2], (x, y, z, corner) -> points[0]++);
        return points[0];
    }

    @Test
    void everyGluedSkinIsKnownToFaceOut() {
        for (ShipFixtures.Ship ship : ShipFixtures.all()) {
            FieldPreview.Sim s = sim(ShipFixtures.glued(ship, 0.004, 8192));
            assertTrue(s.st.mesh.flatHull, ship.name());
            assertEquals(1, s.st.mesh.outwardSign, ship.name());
        }
    }

    @Test
    void aSkinWoundInwardIsRecognisedAndStillShowsItsOuterSide() {
        HullSkinMesher.Mesh out = ShipFixtures.glued(ShipFixtures.cabin(1, 2), 0.004, 8192, 1);
        double[] t = out.tris().clone();
        for (int i = 0; i < out.triangles(); i++) {
            for (int k = 0; k < 3; k++) {
                double b = t[i * 9 + 3 + k];
                t[i * 9 + 3 + k] = t[i * 9 + 6 + k];
                t[i * 9 + 6 + k] = b;
            }
        }
        FieldPreview.Sim s = sim(new HullSkinMesher.Mesh(t, out.triangles(), out.area(), out.bounds(), out.step(), out.offset()));
        assertEquals(-1, s.st.mesh.outwardSign);
        assertEquals(0, triangles(s, IN_ROOM, FieldSettings.DEFAULTS), "inside: nothing");
        assertTrue(triangles(s, OUTSIDE, FieldSettings.DEFAULTS) > 0, "outside: the skin");
    }

    @Test
    void theCrewInsideASealedCabinSeesNoSkinAndOutsideStillDoes() {
        FieldPreview.Sim s = sim(ShipFixtures.glued(ShipFixtures.cabin(1, 2), 0.004, 8192, 1));
        assertEquals(0, triangles(s, IN_ROOM, FieldSettings.DEFAULTS), "inside the cabin");
        assertEquals(0, depthPoints(s, IN_ROOM, false), "nor its depth (water and particles behind it stay visible)");
        assertEquals(0, depthPoints(s, IN_ROOM, true), "nor the film depth");
        assertTrue(triangles(s, IN_ROOM, BOTH_SIDES) > 0, "with the option off the inner side is drawn as before");

        int outside = triangles(s, OUTSIDE, FieldSettings.DEFAULTS);
        int outsideBoth = triangles(s, OUTSIDE, BOTH_SIDES);
        assertTrue(outside > 0, "the skin shows from outside");
        assertTrue(outside < outsideBoth, "without the far walls' inner side: " + outside + " < " + outsideBoth);
    }

    @Test
    void distanceShadingUsesExactlyTheCornersOfVisibleFacesAndHandlesCameraChanges() {
        FieldPreview.Sim s = sim(ShipFixtures.glued(ShipFixtures.cabin(1, 2), 0.004, 8192, 1));
        FieldState st = s.st;
        MeshTopology topo = st.mesh.topology;
        for (double[] eye : new double[][]{{30, 25, -80}, IN_ROOM, {-25, -30, 80}}) {
            triangles(s, eye, FieldSettings.DEFAULTS);
            assertTrue(st.cullsLayer(0), "the inner faces are skipped even with no frustum");
            boolean[] used = new boolean[st.mesh.count * 3];
            for (int t = 0; t < st.mesh.count; t++) {
                boolean front = st.mesh.facesCamera(t, eye[0], eye[1], eye[2]);
                assertEquals(!front, st.hidden(t));
                if (front) {
                    for (int v = 3 * t; v < 3 * t + 3; v++) {
                        used[topo.rep[v]] = true;
                    }
                }
            }
            int seen = 0;
            float[] limited = st.rimPower(3.125, true);
            for (int v = 0; v < used.length; v++) {
                if (used[v]) {
                    assertEquals(v, st.visibleRepresentatives[seen++]);
                    assertEquals((float) FieldMath.pow(st.fres[v], 3.125), limited[v]);
                }
            }
            assertEquals(seen, st.visibleRepresentativeCount);
            assertTrue(seen < topo.uniqueCount);
            float[] complete = st.rimPower(3.125, false);
            for (int v = 0; v < used.length; v++) {
                assertEquals((float) FieldMath.pow(st.fres[v], 3.125), complete[v]);
            }
        }
        triangles(s, OUTSIDE, BOTH_SIDES);
        assertFalse(st.cullsLayer(0), "the previous hull mask must expire");
    }

    @Test
    void withoutSealingTheRoomBehindAnOpenDoorIsStillCoated() {
        FieldPreview.Sim s = sim(ShipFixtures.glued(ShipFixtures.cabin(1, 2), 0.004, 8192, 0));
        assertTrue(triangles(s, IN_ROOM, FieldSettings.DEFAULTS) > 0, "the room is outside air: its walls face the crew");
    }

    @Test
    void groundFieldsAndRoundHullsAreNotAffected() {
        FieldPreview.Sim round = FieldVisualTest.sim(FieldPreview.NS + ":hull_skin", "");
        round.st.mesh.setShape(FieldPreview.hullLike(8, 77), null, round.status.weakZone(), true, true);
        FieldRenderer.FieldMesh m = round.st.mesh;
        double[] centre = {m.cx, m.cy, m.cz};
        assertEquals(triangles(round, centre, BOTH_SIDES), triangles(round, centre, FieldSettings.DEFAULTS),
                "not a block hull: both sides as before");
        FieldPreview.Sim dome = FieldVisualTest.sim(FieldPreview.NS + ":dome", "");
        FieldRenderer.FieldMesh d = dome.st.mesh;
        double[] in = {d.cx, d.cy + 1, d.cz};
        assertEquals(triangles(dome, in, BOTH_SIDES), triangles(dome, in, FieldSettings.DEFAULTS), "a dome from inside");
    }
}
