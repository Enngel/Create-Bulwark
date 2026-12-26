package com.en001.bulwark.client.visual;

import com.en001.bulwark.shape.ShipFixtures;
import com.en001.bulwark.network.FieldEventPayload;
import com.en001.bulwark.visual.VisualDefs;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

class RenderCostBench {
    @BeforeAll
    static void load() throws IOException {
        FieldVisualTest.load();
    }

    static final class BufferOutput implements FieldRenderer.Output {
        private final PoseStack.Pose pose;
        private final org.joml.Vector3f position = new org.joml.Vector3f(), normal = new org.joml.Vector3f();
        org.joml.Matrix4f camera;
        private final ByteBufferBuilder memory = new ByteBufferBuilder(1 << 23);
        private BufferBuilder builder;
        long vertices;

        BufferOutput() {
            PoseStack ps = new PoseStack();
            ps.translate(-3.5, -1.25, -12.0);
            ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(31));
            pose = ps.last();
        }

        private void flush() {
            if (builder != null) {
                MeshData mesh = builder.build();
                if (mesh != null) {
                    mesh.close();
                }
                memory.discard();
                builder = null;
            }
        }

        @Override
        public float begin(VisualDefs.LayerDef layer, boolean additive) {
            flush();
            builder = new BufferBuilder(memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            return FieldPreview.Recorder.tex(layer).aspect();
        }

        @Override
        public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
            vertices++;
            FieldVertices.write(builder, pose, position, normal, x, y, z, r, g, b, a, u, v, nx, ny, nz);
        }

        @Override
        public org.joml.Matrix4f localToClip() {
            return camera;
        }

