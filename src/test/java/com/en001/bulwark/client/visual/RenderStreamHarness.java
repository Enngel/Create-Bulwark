package com.en001.bulwark.client.visual;

import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.FieldEventPayload;
import com.en001.bulwark.shape.ShipFixtures;
import com.en001.bulwark.visual.VisualDefs;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

class RenderStreamHarness {
    @BeforeAll
    static void load() throws IOException {
        FieldVisualTest.load();
    }

    static final class Raster implements FieldRenderer.Output {
        private final MessageDigest sha;
        private final float[][] quad = new float[4][];
        private int n;
        private boolean additive;
        private String pass = "";
        private final List<byte[]> inPass = new ArrayList<>();
        long triangles, vertices;

        Raster() {
            try {
                sha = MessageDigest.getInstance("SHA-256");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public float begin(VisualDefs.LayerDef layer, boolean add) {
            endPass();
            additive = add;
            pass = layer.id() + "|" + layer.type() + "|" + add;
            return FieldPreview.Recorder.tex(layer).aspect();
        }

        private void endPass() {
            if (n != 0) {
                throw new AssertionError("pass " + pass + " ended with a partial quad (" + n + " vertices)");
            }
            if (inPass.isEmpty()) {
                return;
            }
            if (additive) {
                inPass.sort(Arrays::compare);
            }
            sha.update(pass.getBytes(StandardCharsets.UTF_8));
            inPass.forEach(sha::update);
            inPass.clear();
        }

        @Override
        public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
            vertices++;
            quad[n++] = new float[]{x, y, z, r, g, b, a, u, v, nx, ny, nz};
            if (n == 4) {
                n = 0;
                triangle(quad[0], quad[1], quad[2]);
                triangle(quad[2], quad[3], quad[0]);
            }
        }

        private static boolean samePoint(float[] a, float[] b) {
            return a[0] == b[0] && a[1] == b[1] && a[2] == b[2];
        }

        private boolean dark(float[] p) {
            return additive ? p[3] == 0 && p[4] == 0 && p[5] == 0 : p[6] == 0;
        }

        private void triangle(float[] a, float[] b, float[] c) {
            if (samePoint(a, b) || samePoint(b, c) || samePoint(a, c) || dark(a) && dark(b) && dark(c)) {
                return;
            }
            float[][] t = {a, b, c};
            int first = 0;
            for (int i = 1; i < 3; i++) {
                if (Arrays.compare(t[i], t[first]) < 0) {
                    first = i;
                }
            }
            java.nio.ByteBuffer out = java.nio.ByteBuffer.allocate(3 * 12 * 4);
            for (int k = 0; k < 3; k++) {
                for (float f : t[(first + k) % 3]) {
                    out.putInt(Float.floatToIntBits(f == 0f ? 0f : f));
                }
            }
            inPass.add(out.array());
            triangles++;
        }

        String digest() {
            endPass();
            return HexFormat.of().formatHex(sha.digest()).substring(0, 24);
        }
    }

