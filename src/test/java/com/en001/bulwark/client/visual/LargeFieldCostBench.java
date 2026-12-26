package com.en001.bulwark.client.visual;

import com.en001.bulwark.core.CoreState;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

class LargeFieldCostBench {
    private static final double[] RADII = {32, 64, 128, 256};
    private static final double[] DISTANCES = {-12, 3, 24, 60, 120, 200, 300, 370};

    @BeforeAll
    static void load() throws IOException {
        FieldVisualTest.load();
    }

    @Test
    void report() throws IOException {
        String file = System.getenv("BULWARK_LARGE_BENCH");
        Assumptions.assumeTrue(file != null && !file.isBlank(), "set BULWARK_LARGE_BENCH to measure");
        StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "%-8s %6s %9s %9s %8s %6s%n", "type", "radius", "distance", "ms/frame", "quads", "tris"));
        RenderCostBench.BufferOutput out = new RenderCostBench.BufferOutput();
        for (String type : new String[]{"dome", "bubble"}) {
            for (double radius : RADII) {
                FieldPreview.Sim s = new FieldPreview.Sim(FieldVisualTest.looks, FieldVisualTest.types);
                s.typeId = "create_bulwark:" + type;
                s.radius = radius;
                s.state = CoreState.ONLINE;
                s.applyShape(0);
                FieldPreview.settle(s, 40);
                for (double distance : DISTANCES) {
                    double[] c = {0.5, type.equals("dome") ? 2 : 0.5, 0.5};
                    double[] eye = {c[0] + radius + distance, c[1] + 1, c[2]};
                    s.world.cam = eye;
                    float side = distance < 0 ? 1 : -1;
                    out.camera = new Matrix4f().perspective((float) Math.toRadians(70), 16f / 9f, 0.05f, 2000f)
                            .lookAt((float) eye[0], (float) eye[1], (float) eye[2], (float) eye[0] + side, (float) eye[1] + 0.1f, (float) eye[2], 0, 1, 0);
                    double best = Double.MAX_VALUE;
                    long quads = 0;
                    for (int round = 0; round < 5; round++) {
                        int frames = 60;
                        out.vertices = 0;
                        long t0 = System.nanoTime();
                        for (int i = 0; i < frames; i++) {
                            double now = 3000 + round * 100 + i;
                            s.st.animate(s.world, s.status, s.look, now, FieldSettings.DEFAULTS);
                            s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
                            FieldRenderer.drawField(s.st, s.look, s.identity, s.status, now, FieldSettings.DEFAULTS, false, true, out);
                            out.end();
                        }
                        if (round > 0) {
                            best = Math.min(best, (System.nanoTime() - t0) / 1e6 / frames);
                        }
                        quads = out.vertices / 4 / frames;
                    }
                    sb.append(String.format(Locale.ROOT, "%-8s %6.0f %9.0f %9.3f %8d %6d%n", type, radius, distance, best, quads, s.st.mesh.count));
                }
            }
        }
        Files.writeString(Path.of(file), sb.toString());
        System.out.print(sb);
    }
}