        void end() {
            flush();
        }
    }

    static void writeChained(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, int r, int g, int b, int a, float u, float v,
                      float nx, float ny, float nz) {
        vc.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
    }

    private record Case(String name, FieldPreview.Sim sim, double[] eye) {
    }

    private static List<Case> cases() {
        List<Case> out = new ArrayList<>();
        ShipFixtures.Ship ship = ShipFixtures.all().stream()
                .max(java.util.Comparator.comparingInt(s -> ShipFixtures.glued(s, 0.01, 8192).triangles())).orElseThrow();
        String[] views = HullSkinRenderBenchTest.CAMERA_NAMES;
        for (int c = 0; c < 4; c++) {
            FieldPreview.Sim s = HullSkinRenderBenchTest.hullSim(ship);
            out.add(new Case("ship hull skin, " + views[c], s, HullSkinRenderBenchTest.cameras(s)[c]));
        }
        for (String type : new String[]{"create_bulwark:dome", "create_bulwark:bubble", "create_bulwark:mirror_shell", "create_bulwark:layered_shell"}) {
            for (String view : new String[]{"46 blocks", "beside", "inside"}) {
                FieldPreview.Sim s = FieldVisualTest.sim(type, "");
                FieldRenderer.FieldMesh m = s.st.mesh;
                double[] c = {m.cx, m.cy, m.cz};
                double[] eye = view.equals("46 blocks") ? FieldPreview.orbit(c, 46, 38, 18)
                        : view.equals("beside") ? FieldPreview.orbit(c, m.radius + 2, 38, 8) : new double[]{m.cx + 0.3, m.cy + 0.4, m.cz};
                out.add(new Case(type.substring(type.indexOf(':') + 1) + ", " + view, s, eye));
            }
        }
        return out;
    }

    private static org.joml.Matrix4f camera(Case c) {
        FieldRenderer.FieldMesh m = c.sim.st.mesh;
        float ex = (float) c.eye[0], ey = (float) c.eye[1], ez = (float) c.eye[2];
        boolean inside = c.name.endsWith("inside") || c.name.endsWith("on_board");
        float tx = inside ? ex + 1 : (float) m.cx, ty = inside ? ey : (float) m.cy, tz = inside ? ez : (float) m.cz;
        return new org.joml.Matrix4f().perspective((float) Math.toRadians(70), 16f / 9f, 0.05f, 1000f)
                .lookAt(ex, ey, ez, tx, ty, tz, 0, 1, 0);
    }

    @Test
    void report() throws IOException {
        String file = System.getenv("BULWARK_BENCH");
        Assumptions.assumeTrue(file != null && !file.isBlank(), "set BULWARK_BENCH to measure");
        List<Case> cases = cases();
        boolean culling = "true".equals(System.getenv("BULWARK_BENCH_CULL"));
        double[] ms = new double[cases.size()];
        long[] quads = new long[cases.size()];
        BufferOutput out = new BufferOutput();
        java.util.Arrays.fill(ms, Double.MAX_VALUE);
        for (int round = 0; round < 6; round++) {
            for (int k = 0; k < cases.size(); k++) {
                Case c = cases.get(k);
                c.sim.world.cam = c.eye;
                out.camera = culling ? camera(c) : null;
                int frames = 150;
                out.vertices = 0;
                long t0 = System.nanoTime();
                for (int i = 0; i < frames; i++) {
                    double now = 3000 + round * 200 + i;
                    c.sim.st.cam.set((float) c.eye[0], (float) c.eye[1], (float) c.eye[2]);
                    c.sim.st.animate(c.sim.world, c.sim.status, c.sim.look, now, FieldSettings.DEFAULTS);
                    c.sim.st.cam.set((float) c.eye[0], (float) c.eye[1], (float) c.eye[2]);
                    FieldRenderer.drawField(c.sim.st, c.sim.look, c.sim.identity, c.sim.status, now, FieldSettings.DEFAULTS, false, true, out);
                    out.end();
                }
                if (round > 0) {
                    ms[k] = Math.min(ms[k], (System.nanoTime() - t0) / 1e6 / frames);
                }
                quads[k] = out.vertices / 4 / frames;
            }
        }
        StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "%-34s %9s %9s%n", "case", "ms/frame", "quads"));
        double total = 0;
        long totalQuads = 0;
        for (int k = 0; k < cases.size(); k++) {
            sb.append(String.format(Locale.ROOT, "%-34s %9.3f %9d%n", cases.get(k).name, ms[k], quads[k]));
            total += ms[k];
            totalQuads += quads[k];
        }
        sb.append(String.format(Locale.ROOT, "%-34s %9.3f %9d%n", "TOTAL", total, totalQuads));
        Files.writeString(Path.of(file), sb.toString());
        System.out.print(sb);
        impactBudget(out, Path.of(file + ".impacts"));
    }

    private static void impactBudget(BufferOutput out, Path report) throws IOException {
        FieldState field = new FieldState();
        field.cam.set(0, 0, 8);
        for (int i = 0; i < ImpactTraces.LIMIT; i++) {
            field.impacts.add(FieldEventPayload.REFLECT, new Vec3(0, i, 0), new Vec3(1, 0, 0),
                    100, 4, 0xFFE6AD, FieldSettings.DEFAULTS);
        }
        out.vertices = 0;
        int frames = 100;
        long[] samples = new long[100];
        for (int round = -30; round < samples.length; round++) {
            long start = System.nanoTime();
            for (int i = 0; i < frames; i++) {
                field.impacts.draw(field, out, 100 + i * 0.09, 1, FieldSettings.DEFAULTS, false);
                out.end();
            }
            if (round >= 0) {
                samples[round] = (System.nanoTime() - start) / frames;
            }
        }
        java.util.Arrays.sort(samples);
        long quads = out.vertices / (4L * frames * (30 + samples.length));
        String text = String.format(Locale.ROOT,
                "%d active returns, %d quads/frame, 100 batches of %d frames, CPU median %d ns/frame, p95 %d ns/frame%n",
                ImpactTraces.LIMIT, quads, frames, samples[49], samples[94]);
        Files.writeString(report, text);
        System.out.print(text);
    }
}