    static FieldPreview.Sim seeded(FieldPreview.Sim s) {
        try {
            Field f = FieldState.class.getDeclaredField("rnd");
            f.setAccessible(true);
            ((Random) f.get(s.st)).setSeed(12345);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return s;
    }

    private static FieldPreview.Sim sim(String type, String style) {
        FieldPreview.Sim s = new FieldPreview.Sim(FieldVisualTest.looks, FieldVisualTest.types);
        seeded(s);
        s.typeId = type;
        s.style = style;
        s.state = CoreState.ONLINE;
        s.applyShape(0);
        FieldPreview.settle(s, 40);
        return s;
    }

    private static double[][] cameras(FieldPreview.Sim s) {
        FieldRenderer.FieldMesh m = s.st.mesh;
        double[] c = {m.cx, m.cy, m.cz};
        return new double[][]{FieldPreview.orbit(c, 46, 38, 18), FieldPreview.orbit(c, m.radius + 2, 120, 8),
                {m.cx + 0.3, m.cy + 0.4, m.cz - 0.2}, FieldPreview.orbit(c, 150, 210, 40)};
    }

    private static void draw(Map<String, String> out, String name, FieldPreview.Sim s, double[] eye, double now, long[] totals) {
        s.world.cam = eye;
        s.world.now = now;
        s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
        s.st.animate(s.world, s.status, s.look, now, s.settings);
        s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
        Raster r = new Raster();
        FieldRenderer.drawField(s.st, s.look, s.identity, s.status, now, s.settings, false, true, r);
        String d = r.digest();
        totals[0] += r.triangles;
        totals[1] += r.vertices;
        out.put(name, d + " tris=" + r.triangles);
    }

    private static void hits(FieldPreview.Sim s, double now) {
        String[] kinds = {"create_bulwark:kinetic", "create_bulwark:energy", "create_bulwark:explosive", "create_bulwark:thermal"};
        double[][] dirs = {{1, 0.4, 0.2}, {-0.5, 0.7, 0.6}, {0.1, 0.9, -1}, {-1, 0.2, -0.3}};
        for (int i = 0; i < kinds.length; i++) {
            double[][] p = s.surface(dirs[i][0], dirs[i][1], dirs[i][2]);
            s.event(FieldEventPayload.HIT, kinds[i], 20 + i * 90, p[0], p[1], i == 1, now + i);
        }
    }

    private static void scenarios(Map<String, String> out, long[] totals) {
        List<String> types = new ArrayList<>(FieldVisualTest.types.keySet());
        types.sort(null);
        types.add("");
        for (String type : types) {
            for (boolean shaders : new boolean[]{false, true}) {
                FieldStage.forceShaders(shaders);
                FieldPreview.Sim s = sim(type, "");
                String id = (type.isEmpty() ? "base_dome" : type) + (shaders ? " shaders" : "");
                double[][] cams = cameras(s);
                for (int c = 0; c < cams.length; c++) {
                    draw(out, id + " idle cam" + c, s, cams[c], 100 + c, totals);
                }
                hits(s, 200);
                for (int c = 0; c < 3; c++) {
                    draw(out, id + " hit cam" + c, s, cams[c], 206 + c * 3, totals);
                }
            }
        }
        FieldStage.forceShaders(false);
        List<String> styles = new ArrayList<>();
        for (var k : FieldVisualTest.looks.styles.keySet()) {
            styles.add(k.toString());
        }
        styles.sort(null);
        for (String style : styles) {
            FieldPreview.Sim s = sim("create_bulwark:dome", style);
            double[][] cams = cameras(s);
            draw(out, style + " cam0", s, cams[0], 101, totals);
            draw(out, style + " cam1", s, cams[1], 137, totals);
            draw(out, style + " cam2", s, cams[2], 173, totals);
            hits(s, 300);
            draw(out, style + " hit", s, cams[1], 307, totals);
        }
        Consumer<String> special = type -> {
            FieldPreview.Sim s = sim(type, "");
            double[][] cams = cameras(s);
            s.sectorDown = 0b000101;
            s.sectorFill = new byte[]{0, 90, 40, 100, 70, 100};
            s.rebuildStatus();
            draw(out, type + " sectors cam0", s, cams[0], 120, totals);
            draw(out, type + " sectors cam2", s, cams[2], 121, totals);
            s.sectorDown = 0;
            s.sectorFill = new byte[0];
            s.state = CoreState.STRAINED;
            s.integrity = 0.3;
            s.temperature = 130;
            s.band = 2;
            s.rebuildStatus();
            for (int i = 0; i < 4; i++) {
                draw(out, type + " strained " + i, s, cams[i % 3], 140 + i * 7, totals);
            }
            s.st.startReveal(300);
            draw(out, type + " reveal early", s, cams[0], 302, totals);
            draw(out, type + " reveal mid", s, cams[1], 308, totals);
            s.state = CoreState.LOCKOUT;
            s.rebuildStatus();
            for (int i = 0; i < 3; i++) {
                draw(out, type + " collapse " + i, s, cams[i], 400 + i * 6, totals);
            }
        };
        for (String type : new String[]{"create_bulwark:dome", "create_bulwark:bubble", "create_bulwark:bastion_wall",
                "create_bulwark:mirror_shell", "create_bulwark:layered_shell"}) {
            special.accept(type);
        }
        FieldPreview.Sim morph = sim("create_bulwark:dome", "");
        morph.typeId = "create_bulwark:lance";
        morph.applyShape(500);
        draw(out, "ghost type change a", morph, cameras(morph)[0], 503, totals);
        draw(out, "ghost type change b", morph, cameras(morph)[1], 509, totals);
        FieldPreview.Sim layer = sim("create_bulwark:layered_shell", "");
        layer.outerSpent = true;
        layer.applyShape(600);
        draw(out, "ghost layer lost", layer, cameras(layer)[0], 605, totals);
        for (ShipFixtures.Ship ship : ShipFixtures.all()) {
            FieldPreview.Sim s = seeded(HullSkinRenderBenchTest.hullSim(ship));
            double[][] cams = HullSkinRenderBenchTest.cameras(s);
            for (boolean shaders : new boolean[]{false, true}) {
                FieldStage.forceShaders(shaders);
                for (int c = 0; c < cams.length; c++) {
                    draw(out, "hull " + ship.name() + (shaders ? " shaders" : "") + " " + c, s, cams[c], 700 + c, totals);
                }
            }
            FieldStage.forceShaders(false);
            hits(s, 800);
            draw(out, "hull " + ship.name() + " hit", s, cams[2], 807, totals);
        }
        FieldStage.forceShaders(null);
    }

    @Test
    void theSamePictureAsRecorded() throws IOException {
        String dir = System.getenv("BULWARK_GOLDEN");
        Assumptions.assumeTrue(dir != null && !dir.isBlank(), "set BULWARK_GOLDEN to record or compare");
        Map<String, String> now = new LinkedHashMap<>();
        long[] totals = new long[2];
        scenarios(now, totals);
        StringBuilder sb = new StringBuilder();
        now.forEach((k, v) -> sb.append(k).append(" = ").append(v).append('\n'));
        Path golden = Path.of(dir, "golden.txt");
        Files.createDirectories(golden.getParent());
        System.out.println("[render-stream] scenarios=" + now.size() + " visibleTriangles=" + totals[0] + " verticesWritten=" + totals[1]);
        Files.writeString(Path.of(dir, "totals.txt"), now.size() + " " + totals[0] + " " + totals[1] + "\n");
        if (!Files.exists(golden)) {
            Files.writeString(golden, sb.toString());
            return;
        }
        Files.writeString(Path.of(dir, "current.txt"), sb.toString());
        List<String> before = Files.readAllLines(golden);
        List<String> after = sb.toString().lines().toList();
        List<String> diff = new ArrayList<>();
        for (int i = 0; i < Math.max(before.size(), after.size()); i++) {
            String a = i < before.size() ? before.get(i) : "<none>", b = i < after.size() ? after.get(i) : "<none>";
            if (!a.equals(b)) {
                diff.add("was " + a + "\n    is  " + b);
            }
        }
        if (!diff.isEmpty()) {
            throw new AssertionError(diff.size() + " of " + before.size() + " scenarios differ:\n"
                    + String.join("\n", diff.subList(0, Math.min(8, diff.size()))));
        }
    }
}
