package com.en001.bulwark.client.visual;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.compat.vista.VistaCompat;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.shape.ShapeSpec;
import com.en001.bulwark.visibility.Barrier;
import com.en001.bulwark.visibility.VisibilityRange;
import com.en001.bulwark.visual.Colors;
import com.en001.bulwark.visual.Expr;
import com.en001.bulwark.visual.VisualDefs;
import com.en001.bulwark.visual.VisualDefs.LayerDef;
import com.en001.bulwark.visual.LayerType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class FieldRenderer {
    private static final Map<BulwarkGeneratorBlockEntity, FieldState> STATES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final VisualDefs.Ramp INTEGRITY = new VisualDefs.Ramp(new float[]{1f, 0.5f, 0.25f, 0f},
            new int[]{0x5FD3FF, 0xF2C14E, 0xFF7A2F, 0xFF2D2D});
    private static final VisualDefs.Ramp INTEGRITY_CB = new VisualDefs.Ramp(new float[]{1f, 0.5f, 0f},
            new int[]{0x4A90FF, 0xC9C9C9, 0xFFD23F});
    private static final VisualDefs.Ramp TEMPERATURE = new VisualDefs.Ramp(new float[]{0f, 1f}, new int[]{0xFFFFFF, 0xFF8A2B});
    static final double FOCAL_PX = 770;
    static boolean legacy;

    public interface Output {
        float begin(LayerDef layer, boolean additive);

        void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz);

        default void depth(FieldMesh m, FieldState st, double now, int mode) {
        }

        default Matrix4f localToClip() {
            return null;
        }

        default boolean joinTriangles() {
            return true;
        }
    }

    private FieldRenderer() {
    }

    public static FieldState state(BulwarkGeneratorBlockEntity be) {
        return STATES.computeIfAbsent(be, k -> DistantFields.adoptState(k.getBlockPos(), k.bulwark$generatorClass()));
    }

    public static void remove(BulwarkGeneratorBlockEntity be) {
        FieldState st = STATES.remove(be);
        if (st != null && st.world instanceof LevelFieldWorld w && w.belongsTo(be)) {
            st.world = FieldWorld.NONE;
        }
    }

    public static void clear() {
        STATES.clear();
        FieldStage.clear();
    }

    static FieldState existingState(BulwarkGeneratorBlockEntity be) {
        return STATES.get(be);
    }

    public static boolean withinRange(BulwarkGeneratorBlockEntity be, Vec3 camera) {
        CoreStatusPayload status = ClientCoreCache.get(be.getBlockPos());
        if (!ClientCoreCache.matchesGenerator(status, be.bulwark$generatorClass())) {
            return false;
        }
        Vec3 local = camera.subtract(be.getBlockPos().getX(), be.getBlockPos().getY(), be.getBlockPos().getZ());
        double limit = BulwarkClientConfig.d(BulwarkClientConfig.DISTANT_RANGE, 384);
        ShapeSpec shape = ShapeClient.shape(status);
        if (shape != null) {
            return shape.surfaceDistance(local.x, local.y, local.z) < VisibilityRange.of(shape.reach(), limit);
        }
        FieldState st = STATES.get(be);
        if (st == null || st.mesh.count == 0) {
            return local.length() < limit;
        }
        double centre = st.mesh.sourceDistance(local.x, local.y, local.z);
        double surface = st.mesh.surfaceDistance(local.x, local.y, local.z, centre);
        return st.mesh.layerDistance(local.x, local.y, local.z, centre, surface) < VisibilityRange.of(st.mesh.reach(), limit);
    }

    public static boolean render(BulwarkGeneratorBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers, boolean active) {
        if (IrisCompat.renderingShadowPass()) {
            return active && ClientCoreCache.governs(be.getBlockPos());
        }
        long started = RenderStats.enabled() ? System.nanoTime() : 0L;
        try {
            return renderField(be, partialTick, ps, buffers, active);
        } finally {
            if (started != 0L) {
                RenderStats.frame(System.nanoTime() - started);
            }
        }
    }

    private static boolean renderField(BulwarkGeneratorBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers, boolean active) {
        if (!BulwarkClientConfig.b(BulwarkClientConfig.CUSTOM_RENDERER, true) || be.getLevel() == null) {
            return false;
        }
        CoreStatusPayload status = ClientCoreCache.get(be.getBlockPos());
        if (!ClientCoreCache.matchesGenerator(status, be.bulwark$generatorClass())) {
            return false;
        }
        FieldState st = state(be);
        DistantFields.drawnByGenerator(be.getBlockPos(), be.bulwark$generatorClass(), st);
        if (!(st.world instanceof LevelFieldWorld w && w.belongsTo(be))) {
            st.world = new LevelFieldWorld(be);
        }
        VisualRegistry.Resolved look = VisualRegistry.INSTANCE.resolve(status.style());
        VisualDefs.IdentityDef identity = VisualRegistry.INSTANCE.identity(status.shapeInUse());
        double now = be.getLevel().getGameTime() + partialTick;
        FieldSettings set = FieldSettings.current();
        if (active) {
            st.beforeMeshUpdate(status, identity, now);
            st.mesh.update(be.getBlockPos(), status);
        }
        st.animate(st.world, status, look, now, set);
        if ((!st.visible(active) || st.mesh.count == 0) && st.ghost == null) {
            return active;
        }
        PoseStack.Pose pose = ps.last();
        Matrix4f inv = st.inv.set(pose.pose()).invert();
        inv.transformPosition(st.cam.set(0, 0, 0));
        boolean feed = VistaCompat.inFeed();
        if (VistaCompat.depth() > 3) {
            return true;
        }
        if (FieldStage.late() && !feed) {
            FieldStage.queue(pose, (p, b) -> drawField(st, look, identity, status, now, set, false, active, new GameOutput(p, b)));
            return true;
        }
        drawField(st, look, identity, status, now, set, feed, active, new GameOutput(pose, buffers));
        return true;
    }

    static void renderDistant(FieldState st, CoreStatusPayload status, net.minecraft.core.BlockPos pos, net.minecraft.world.level.Level level,
                              double now, PoseStack.Pose pose, MultiBufferSource buffers, boolean active) {
        if (!(st.world instanceof LevelFieldWorld w && w.belongsTo(null))) {
            st.world = new LevelFieldWorld(level, pos);
        }
        VisualRegistry.Resolved look = VisualRegistry.INSTANCE.resolve(status.style());
        VisualDefs.IdentityDef identity = VisualRegistry.INSTANCE.identity(status.shapeInUse());
        FieldSettings set = FieldSettings.current();
        if (active) {
            st.beforeMeshUpdate(status, identity, now);
            st.mesh.update(pos, status);
        }
        st.animate(st.world, status, look, now, set);
        if ((!st.visible(active) || st.mesh.count == 0) && st.ghost == null) {
            return;
        }
        st.inv.set(pose.pose()).invert().transformPosition(st.cam.set(0, 0, 0));
        drawField(st, look, identity, status, now, set, VistaCompat.inFeed(), active, new GameOutput(pose, buffers));
    }

    private static final class GameOutput implements Output {
        private final PoseStack.Pose pose;
        private final MultiBufferSource buffers;
        private VertexConsumer vc;
        private final Vector3f position = new Vector3f(), normal = new Vector3f();

        GameOutput(PoseStack.Pose pose, MultiBufferSource buffers) {
            this.pose = pose;
            this.buffers = buffers;
        }

        @Override
        public float begin(LayerDef layer, boolean additive) {
            ProceduralTextures.Tex tex = ProceduralTextures.get(layer);
            RenderType rt = additive ? GlowType.of(tex.id()) : RenderType.entityTranslucentEmissive(tex.id());
            vc = buffers.getBuffer(rt);
            return tex.aspect();
        }

        @Override
        public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
            FieldVertices.write(vc, pose, position, normal, x, y, z, r, g, b, a, u, v, nx, ny, nz);
        }

        @Override
        public boolean joinTriangles() {
            return BulwarkClientConfig.b(BulwarkClientConfig.JOIN_TRIANGLES, true);
        }

        @Override
        public Matrix4f localToClip() {
            if (!BulwarkClientConfig.b(BulwarkClientConfig.CULL_OFF_SCREEN, true)) {
                return null;
            }
            return new Matrix4f(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix()).mul(pose.pose());
        }

        @Override
        public void depth(FieldMesh m, FieldState st, double now, int mode) {
            boolean film = mode == FieldStage.DEPTH_FILM;
            VertexConsumer d = buffers.getBuffer(film ? RenderType.entityTranslucent(ProceduralTextures.get(BASE).id()) : RenderType.waterMask());
            Vector3f eye = new Matrix4f(pose.pose()).invert().transformPosition(new Vector3f());
            FieldDepth.emit(m, st, film, joinTriangles(), eye.x, eye.y, eye.z, (x, y, z, v) -> {
                if (film) {
                    FieldVertices.write(d, pose, position, normal, x, y, z, 255, 255, 255, 26, 0.5f, 0.5f, m.vnx[v], m.vny[v], m.vnz[v]);
                } else {
                    pose.pose().transformPosition(x, y, z, position);
                    d.addVertex(position.x, position.y, position.z);
                }
            });
        }
    }

    private static final int[] QUAD_FRONT = {0, 1, 2, 3}, QUAD_BACK = {0, 3, 2, 1};
    private static final int[][] QUAD_BOTH_SIDES = {QUAD_FRONT, QUAD_BACK};

    public static void drawField(FieldState st, VisualRegistry.Resolved look, VisualDefs.IdentityDef identity,
                                 CoreStatusPayload status, double now, FieldSettings set, boolean feed, boolean active, Output out) {
        FieldMesh m = st.mesh;
        Vector3f cam = st.cam;
        double lodNear = set.lodNear();
        double lodFar = set.lodFar();
        if (feed) {
            lodNear *= 0.5;
            lodFar *= 0.5;
        }
        if (st.ghost != null) {
            drawGhost(st, look, status, now, out);
        }
        if (!st.visible(active) || m.count == 0) {
            return;
        }
        double dist = m.sourceDistance(cam.x, cam.y, cam.z);
        double surfaceDistance = m.surfaceDistance(cam.x, cam.y, cam.z, dist);
        double layerDistance = m.layerDistance(cam.x, cam.y, cam.z, dist, surfaceDistance);
        double rangeFade = VisibilityRange.fade(layerDistance, VisibilityRange.of(m.reach(), set.distantRange()));
        if (rangeFade <= 0.002) {
            return;
        }
        m.updateLod(surfaceDistance, lodNear, st.shattering(), set.lowGeometry());

        double[] vars = st.vars;
        double maxI = Math.max(1, status.maxIntegrity());
        vars[Expr.var("integrity")] = status.integrity();
        vars[Expr.var("integrity_pct")] = status.has(CoreStatusPayload.FLAG_POOL) ? status.integrity() / maxI : 1.0;
        vars[Expr.var("temperature")] = status.temperature();
        vars[Expr.var("resonance")] = status.resonance();
        vars[Expr.var("time")] = now / 20.0;
        vars[Expr.var("distance")] = dist;
        vars[Expr.var("power")] = status.power();
        vars[Expr.var("perk")] = status.perk().ordinal();
        double perkLevel = st.perkLevel(status.classInfo().perkCharge(), now);
        vars[Expr.var("perk_level")] = perkLevel;
        st.powerGlow = FieldMath.powerGlow(status.power());
        st.additiveGain = FieldStage.shadersActive() ? Math.max(0, set.shaderGlow()) : 1.0;

        st.prepareVertices(cam, now, look.pattern());
        st.prepareSectors(status);
        st.prepareWear(vars[Expr.var("integrity_pct")], now, set.reducedFlashing());
        st.prepareSurface(st.shattering() ? null : out.localToClip(), now, set.hullOutsideOnly());
        st.inside = !m.flatHull && m.contains(cam.x, cam.y, cam.z);
        FieldState.Frame f = st.frame;
        double shown = status.perk() == com.en001.bulwark.shape.PerkAbility.SILENT && !st.shattering() ? 1 - 0.96 * perkLevel : 1;
        double opacity = f.opacity * status.opacityMul() * set.opacity() * rangeFade * (m.flatHull ? 0.8 : 1.0) * shown;
        double speedMul = status.speedMul();
        double scaleMul = Math.max(0.05, status.scaleMul());
        double styleMul = identity == null ? 1 : identity.styleOpacity();

        if (st.sectorStyles && !st.shattering()) {
            int done = 0;
            for (int s = 0; s < com.en001.bulwark.core.SectorModel.COUNT; s++) {
                if ((done & (1 << s)) != 0) {
                    continue;
                }
                String id = status.sectorStyle(s);
                int mask = 0;
                for (int k = s; k < com.en001.bulwark.core.SectorModel.COUNT; k++) {
                    if (status.sectorStyle(k).equals(id)) {
                        mask |= 1 << k;
                    }
                }
                done |= mask;
                VisualRegistry.Resolved l = id.isEmpty() ? look : VisualRegistry.INSTANCE.resolve(id);
                st.drawMask = mask;
                drawStyle(st, l, identity, status, vars, out, opacity, styleMul, speedMul, scaleMul, set, now, layerDistance, lodNear, lodFar);
            }
            st.drawMask = 0x3F;
        } else {
            drawStyle(st, look, identity, status, vars, out, opacity, styleMul, speedMul, scaleMul, set, now, layerDistance, lodNear, lodFar);
        }
        if (identity != null && !st.shattering()) {
            for (LayerDef layer : identity.layers()) {
                if (layer.visibleWhen() != null && layer.visibleWhen().eval(vars) == 0) {
                    continue;
                }
                double detail = layer.param("far", 1) <= 0 ? fadeOut(lodFar, layerDistance) : 1;
                if (detail > 0) {
                    drawLayer(st, layer, -2, look, identity, status, vars, out, opacity * detail, speedMul, 1.0, set, now);
                }
            }
            if (identity.edge() != null) {
                drawEdges(st, identity, look, status, vars, out, opacity, set, now);
            }
        }
        if (!st.shattering() && layerDistance < lodFar && (!set.lowGeometry() || (!m.flatHull && surfaceDistance < lodNear))) {
            double signatureFade = 1.0 - smooth(lodFar * 0.8, lodFar, layerDistance);
            drawLayer(st, bulwarkSignature(), -3, look, identity, status, vars, out,
                    opacity * 0.14 * signatureFade, speedMul, 1.0, set, now);
        }
        st.marks(now, (x, y, z, radius, color, mark) -> drawMark(st, x, y, z, radius, color, mark, opacity, out));
        if (!feed && !st.shattering()) {
            if (active && !st.impacts.empty()) {
                boolean still = !FieldSettings.forcedActive() && BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_MOTION, false);
                st.impacts.draw(st, out, now, opacity, set, still);
            }
            drawApproach(st, look, status, out, opacity, now);
        }
        int depthMode = FieldStage.depthMode();
        if (depthMode != FieldStage.DEPTH_NONE && !st.shattering() && opacity > 0.05) {
            out.depth(m, st, now, depthMode);
        }
    }

    private static final LayerDef APPROACH = new LayerDef("hex_lattice", "approach", new VisualDefs.ColorSpec(0xFFFFFF, "style"),
            Expr.constant(1), 1f, true, 0, 0, 0, 0, 1, null, null, Map.of());
    private static final double APPROACH_CELL = 2.5;

    private static void drawApproach(FieldState st, VisualRegistry.Resolved look, CoreStatusPayload status, Output out, double opacity, double now) {
        FieldMesh m = st.mesh;
        if (!m.analytic || !Barrier.solid(status.passExtras()) || !FieldStage.approachHighlight()) {
            return;
        }
        Vector3f cam = st.cam;
        st.approach.follow(cam.x, cam.y, cam.z, now);
        if (!Barrier.stops(status.passExtras(), m.contains(cam.x, cam.y, cam.z), FieldStage.inVehicle())) {
            return;
        }
        double[] near = m.spec.closest(cam.x, cam.y, cam.z);
        if (near == null) {
            return;
        }
        double distance = m.spec.surfaceDistance(cam.x, cam.y, cam.z);
        double closing = st.approach.closing(near, distance);
        double strength = ApproachHighlight.strength(distance, closing) * opacity * ((status.passExtras() & Barrier.ALLIES_PASS) != 0 ? 0.5 : 1);
        if (strength <= 0.01) {
            return;
        }
        double[] aim = st.approach.aim(distance, closing);
        SurfacePatch patch = PATCH;
        if (!patch.place(m.spec, aim[0], aim[1], aim[2], ApproachHighlight.radius(distance))) {
            return;
        }
        int color = Colors.lerp(status.styleColor() >= 0 ? status.styleColor() : look.style().cardColor(), 0xFFFFFF, 0.35);
        float aspect = out.begin(APPROACH, true);
        patch.emit(cam.x, cam.y, cam.z, (p, share, u, v) -> {
            double a = strength * (1 - share * share) * st.openSector(patch.x[p], patch.y[p], patch.z[p]);
            out.vertex(patch.x[p], patch.y[p], patch.z[p], (int) (((color >> 16) & 255) * a), (int) (((color >> 8) & 255) * a), (int) ((color & 255) * a),
                    (int) (a * 255), (float) (u / APPROACH_CELL), (float) (v / (APPROACH_CELL * aspect)), patch.nx[p], patch.ny[p], patch.nz[p]);
        });
    }

    private static final SurfacePatch PATCH = new SurfacePatch(10, 28), MARK_PATCH = new SurfacePatch(8, 16);
    private static final double MARK_MIN_PX = 4;

    private static void drawMark(FieldState st, double x, double y, double z, double radius, int color, FieldState.Mark mark,
                                 double opacity, Output out) {
        Vector3f cam = st.cam;
        double dx = x - cam.x, dy = y - cam.y, dz = z - cam.z;
        double distance = Math.max(0.5, Math.sqrt(dx * dx + dy * dy + dz * dz));
        if (radius / distance * FOCAL_PX < MARK_MIN_PX || !MARK_PATCH.place(st.mesh.spec, x, y, z, radius)) {
            return;
        }
        SurfacePatch patch = MARK_PATCH;
        out.begin(EDGE, true);
        patch.emit(cam.x, cam.y, cam.z, (p, share, u, v) -> {
            double a = Math.min(1, mark.strength(share * radius)) * Math.min(1, opacity) * st.openSector(patch.x[p], patch.y[p], patch.z[p]);
            out.vertex(patch.x[p], patch.y[p], patch.z[p], (int) (((color >> 16) & 255) * a), (int) (((color >> 8) & 255) * a), (int) ((color & 255) * a),
                    (int) (a * 255), 0.5f, 0.5f, patch.nx[p], patch.ny[p], patch.nz[p]);
        });
    }

    private static void drawStyle(FieldState st, VisualRegistry.Resolved look, VisualDefs.IdentityDef identity, CoreStatusPayload status,
                                  double[] vars, Output out, double opacity, double styleMul, double speedMul, double scaleMul,
                                  FieldSettings set, double now, double dist, double lodNear, double lodFar) {
        VisualDefs.PatternDef pat = look.pattern();
        double baseOpacity = identity != null && identity.baseOpacity() >= 0 ? identity.baseOpacity() : pat.baseOpacity() * styleMul;
        baseOpacity *= FieldMath.powerFilm(status.power());
        if (st.inside && !st.shattering() && (identity == null || identity.baseOpacity() != 0)) {
            baseOpacity = Math.max(baseOpacity, 0.11);
        }
        boolean drawBase = opacity * baseOpacity > 0.002;
        st.secEdgeLayer = drawBase ? -1 : 0;
        if (drawBase) {
            drawLayer(st, BASE, -1, look, identity, status, vars, out, opacity * baseOpacity / 0.5, speedMul, scaleMul, set, now);
        }
        List<LayerDef> layers = pat.layers();
        for (int li = 0; li < layers.size(); li++) {
            LayerDef layer = layers.get(li);
            double detail = li == 0 ? 1 : fadeOut(lodFar, dist);
            detail = Math.min(detail, fadeOut(dropDistance(pat, layer, lodNear), dist));
            if (detail <= 0) {
                continue;
            }
            if (layer.visibleWhen() != null && layer.visibleWhen().eval(vars) == 0) {
                continue;
            }
            drawLayer(st, layer, li, look, identity, status, vars, out, opacity * styleMul * detail, speedMul, scaleMul, set, now);
        }
    }

    static void surfacePoint(FieldMesh m, FieldState st, int v, double scale, double noise, double now, double[] p) {
        double x = m.pivotX + (m.px[v] - m.pivotX) * scale;
        double y = m.pivotY + (m.py[v] - m.pivotY) * scale;
        double z = m.pivotZ + (m.pz[v] - m.pivotZ) * scale;
        double d = m.surfaceDisplacement(v, noise, now, st.displacement[v]) + st.dent[v];
        p[0] = x + m.vnx[v] * d;
        p[1] = y + m.vny[v] * d;
        p[2] = z + m.vnz[v] * d;
    }

    private static final LayerDef BASE = new LayerDef("fill", "base", new VisualDefs.ColorSpec(0xFFFFFF, "style"),
            Expr.constant(0.5), 0.6f, false, 0, 0, 0, 0, 1, null, null, Map.of());
    private static final LayerDef BULWARK_SIGNATURE = new LayerDef("circuit", "bulwark_signature",
            new VisualDefs.ColorSpec(0x58D6FF, null), Expr.constant(1.0), 1.0f, true,
            0.015f, 0.008f, 0.18f, 0.08f, 1.0f, null, null,
            Map.of("spacing", 0.19f, "width", 0.018f));
    static final LayerDef EDGE = new LayerDef("fill", "identity_edge", new VisualDefs.ColorSpec(0xFFFFFF, "style"),
            Expr.constant(1), 1f, true, 0, 0, 0, 0, 1, null, null, Map.of());

    static LayerDef bulwarkSignature() {
        return BULWARK_SIGNATURE;
    }

    private static double dropDistance(VisualDefs.PatternDef pat, LayerDef layer, double lodNear) {
        double at = Double.POSITIVE_INFINITY;
        for (VisualDefs.LodDef l : pat.lod()) {
            if (l.drop().contains(layer.type()) || l.drop().contains(layer.id())) {
                at = Math.min(at, l.distance());
            }
        }
        return Math.max(at, lodNear);
    }

    static double fadeOut(double limit, double distance) {
        return Double.isInfinite(limit) ? 1 : 1 - smooth(limit * 0.8, limit, distance);
    }

    private static double smooth(double e0, double e1, double x) {
        double t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
        return t * t * (3 - 2 * t);
    }

    private static void drawLayer(FieldState st, LayerDef layer, int index, VisualRegistry.Resolved look, VisualDefs.IdentityDef identity,
                                  CoreStatusPayload status, double[] vars, Output out, double opacity, double speedMul,
                                  double scaleMul, FieldSettings set, double now) {
        FieldMesh m = st.mesh;
        FieldState.Frame f = st.frame;
        boolean reduced = set.reducedFlashing();
        double t = now / 20.0;
        double layerOpacity = layer.opacity().eval(vars) * opacity * f.layerOpacity(index, layer.id());
        if (layer.pulseAmplitude() > 0 && !reduced) {
            layerOpacity *= 1 + layer.pulseAmplitude() * Math.sin(t * layer.pulseSpeed() * Math.PI * 2);
        }
        String type = layer.type();
        LayerType layerType = LayerType.byId(type);
        boolean hitOnly = layer.param("hit_only", 0f) > 0;
        if ((hitOnly || layerType.vertexEffect() == LayerType.VertexEffect.RIPPLE)
                && f.sweep >= 0.999 && !st.hasSurfaceReactions()) {
            return;
        }
        String family = TexturePixels.family(layer);
        boolean fine = TexturePixels.fine(family);
        if (st.inside && !legacy) {
            double io = layer.param("inside_opacity", -1f);
            layerOpacity *= io >= 0 ? io : index == -1 ? 1 : fine ? 0.35 : layerType.vertexEffect() == LayerType.VertexEffect.RIM ? 0.55 : 0.65;
        }
        if (layerOpacity <= 0.002) {
            return;
        }
        boolean additive = layer.additive();
        if (additive) {
            layerOpacity *= st.additiveGain;
        }
        int color = layerColor(layer.color(), look, status, vars, st, now, set);
        double bright = (0.55 + 0.45 * layer.emissive()) * f.emissive * st.flash(now) * look.style().exposure() * st.powerGlow;
        if (additive) {
            bright *= set.glow();
        }
        color = additive ? Colors.scaleEmission(color, bright) : Colors.scale(color, bright);

        float aspect = out.begin(layer, additive);
        double tile = Math.max(0.05, layer.param("cell_size", 1.0f) * layer.scale() * scaleMul * f.layerScale(index, layer.id()));
        double layerSpeed = speedMul * f.layerSpeed(index, layer.id());
        double su = layer.scrollU() * t * layerSpeed;
        double sv = layer.scrollV() * t * layerSpeed;
        double invTile = 1.0 / tile;
        double invTileV = 1.0 / (tile * aspect);
        boolean axialMap = layer.param("mapping", 0) == 1;
        double count = Math.max(1, Math.round(layer.param("count", 12)));

        double power = layer.param("power", type.equals("edge_glow") ? 6f : 2.5f);
        if (index >= -1 && identity != null && identity.rimSharpen() != 1f) {
            power *= identity.rimSharpen();
        }
        float[][] coords = m.coords.c;
        int scanCoord = (int) layer.param("coord", ShapeCoords.HEIGHT);
        float[] scanArr = coords[scanCoord];
        boolean scanWrap = scanCoord == ShapeCoords.AZIMUTH;
        double scanPos = 0, scanWidth = layer.param("width", 0.3f);
        if (type.equals("scanline")) {
            scanPos = (t * layer.param("speed", 1f) * layerSpeed + layer.param("offset", 0f)) % 1.0;
            if (scanPos < 0) {
                scanPos += 1;
            }
        }
        int maskCoord = (int) layer.param("mask", -1);
        float[] maskArr = maskCoord >= 0 ? coords[maskCoord] : null;
        double maskMin = layer.param("mask_min", 0f), maskMax = layer.param("mask_max", 1f);
        boolean maskInvert = layer.param("mask_invert", 0f) > 0;
        int bandCoord = (int) layer.param("band", -1);
        float[] bandArr = bandCoord >= 0 ? coords[bandCoord] : null;
        double bandCenter = layer.param("band_center", 0.5f), bandWidth = Math.max(0.005, layer.param("band_width", 0.1f));
        int onlyShell = (int) layer.param("shell", -1);
        float[] shellArr = coords[ShapeCoords.SHELL];
        double innerOpacity = identity == null ? 1 : identity.innerOpacity();
        double heat = Math.max(0, Math.min(1, (status.temperature() - 60) / 60));
        double insideFade = layer.param("inside_fade", 6f);
        double cellWorld = axialMap ? tile : tile * Math.min(1, aspect);
        boolean specular = layerType.vertexEffect() == LayerType.VertexEffect.SPECULAR;
        double inset = m.flatHull && !st.shattering() ? 0 : layer.param("inset", 0f);
        double bandAngle = t * 0.35 * layerSpeed;
        double bx = Math.cos(bandAngle), bz = Math.sin(bandAngle), by = 0.35;
        double bl = Math.sqrt(bx * bx + by * by + bz * bz);
        bx /= bl;
        by /= bl;
        bz /= bl;

        float[] va = st.vAlpha;
        int[] vcol = st.vColor;
        double sweep = f.sweep;
        float[] sweepArr = identity == null ? m.yn : coords[identity.revealCoord()];
        boolean sweepInvert = identity != null && identity.revealInvert();
        double scale = f.scale;
        double noise = f.noise;

        boolean shards = st.shattering();
        double camX = st.cam.x, camY = st.cam.y, camZ = st.cam.z;
        boolean scanDown = layer.param("down", 0f) > 0;
        float shine = layer.param("power", 24f);
        boolean cueLayer = index == st.secEdgeLayer;
        boolean cueTint = cueLayer || hitOnly || layerType.vertexEffect() == LayerType.VertexEffect.RIPPLE;
        boolean crackling = st.sectorsActive && cueLayer && !reduced;
        boolean perCorner = shards || crackling;
        boolean worn = st.wearPatches && !legacy && !perCorner;
        int emberColor = FieldWear.emberColor(set.colorblind());
        MeshTopology topo = m.topology;
        boolean join = !perCorner && out.joinTriangles();
        boolean cull = st.cullsLayer(inset);
        float[] rim = layerType.vertexEffect() == LayerType.VertexEffect.RIM ? st.rimPower(power, cull && !perCorner) : null;
        int[] vertices = cull ? st.visibleRepresentatives : topo.unique;
        int evaluations = cull ? st.visibleRepresentativeCount : topo.uniqueCount;
        if (perCorner) {
            evaluations = m.count * 3;
        }
        {
            for (int i = 0; i < evaluations; i++) {
                int v = perCorner ? i : vertices[i];
                double a = layerOpacity;
                switch (layerType.vertexEffect()) {
                    case RIM -> a *= rim[v];
                    case SCANLINE -> {
                        double y = scanDown ? 1 - scanArr[v] : scanArr[v];
                        double d = Math.abs(y - scanPos);
                        if (scanWrap) {
                            d = Math.min(d, 1 - d);
                        }
                        a *= Math.max(0, 1 - d / Math.max(0.01, scanWidth));
                    }
                    case RIPPLE -> a *= Math.min(1, st.rip[v]);
                    case HEAT -> a *= heat;
                    case SPECULAR -> a *= specular(m, v, camX, camY, camZ, bx, by, bz, shine);
                    case NONE -> {
                    }
                }
                if (maskArr != null) {
                    double w = smooth(maskMin, maskMax, maskArr[v]);
                    a *= maskInvert ? 1 - w : w;
                }
                if (bandArr != null) {
                    double bd = Math.abs(bandArr[v] - bandCenter) / bandWidth;
                    a *= bd >= 1 ? 0 : 1 - bd * bd * (3 - 2 * bd);
                }
                if (onlyShell >= 0 && (int) shellArr[v] != onlyShell) {
                    a = 0;
                } else if (shellArr[v] > 0.5f) {
                    a *= innerOpacity;
                }
                if (fine && !specular && !legacy) {
                    double px = cellWorld / Math.max(0.05, st.camDist[v]) * FOCAL_PX;
                    a *= smooth(3, 7, px);
                }
                if (st.inside && index != -1 && !legacy) {
                    a *= 0.3 + 0.7 * smooth(0.8, insideFade, st.camDist[v]);
                }
                if (hitOnly) {
                    a = layerOpacity * Math.min(1, st.rip[v] * 1.6) * (maskArr != null ? smooth(maskMin, maskMax, maskArr[v]) : 1);
                }
                double r = st.rip[v];
                int c = color;
                if (cueTint && r > 0.01) {
                    c = Colors.lerp(color, st.ripCol[v], Math.min(1, r));
                    if (cueLayer) {
                        a += r * 0.55 * Math.max(0.25, layerOpacity);
                    }
                }
                if (sweep < 0.999) {
                    double y = sweepInvert ? 1 - sweepArr[v] : sweepArr[v];
                    if (y > sweep) {
                        a = 0;
                    } else if (cueLayer && sweep - y < 0.04) {
                        a += 0.6;
                        c = 0xFFFFFF;
                    }
                }
                if (st.sectorStyles && st.drawMask != 0x3F && (st.drawMask & (1 << st.vSector[v])) == 0) {
                    a = 0;
                }
                if (st.sectorsActive) {
                    a *= st.secA[v];
                    if (cueLayer && a > 0.001 && st.secEdge[v] > 0.01f) {
                        double crackle = reduced ? 1 : 0.8 + 0.2 * Math.sin(t * 17 + v * 1.7);
                        a += 0.9 * st.secEdge[v] * crackle;
                        c = Colors.lerp(c, 0xFFF0C8, Math.min(1f, st.secEdge[v]));
                    }
                }
                if (worn && a > 0.001) {
                    a *= 1 - 0.85 * st.thin[v];
                    if (cueLayer) {
                        a += 0.5 * st.ember[v];
                        c = Colors.lerp(c, emberColor, Math.min(1f, st.ember[v]));
                    }
                }
                a = Math.min(1, a);
                va[v] = (float) a;
                vcol[v] = c;
            }
        }
        LayerWrite w = new LayerWrite(out, m, st, additive, shards, perCorner,
                cull, axialMap, count, su, sv, invTile, invTileV, now, inset);
        int emitted = 0;
        for (int tri = 0; tri < m.count; tri++) {
            if (join && topo.pairedWithNext(tri)) {
                boolean first = w.shows(tri), second = w.shows(tri + 1);
                if (first && second) {
                    boolean front = w.front(tri);
                    if (front == w.front(tri + 1)) {
                        int q = tri * 4;
                        for (int k : front ? QUAD_FRONT : QUAD_BACK) {
                            w.corner(topo.quad[q + k]);
                        }
                        emitted += 2;
                        tri++;
                        continue;
                    }
                }
                if (first) {
                    w.single(tri);
                    emitted++;
                }
                if (second) {
                    w.single(tri + 1);
                    emitted++;
                }
                tri++;
            } else if (w.shows(tri)) {
                w.single(tri);
                emitted++;
            }
        }
        RenderStats.triangles(emitted, additive);
    }

    private static final class LayerWrite {
        private final Output out;
        private final FieldMesh m;
        private final FieldState st;
        private final boolean additive, shards, perCorner, cull, axialMap;
        private final double count, su, sv, invTile, invTileV, now, inset, camX, camY, camZ;
        private final int[] rep;
        private final float[] va;

        LayerWrite(Output out, FieldMesh m, FieldState st, boolean additive, boolean shards, boolean perCorner, boolean cull,
                   boolean axialMap, double count, double su, double sv, double invTile, double invTileV, double now, double inset) {
            this.out = out;
            this.m = m;
            this.st = st;
            this.additive = additive;
            this.shards = shards;
            this.perCorner = perCorner;
            this.cull = cull;
            this.axialMap = axialMap;
            this.count = count;
            this.su = su;
            this.sv = sv;
            this.invTile = invTile;
            this.invTileV = invTileV;
            this.now = now;
            this.inset = inset;
            this.camX = st.cam.x;
            this.camY = st.cam.y;
            this.camZ = st.cam.z;
            this.rep = m.topology.rep;
            this.va = st.vAlpha;
        }

        private int at(int corner) {
            return perCorner ? corner : rep[corner];
        }

        boolean shows(int tri) {
            if (cull && st.culled(tri) || st.hidden(tri)) {
                return false;
            }
            int base = tri * 3;
            return (int) (va[at(base)] * 255) != 0 || (int) (va[at(base + 1)] * 255) != 0
                    || (int) (va[at(base + 2)] * 255) != 0;
        }

        boolean front(int tri) {
            return !additive || m.facesCamera(tri, camX, camY, camZ);
        }

        void single(int tri) {
            for (int k : front(tri) ? TriangleQuads.FRONT : TriangleQuads.BACK) {
                corner(at(tri * 3 + k));
            }
        }

        void corner(int v) {
            double uu, vv;
            if (axialMap) {
                uu = m.coords.au[v] * count + su;
                vv = m.coords.alen[v] * invTileV + sv;
            } else {
                uu = m.tu[v] * invTile + su;
                vv = m.tv[v] * invTileV + sv;
            }
            if (shards) {
                emitShard(out, m, st, v, st.frame.scale, st.frame.noise, now, uu, vv, additive);
            } else {
                int r = m.topology.rep[v];
                double move = st.surfD[r] - inset;
                emit(out, m, st, v, st.surfX[r] + m.vnx[v] * move, st.surfY[r] + m.vny[v] * move,
                        st.surfZ[r] + m.vnz[v] * move, uu, vv, additive);
            }
        }
    }

    private static double specular(FieldMesh m, int v, double camX, double camY, double camZ, double bx, double by, double bz, double shin) {
        double vx = camX - m.px[v], vy = camY - m.py[v], vz = camZ - m.pz[v];
        double l = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (l < 1e-6) {
            return 0;
        }
        vx /= l;
        vy /= l;
        vz /= l;
        double nx = m.vnx[v], ny = m.vny[v], nz = m.vnz[v];
        double nv = nx * vx + ny * vy + nz * vz;
        if (nv < 0) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
            nv = -nv;
        }
        double rx = 2 * nv * nx - vx, ry = 2 * nv * ny - vy, rz = 2 * nv * nz - vz;
        double l1 = Math.max(0, rx * 0.42 + ry * 0.82 + rz * 0.39);
        double l2 = Math.max(0, rx * -0.62 + ry * 0.3 + rz * -0.72);
        double band = rx * bx + ry * by + rz * bz;
        double s = FieldMath.pow(l1, Math.min(64, shin)) + 0.6 * FieldMath.pow(l2, Math.min(64, shin)) + 0.55 * Math.exp(-band * band / 0.012);
        return Math.min(1.2, s);
    }

    private static void emitShard(Output out, FieldMesh m, FieldState st, int v, double scale, double noise, double now,
                                  double u, double uv, boolean premultiply) {
        double x = m.cx + (m.px[v] - m.cx) * scale;
        double y = m.cy + (m.py[v] - m.cy) * scale;
        double z = m.cz + (m.pz[v] - m.cz) * scale;
        if (noise > 0.0001) {
            int tri = v / 3;
            double w = Math.sin(now * 0.35 + m.px[v] * 1.7 + m.pz[v] * 1.3 + m.py[v] * 0.9) * noise;
            x += m.nx[tri] * w;
            y += m.ny[tri] * w;
            z += m.nz[tri] * w;
        }
        emit(out, m, st, v, x, y, z, u, uv, premultiply);
    }

    private static void emit(Output out, FieldMesh m, FieldState st, int v, double x, double y, double z, double u, double uv,
                             boolean premultiply) {
        int c = st.vColor[v];
        float alpha = st.vAlpha[v];
        int a = (int) (alpha * 255);
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        if (premultiply) {
            r = (int) (r * alpha);
            g = (int) (g * alpha);
            b = (int) (b * alpha);
        }
        out.vertex((float) x, (float) y, (float) z, r, g, b, a, (float) u, (float) uv, m.vnx[v], m.vny[v], m.vnz[v]);
    }

    private static void drawEdges(FieldState st, VisualDefs.IdentityDef id, VisualRegistry.Resolved look, CoreStatusPayload status,
                                  double[] vars, Output out, double opacity, FieldSettings set, double now) {
        FieldMesh m = st.mesh;
        ShapeCoords.Strip s = m.coords.strip;
        if (s.count == 0) {
            return;
        }
        VisualDefs.EdgeDef e = id.edge();
        FieldState.Frame f = st.frame;
        int color = layerColor(e.color(), look, status, vars, st, now, set);
        double bright = (0.55 + 0.45 * e.emissive()) * f.emissive * st.flash(now) * look.style().exposure() * set.glow() * st.powerGlow;
        color = Colors.scaleEmission(color, bright);
        int cr = (color >> 16) & 255, cg = (color >> 8) & 255, cb = color & 255;
        m.refreshFlares(st.world, now);
        out.begin(EDGE, true);
        double sweep = f.sweep;
        float[] sweepArr = m.coords.c[id.revealCoord()];
        double camX = st.cam.x, camY = st.cam.y, camZ = st.cam.z;
        double inside = st.inside ? 0.6 : 1;
        double scale = f.scale;
        for (int tri = 0; tri < s.count; tri++) {
            int base = tri * 3;
            int kind = s.kind[base];
            boolean ground = kind != 0;
            double k = (ground ? e.ground() : e.opacity()) * opacity * inside * st.additiveGain;
            if (kind == 1 && m.flareWeight(s.segment[base]) <= 0.002 && m.flareWeight(s.segment[base + 1]) <= 0.002
                    && m.flareWeight(s.segment[base + 2]) <= 0.002) {
                continue;
            }
            if (k <= 0.002) {
                continue;
            }
            double ax = s.px[base + 1] - s.px[base], ay = s.py[base + 1] - s.py[base], az = s.pz[base + 1] - s.pz[base];
            double bxx = s.px[base + 2] - s.px[base], byy = s.py[base + 2] - s.py[base], bzz = s.pz[base + 2] - s.pz[base];
            double wx = ay * bzz - az * byy, wy = az * bxx - ax * bzz, wz = ax * byy - ay * bxx;
            boolean front = (camX - s.px[base]) * wx + (camY - s.py[base]) * wy + (camZ - s.pz[base]) * wz >= 0;
            for (int q : front ? TriangleQuads.FRONT : TriangleQuads.BACK) {
                int v = base + q;
                double a = s.alpha[v] * k;
                int fol = s.follow[v];
                double x = s.px[v], y = s.py[v], z = s.pz[v];
                if (kind == 1) {
                    int node = s.segment[v];
                    a *= m.flareWeight(node);
                    y = m.flareHeight(node, y);
                }
                if (fol >= 0 && fol < m.count * 3) {
                    if (sweep < 0.999 && (id.revealInvert() ? 1 - sweepArr[fol] : sweepArr[fol]) > sweep) {
                        a = 0;
                    }
                    double d = st.surfD[m.topology.rep[fol]];
                    x += m.vnx[fol] * d;
                    y += m.vny[fol] * d;
                    z += m.vnz[fol] * d;
                    x = m.pivotX + (x - m.pivotX) * scale;
                    y = m.pivotY + (y - m.pivotY) * scale;
                    z = m.pivotZ + (z - m.pivotZ) * scale;
                } else if (sweep < 0.999) {
                    a *= sweep;
                }
                if (st.sectorsActive) {
                    if (fol >= 0 && fol < m.count * 3) {
                        a *= st.secA[fol] <= SectorShade.OPEN_ALPHA + 0.001f ? 0 : st.secA[fol];
                    } else if (st.openAt(s.px[v], s.py[v], s.pz[v])) {
                        a = 0;
                    }
                }
                a = Math.min(1, a);
                out.vertex((float) x, (float) y, (float) z, (int) (cr * a), (int) (cg * a), (int) (cb * a), (int) (a * 255),
                        0.5f, 0.5f, s.nx[v], s.ny[v], s.nz[v]);
            }
        }
    }

    private static void drawGhost(FieldState st, VisualRegistry.Resolved look, CoreStatusPayload status, double now, Output out) {
        FieldMesh g = st.ghost;
        if (g == null || g.count == 0) {
            return;
        }
        double p = st.ghostProgress(now);
        int color = status.styleColor() >= 0 ? status.styleColor() : look.style().cardColor();
        color = Colors.lerp(color, 0xFFFFFF, st.ghostShatter ? 0.1 : 0.35);
        VisualDefs.IdentityDef id = st.ghostIdentity;
        float[] coord = g.coords.c[id == null ? ShapeCoords.HEIGHT : id.revealCoord()];
        float[] shell = g.coords.c[ShapeCoords.SHELL];
        out.begin(EDGE, true);
        double camX = st.cam.x, camY = st.cam.y, camZ = st.cam.z;
        double threshold = 1 - p;
        double fade = (1 - p);
        for (int tri = 0; tri < g.count; tri++) {
            int base = tri * 3;
            if (st.ghostShatter && shell[base] > 0.5f) {
                continue;
            }
            boolean front = g.facesCamera(tri, camX, camY, camZ);
            for (int k : front ? TriangleQuads.FRONT : TriangleQuads.BACK) {
                int v = base + k;
                double a;
                double x = g.px[v], y = g.py[v], z = g.pz[v];
                if (st.ghostShatter) {
                    double push = p * p * 2.2 + 0.15 * p;
                    x += g.nx[tri] * push;
                    y += g.ny[tri] * push - p * p * 0.6;
                    z += g.nz[tri] * push;
                    a = 0.3 * fade * fade;
                } else {
                    double c = coord[v];
                    if (id != null && id.revealInvert()) {
                        c = 1 - c;
                    }
                    a = c > threshold ? 0 : (threshold - c < 0.06 ? 1.0 : 0.38) * Math.sqrt(fade);
                }
                int r = (int) (((color >> 16) & 255) * a), gg = (int) (((color >> 8) & 255) * a), b = (int) ((color & 255) * a);
                out.vertex((float) x, (float) y, (float) z, r, gg, b, (int) (a * 255), 0.5f, 0.5f, g.vnx[v], g.vny[v], g.vnz[v]);
            }
        }
    }

    private static int layerColor(VisualDefs.ColorSpec color, VisualRegistry.Resolved look, CoreStatusPayload status, double[] vars,
                                  FieldState st, double now, FieldSettings set) {
        int override = st.colorOverride(now);
        if (override >= 0) {
            return override;
        }
        String ramp = color.ramp();
        int styleColor = status.styleColor() >= 0 ? status.styleColor() : look.style().cardColor();
        int c;
        if (ramp == null) {
            c = status.styleColor() >= 0 ? Colors.lerp(color.fixed(), status.styleColor(), 0.75) : color.fixed();
        } else {
            c = switch (ramp) {
                case "style", "frequency", "team" -> styleColor;
                case "temperature" -> look.pattern().ramps().getOrDefault("temperature", TEMPERATURE)
                        .sample(Math.max(0, Math.min(1, (status.temperature() - 20) / 130.0)));
                default -> {
                    double x = vars[Expr.var("integrity_pct")];
                    VisualDefs.Ramp r = look.pattern().ramps().get(ramp);
                    if (r == null || (ramp.equals("integrity") && set.colorblind())) {
                        r = set.colorblind() ? INTEGRITY_CB : INTEGRITY;
                    }
                    yield r.sample(x);
                }
            };
        }
        double hot = (status.temperature() - 90) / 60.0;
        if (hot > 0 && !legacy) {
            c = Colors.lerp(c, 0xFF7A2B, Math.min(0.6, hot * 0.6));
        }
        if (st.wear > 0 && !legacy) {
            c = Colors.lerp(c, FieldWear.tint(set.colorblind()), 0.7 * st.wear);
        }
        return c;
    }

    public static final class FieldMesh {
        long version = Long.MIN_VALUE;
        int count;
        float[] px = new float[0], py = new float[0], pz = new float[0], tu = new float[0], tv = new float[0], yn = new float[0];
        float[] nx = new float[0], ny = new float[0], nz = new float[0], shortestEdge = new float[0];
        float[] vnx = new float[0], vny = new float[0], vnz = new float[0];
        double cx, cy, cz, radius, minY, maxY;
        private double sourceCx, sourceCy, sourceCz, sourceRadius;
        private double halfX, halfY, halfZ;
        private double sourceHalfX, sourceHalfY, sourceHalfZ;
        double pivotX, pivotY, pivotZ;
        float maxLocalEdge;
        float[] wx = new float[0], wy = new float[0], wz = new float[0];
        int outwardSign;
        private MeshData source;
        private int lodLevel = -1;
        DomeMesh.Fit dome;
        private final java.util.Map<Integer, MeshData> domeLevels = new java.util.HashMap<>();
        private long domeVersion;
        final ShapeCoords coords = new ShapeCoords();
        final MeshTopology topology = new MeshTopology();
        ShapeSpec spec;
        int weakZone = -1;
        boolean onShip;
        private float[] flareW = new float[0], flareH = new float[0];
        boolean analytic;
        private final java.util.Map<Integer, MeshData> shapeLevels = new java.util.HashMap<>();
        static final int[] SHAPE_BUDGETS = {400, 700, 1200, 2000, 3400, 5600, 9000};
        private double flaresCheckedAt = -1e9;

        long shapedVersion = Long.MIN_VALUE;

        void update(net.minecraft.core.BlockPos pos, CoreStatusPayload status) {
            int wz = status.weakZone();
            boolean ship = status.has(CoreStatusPayload.FLAG_ON_SHIP);
            if (wz != weakZone || ship != onShip) {
                weakZone = wz;
                onShip = ship;
                boolean wasFlat = flatHull;
                classify();
                if (wasFlat != flatHull && source != null && dome == null && !analytic) {
                    load(source);
                    lodLevel = 0;
                } else if (count > 0) {
                    computeCoords();
                }
            }
            MeshData shaped = ShapeClient.mesh(pos, status);
            if (shaped != null) {
                if (shaped.version() != shapedVersion) {
                    spec = ShapeClient.spec(pos);
                    setSource(shaped, false);
                    shapedVersion = shaped.version();
                    version = Long.MIN_VALUE;
                }
                return;
            }
            com.en001.bulwark.client.ClientHullMeshes.Skin skin = com.en001.bulwark.client.ClientHullMeshes.get(pos);
            if (skin == null) {
                return;
            }
            if (shapedVersion != Long.MIN_VALUE) {
                spec = null;
            }
            shapedVersion = Long.MIN_VALUE;
            if (skin.version() == version) {
                return;
            }
            version = skin.version();
            spec = null;
            setSource(skinMesh(skin.version(), skin.count(), skin.tris(), ship), true);
        }

        static MeshData skinMesh(long ver, int n, float[] t, boolean onShip) {
            float[] rx = new float[n * 3], ry = new float[n * 3], rz = new float[n * 3];
            float[] fx = new float[n], fy = new float[n], fz = new float[n];
            for (int i = 0; i < n; i++) {
                int o = i * 9;
                for (int k = 0; k < 3; k++) {
                    rx[i * 3 + k] = t[o + k * 3];
                    ry[i * 3 + k] = t[o + k * 3 + 1];
                    rz[i * 3 + k] = t[o + k * 3 + 2];
                }
                double ux = t[o + 3] - t[o], uy = t[o + 4] - t[o + 1], uz = t[o + 5] - t[o + 2];
                double vx = t[o + 6] - t[o], vy = t[o + 7] - t[o + 1], vz = t[o + 8] - t[o + 2];
                double cx = uy * vz - uz * vy, cy = uz * vx - ux * vz, cz = ux * vy - uy * vx;
                double l = Math.sqrt(cx * cx + cy * cy + cz * cz);
                if (l > 1.0e-12) {
                    fx[i] = (float) (cx / l);
                    fy[i] = (float) (cy / l);
                    fz[i] = (float) (cz / l);
                }
            }
            return rawMesh(ver, n, rx, ry, rz, fx, fy, fz, onShip);
        }

        public void setShape(MeshData d, ShapeSpec spec, int weakZone, boolean onShip, boolean fromBaseMod) {
            this.spec = spec;
            this.weakZone = weakZone;
            this.onShip = onShip;
            setSource(d, fromBaseMod);
        }

        static MeshData rawMesh(long ver, int n, float[] px, float[] py, float[] pz, float[] nx, float[] ny, float[] nz) {
            return rawMesh(ver, n, px, py, pz, nx, ny, nz, false);
        }

        static MeshData rawMesh(long ver, int n, float[] px, float[] py, float[] pz, float[] nx, float[] ny, float[] nz,
                                boolean onShip) {
            float[] tu = new float[n * 3], tv = new float[n * 3], vnx = new float[n * 3], vny = new float[n * 3], vnz = new float[n * 3];
            double minX = 1e9, minYv = 1e9, minZ = 1e9, maxX = -1e9, maxYv = -1e9, maxZ = -1e9;
            for (int v = 0; v < n * 3; v++) {
                minX = Math.min(minX, px[v]);
                minYv = Math.min(minYv, py[v]);
                minZ = Math.min(minZ, pz[v]);
                maxX = Math.max(maxX, px[v]);
                maxYv = Math.max(maxYv, py[v]);
                maxZ = Math.max(maxZ, pz[v]);
            }
            double cx = (minX + maxX) / 2, cy = (minYv + maxYv) / 2, cz = (minZ + maxZ) / 2;
            double ring = Math.max(0.5, Math.max(maxX - minX, maxZ - minZ) / 2.0);
            double period = 2 * Math.PI * ring;
            boolean blockHull = onShip && blockHull(n, nx, ny, nz);
            for (int i = 0; i < n; i++) {
                if (blockHull) {
                    float ax = Math.abs(nx[i]), ay = Math.abs(ny[i]), az = Math.abs(nz[i]);
                    for (int k = 0; k < 3; k++) {
                        int v = i * 3 + k;
                        if (ax >= ay && ax >= az) {
                            tu[v] = pz[v];
                            tv[v] = py[v];
                        } else if (ay >= az) {
                            tu[v] = px[v];
                            tv[v] = pz[v];
                        } else {
                            tu[v] = px[v];
                            tv[v] = py[v];
                        }
                        double dx = px[v] - cx, dy = py[v] - cy, dz = pz[v] - cz;
                        double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
                        vnx[v] = l < 1e-6 ? nx[i] : (float) (dx / l);
                        vny[v] = l < 1e-6 ? ny[i] : (float) (dy / l);
                        vnz[v] = l < 1e-6 ? nz[i] : (float) (dz / l);
                    }
                    continue;
                }
                double minU = 1e9, maxU = -1e9;
                for (int k = 0; k < 3; k++) {
                    int v = i * 3 + k;
                    double dx = px[v] - cx, dz = pz[v] - cz, dy = py[v] - cy;
                    double horiz = Math.sqrt(dx * dx + dz * dz);
                    tu[v] = (float) (Math.atan2(dz, dx) * ring);
                    tv[v] = (float) -(horiz < ring * 0.35 ? (ring * 0.35 - horiz) + py[v] - minYv : py[v] - minYv);
                    minU = Math.min(minU, tu[v]);
                    maxU = Math.max(maxU, tu[v]);
                    double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    vnx[v] = l < 1e-6 ? nx[i] : (float) (dx / l);
                    vny[v] = l < 1e-6 ? ny[i] : (float) (dy / l);
                    vnz[v] = l < 1e-6 ? nz[i] : (float) (dz / l);
                }
                if (maxU - minU > period / 2) {
                    for (int k = 0; k < 3; k++) {
                        if (tu[i * 3 + k] < 0) {
                            tu[i * 3 + k] += (float) period;
                        }
                    }
                }
            }
            return new MeshData(ver, n, px, py, pz, nx, ny, nz, vnx, vny, vnz, tu, tv);
        }

        static boolean blockHull(int n, float[] nx, float[] ny, float[] nz) {
            if (n <= 0) {
                return false;
            }
            int axisAligned = 0;
            for (int i = 0; i < n; i++) {
                if (Math.max(Math.abs(nx[i]), Math.max(Math.abs(ny[i]), Math.abs(nz[i]))) >= 0.98f) {
                    axisAligned++;
                }
            }
            return axisAligned >= Math.ceil(n * 0.9);
        }

        boolean flatHull;
        private boolean baseSource;

        private void classify() {
            flatHull = baseSource && onShip && source != null && blockHull(source.count(), source.nx(), source.ny(), source.nz());
        }

        void setSource(MeshData d, boolean fromBaseMod) {
            if (d.count() <= 0) {
                return;
            }
            source = d;
            baseSource = fromBaseMod;
            classify();
            lodLevel = -1;
            domeLevels.clear();
            dome = fromBaseMod ? DomeMesh.fit(d) : null;
            domeVersion = d.version();
            analytic = !fromBaseMod && spec != null && spec.kind() != com.en001.bulwark.shape.ShapeKind.HULL;
            shapeLevels.clear();
            if (dome != null) {
                lodLevel = DomeMesh.COLLAPSE_RINGS;
                load(domeLevel(lodLevel));
            } else {
                load(d);
                lodLevel = 0;
            }
            sourceCx = cx;
            sourceCy = cy;
            sourceCz = cz;
            sourceRadius = radius;
            sourceHalfX = halfX;
            sourceHalfY = halfY;
            sourceHalfZ = halfZ;
        }

        private MeshData domeLevel(int rings) {
            return domeLevels.computeIfAbsent(rings, r -> DomeMesh.build(dome, r, domeVersion * 64 + r));
        }

        double sourceDistance(double x, double y, double z) {
            double dx = x - sourceCx, dy = y - sourceCy, dz = z - sourceCz;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        double surfaceDistance(double camX, double camY, double camZ, double centreDistance) {
            if (dome != null) {
                return DomeMesh.surfaceDistance(dome, camX, camY, camZ);
            }
            if (analytic) {
                return spec.surfaceDistance(camX, camY, camZ);
            }
            return MeshTessellator.surfaceDistance(centreDistance, sourceRadius);
        }

        double layerDistance(double x, double y, double z, double centreDistance, double surfaceDistance) {
            if (flatHull) {
                double dx = Math.max(0, Math.abs(x - sourceCx) - sourceHalfX);
                double dy = Math.max(0, Math.abs(y - sourceCy) - sourceHalfY);
                double dz = Math.max(0, Math.abs(z - sourceCz) - sourceHalfZ);
                return Math.sqrt(dx * dx + dy * dy + dz * dz);
            }
            return dome == null && !analytic ? centreDistance : surfaceDistance;
        }

        double reach() {
            return dome != null ? dome.radius() : analytic ? spec.reach() : Math.max(sourceHalfX, Math.max(sourceHalfY, sourceHalfZ));
        }

        boolean contains(double x, double y, double z) {
            if (spec != null) {
                return spec.contains(x, y, z);
            }
            double dx = x - cx, dy = y - cy, dz = z - cz;
            return dx * dx + dy * dy + dz * dz < radius * radius * 0.64;
        }

        void updateLod(double surfaceDistance, double nearDistance, boolean collapse) {
            updateLod(surfaceDistance, nearDistance, collapse, false);
        }

        void updateLod(double surfaceDistance, double nearDistance, boolean collapse, boolean lowGeometry) {
            if (source == null) {
                return;
            }
            if (dome != null) {
                int rings = collapse ? DomeMesh.COLLAPSE_RINGS : DomeMesh.chooseRings(dome.radius(), surfaceDistance, lodLevel, lowGeometry);
                if (rings != lodLevel) {
                    load(domeLevel(rings));
                    lodLevel = rings;
                }
                return;
            }
            if (analytic) {
                int budget = collapse ? lodLevel : chooseBudget(spec.area() * (1 + spec.inner() * spec.inner()), spec.reach(), surfaceDistance, lodLevel, lowGeometry);
                if (budget > 0 && budget != lodLevel) {
                    load(shapeLevels.computeIfAbsent(budget, b -> ShapeClient.toMeshData(
                            com.en001.bulwark.shape.ShapeMesher.mesh(spec, b, 0.3), domeVersion * 64 + b)));
                    lodLevel = budget;
                }
                return;
            }
            if (flatHull) {
                return;
            }
            int target = collapse || lowGeometry ? 0 : Math.min(1, MeshTessellator.boundedLevel(source.count(),
                    MeshTessellator.desiredLevel(surfaceDistance * 2, nearDistance)));
            if (!collapse && !lowGeometry && target < lodLevel && Math.min(1, MeshTessellator.desiredLevel(surfaceDistance * 1.6, nearDistance)) >= lodLevel) {
                target = lodLevel;
            }
            if (target == lodLevel) {
                return;
            }
            load(MeshTessellator.refine(source, target, false, 0, 0, 0, 0));
            lodLevel = target;
        }

        double surfaceDisplacement(int v, double noise, double now, double ripple) {
            double wobble = 0;
            if (noise > 0.0001) {
                double phaseA = now * 0.055 + px[v] * 0.13 + py[v] * 0.09 + pz[v] * 0.11;
                double phaseB = now * 0.037 - px[v] * 0.07 + py[v] * 0.15 + pz[v] * 0.09 + 1.2;
                wobble = (Math.sin(phaseA) * 0.65 + Math.sin(phaseB) * 0.35) * noise;
            }
            return MeshTessellator.clampDisplacement(wobble + ripple, shortestEdge[v]);
        }

        static int chooseBudget(double area, double surfaceDistance, int current) {
            return chooseBudget(area, 0, surfaceDistance, current, false);
        }

        static int chooseBudget(double area, double radius, double surfaceDistance, int current, boolean lowGeometry) {
            int max = lowGeometry ? 2000 : SHAPE_BUDGETS[SHAPE_BUDGETS.length - 1];
            double coarser = lowGeometry ? 1.65 : 1;
            double edge = Math.max(DomeMesh.targetEdge(surfaceDistance) * coarser,
                    Math.min(DomeMesh.VIEW_SHARE * surfaceDistance * coarser, roundEdge(radius, surfaceDistance)));
            double needed = Math.min(max, area / (0.433 * edge * edge));
            if (current > 0 && current <= max && current >= needed * 0.8 && current <= needed * 2.5) {
                return current;
            }
            for (int b : SHAPE_BUDGETS) {
                if (b >= needed) {
                    return b;
                }
            }
            return SHAPE_BUDGETS[SHAPE_BUDGETS.length - 1];
        }

        static double roundEdge(double radius, double surfaceDistance) {
            double allowed = 1.5 * surfaceDistance / FOCAL_PX;
            return Math.sqrt(8 * radius * allowed);
        }

        private int outwardSign(int n) {
            double six = 0;
            for (int t = 0; t < n; t++) {
                int a = t * 3;
                six += px[a] * wx[t] + py[a] * wy[t] + pz[a] * wz[t];
            }
            return six > 1.5 ? 1 : six < -1.5 ? -1 : 0;
        }

        boolean facesCamera(int t, double camX, double camY, double camZ) {
            int a = t * 3;
            return (camX - px[a]) * wx[t] + (camY - py[a]) * wy[t] + (camZ - pz[a]) * wz[t] >= 0;
        }

        int lodLevel() {
            return lodLevel;
        }

        void refreshFlares(FieldWorld world, double now) {
            int n = coords.groundNodeCount;
            if (flareW.length != n) {
                flareW = new float[n];
                flareH = new float[n];
                flaresCheckedAt = -1e9;
            }
            if (now - flaresCheckedAt < 100 || n == 0) {
                return;
            }
            flaresCheckedAt = now;
            double g = coords.groundY;
            int top = (int) Math.floor(g + 0.5);
            float[] raw = new float[n];
            for (int i = 0; i < n; i++) {
                double x = coords.groundNX[i], z = coords.groundNZ[i];
                flareH[i] = Float.NaN;
                for (int k = top; k >= top - 4; k--) {
                    if (world.solid(x, k + 0.5, z)) {
                        if (!world.solid(x, k + 1.5, z)) {
                            raw[i] = 1;
                            flareH[i] = (float) (k + 1 + 0.02);
                        }
                        break;
                    }
                }
            }
            flareW = FieldMath.blurAlongRing(raw, coords.groundNeighbors, 2);
        }

        float flareWeight(int node) {
            return node < 0 || node >= flareW.length ? 0f : flareW[node];
        }

        double flareHeight(int node, double fallback) {
            return node < 0 || node >= flareH.length || Float.isNaN(flareH[node]) ? fallback : flareH[node];
        }

        int loads;

        void load(MeshData d) {
            loads++;
            int n = d.count();
            if (n <= 0) {
                return;
            }
            ensure(n);
            System.arraycopy(d.px(), 0, px, 0, n * 3);
            System.arraycopy(d.py(), 0, py, 0, n * 3);
            System.arraycopy(d.pz(), 0, pz, 0, n * 3);
            System.arraycopy(d.tu(), 0, tu, 0, n * 3);
            System.arraycopy(d.tv(), 0, tv, 0, n * 3);
            System.arraycopy(d.vnx(), 0, vnx, 0, n * 3);
            System.arraycopy(d.vny(), 0, vny, 0, n * 3);
            System.arraycopy(d.vnz(), 0, vnz, 0, n * 3);
            System.arraycopy(d.nx(), 0, nx, 0, n);
            System.arraycopy(d.ny(), 0, ny, 0, n);
            System.arraycopy(d.nz(), 0, nz, 0, n);
            weldLocalEdges(n);
            for (int t = 0; t < n; t++) {
                int a = t * 3;
                double ux = px[a + 1] - px[a], uy = py[a + 1] - py[a], uz = pz[a + 1] - pz[a];
                double vx = px[a + 2] - px[a], vy = py[a + 2] - py[a], vz = pz[a + 2] - pz[a];
                wx[t] = (float) (uy * vz - uz * vy);
                wy[t] = (float) (uz * vx - ux * vz);
                wz[t] = (float) (ux * vy - uy * vx);
            }
            outwardSign = outwardSign(n);
            double minX = 1e9, minYv = 1e9, minZ = 1e9, maxX = -1e9, maxYv = -1e9, maxZ = -1e9;
            for (int v = 0; v < n * 3; v++) {
                minX = Math.min(minX, px[v]);
                minYv = Math.min(minYv, py[v]);
                minZ = Math.min(minZ, pz[v]);
                maxX = Math.max(maxX, px[v]);
                maxYv = Math.max(maxYv, py[v]);
                maxZ = Math.max(maxZ, pz[v]);
            }
            cx = (minX + maxX) / 2;
            cy = (minYv + maxYv) / 2;
            cz = (minZ + maxZ) / 2;
            minY = minYv;
            maxY = maxYv;
            halfX = (maxX - minX) * 0.5;
            halfY = (maxYv - minYv) * 0.5;
            halfZ = (maxZ - minZ) * 0.5;
            radius = 0.5 * Math.sqrt((maxX - minX) * (maxX - minX) + (maxYv - minYv) * (maxYv - minYv) + (maxZ - minZ) * (maxZ - minZ));
            if (dome != null) {
                pivotX = dome.cx();
                pivotY = dome.cy();
                pivotZ = dome.cz();
            } else {
                pivotX = cx;
                pivotY = cy;
                pivotZ = cz;
            }
            double h = Math.max(0.001, maxYv - minYv);
            for (int v = 0; v < n * 3; v++) {
                yn[v] = (float) ((py[v] - minYv) / h);
            }
            count = n;
            computeCoords();
        }

        private void computeCoords() {
            coords.compute(count, px, py, pz, vnx, vny, vnz, spec, dome, weakZone, onShip, flatHull);
            flaresCheckedAt = -1e9;
            float[][] own = {px, py, pz, vnx, vny, vnz, tu, tv, yn, shortestEdge, coords.au, coords.alen};
            float[][] all = java.util.Arrays.copyOf(own, own.length + ShapeCoords.COUNT);
            System.arraycopy(coords.c, 0, all, own.length, ShapeCoords.COUNT);
            topology.compute(count, all);
        }

        private void weldLocalEdges(int n) {
            float[] triEdge = new float[n];
            for (int tri = 0; tri < n; tri++) {
                int a = tri * 3, b = a + 1, c = a + 2;
                double abX = px[b] - px[a], abY = py[b] - py[a], abZ = pz[b] - pz[a];
                double bcX = px[c] - px[b], bcY = py[c] - py[b], bcZ = pz[c] - pz[b];
                double caX = px[a] - px[c], caY = py[a] - py[c], caZ = pz[a] - pz[c];
                triEdge[tri] = (float) Math.sqrt(Math.min(abX * abX + abY * abY + abZ * abZ,
                        Math.min(bcX * bcX + bcY * bcY + bcZ * bcZ, caX * caX + caY * caY + caZ * caZ)));
            }
            java.util.HashMap<Long, Float> weld = new java.util.HashMap<>(n * 2);
            for (int v = 0; v < n * 3; v++) {
                weld.merge(weldKey(px[v], py[v], pz[v]), triEdge[v / 3], Math::min);
            }
            float max = 0;
            for (int v = 0; v < n * 3; v++) {
                float e = weld.get(weldKey(px[v], py[v], pz[v]));
                shortestEdge[v] = e;
                max = Math.max(max, e);
            }
            maxLocalEdge = max;
        }

        static long weldKey(float x, float y, float z) {
            long qx = Math.round(x * 256.0) & 0x1FFFFF, qy = Math.round(y * 256.0) & 0x1FFFFF, qz = Math.round(z * 256.0) & 0x1FFFFF;
            return (qx << 42) | (qy << 21) | qz;
        }

        private void ensure(int n) {
            if (px.length < n * 3 || shortestEdge.length < n * 3) {
                px = new float[n * 3];
                py = new float[n * 3];
                pz = new float[n * 3];
                tu = new float[n * 3];
                tv = new float[n * 3];
                yn = new float[n * 3];
                nx = new float[n];
                ny = new float[n];
                nz = new float[n];
                wx = new float[n];
                wy = new float[n];
                wz = new float[n];
                shortestEdge = new float[n * 3];
                vnx = new float[n * 3];
                vny = new float[n * 3];
                vnz = new float[n * 3];
            }
        }
    }
}
