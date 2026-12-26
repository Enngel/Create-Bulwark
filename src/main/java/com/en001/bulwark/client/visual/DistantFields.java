package com.en001.bulwark.client.visual;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.GeneratorClass;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.FieldEventPayload;
import com.en001.bulwark.network.FieldPresencePayload;
import com.en001.bulwark.shape.ShapeSpec;
import com.en001.bulwark.visibility.VisibilityRange;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public final class DistantFields {
    public static final class Known {
        private final BlockPos pos;
        private CoreStatusPayload status;
        private ShapeSpec shape;
        private AABB bounds;
        private FieldState state;
        private boolean onMap;
        private boolean ending;
        private long endTick;
        private long drawnPass = -1;

        private Known(BlockPos pos) {
            this.pos = pos;
        }

        private FieldState state() {
            if (state == null) {
                state = new FieldState();
            }
            return state;
        }

        public BlockPos pos() {
            return pos;
        }

        public CoreStatusPayload status() {
            return status;
        }

        public ShapeSpec shape() {
            return shape;
        }

        public boolean onMap() {
            return onMap && !ending;
        }

        public boolean up() {
            return !ending && CoreState.byId(status.state()).projecting();
        }
    }

    private static final Map<BlockPos, Known> FIELDS = new HashMap<>();
    private static long pass;
    private static int changes;

    private DistantFields() {
    }

    public static Collection<Known> known() {
        return FIELDS.values();
    }

    public static int changes() {
        return changes;
    }

    public static void clear() {
        FIELDS.keySet().forEach(ShapeClient::forget);
        FIELDS.clear();
        changes++;
    }

    private static void forget(BlockPos pos) {
        if (FIELDS.remove(pos) != null) {
            ShapeClient.forget(pos);
        }
    }

    public static void accept(FieldPresencePayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().equals(p.dimension())) {
            return;
        }
        accept(p, level.getGameTime());
    }

    static void accept(FieldPresencePayload p, long tick) {
        changes++;
        Known k = FIELDS.get(p.pos());
        if (p.status() == null) {
            forget(p.pos());
            if (p.gone() && k != null) {
                ClientCoreCache.forgetProjection(k.status);
            }
            return;
        }
        boolean ending = !CoreState.byId(p.status().state()).projecting();
        if (ending && (k == null || k.state == null)) {
            forget(p.pos());
            return;
        }
        ShapeSpec shape = ShapeClient.shape(p.status());
        if (shape == null) {
            forget(p.pos());
            return;
        }
        if (k == null) {
            k = new Known(p.pos().immutable());
            FIELDS.put(k.pos, k);
        } else if (k.status.generatorClass() != p.status().generatorClass()) {
            k.state = null;
        }
        k.status = p.status();
        k.onMap = p.onMap() && !ending;
        k.ending = ending;
        k.endTick = tick + 60;
        if (!shape.equals(k.shape)) {
            k.shape = shape;
            double[] b = shape.bounds();
            k.bounds = new AABB(b[0], b[1], b[2], b[3], b[4], b[5]).move(k.pos).inflate(1);
        }
    }

    public static void expire(long tick) {
        if (!FIELDS.isEmpty()) {
            var it = FIELDS.values().iterator();
            while (it.hasNext()) {
                Known k = it.next();
                if (k.ending && tick >= k.endTick) {
                    it.remove();
                    ShapeClient.forget(k.pos);
                    changes++;
                }
            }
        }
    }

    static void event(ClientLevel level, FieldEventPayload event, double now) {
        Known k = FIELDS.get(event.core());
        if (k == null || k.ending) {
            return;
        }
        FieldState st = k.state();
        if (!(st.world instanceof LevelFieldWorld w && w.belongsTo(null))) {
            st.world = new LevelFieldWorld(level, k.pos);
        }
        st.onEvent(st.world, k.status, event, now);
    }

    static FieldState adoptState(BlockPos pos, GeneratorClass cls) {
        Known k = FIELDS.get(pos);
        return k != null && ClientCoreCache.matchesGenerator(k.status, cls) ? k.state() : new FieldState();
    }

    static void beginPass() {
        pass++;
    }

    static void drawnByGenerator(BlockPos pos, GeneratorClass cls, FieldState state) {
        Known k = FIELDS.get(pos);
        if (k != null && ClientCoreCache.matchesGenerator(k.status, cls)) {
            k.state = state;
            k.drawnPass = pass;
        }
    }

    static void queue(RenderLevelStageEvent e) {
        ClientLevel level = Minecraft.getInstance().level;
        if (FIELDS.isEmpty() || level == null || FieldRendererGuard.disabled || IrisCompat.renderingShadowPass()
                || !BulwarkClientConfig.b(BulwarkClientConfig.CUSTOM_RENDERER, true)) {
            return;
        }
        Vec3 camera = e.getCamera().getPosition();
        double limit = BulwarkClientConfig.d(BulwarkClientConfig.DISTANT_RANGE, 384);
        double now = level.getGameTime() + e.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (Known k : FIELDS.values()) {
            if (k.drawnPass == pass) {
                continue;
            }
            BulwarkGeneratorBlockEntity be = null;
            if (level.getChunkSource().hasChunk(k.pos.getX() >> 4, k.pos.getZ() >> 4)) {
                if (!(level.getBlockEntity(k.pos) instanceof BulwarkGeneratorBlockEntity loaded)) {
                    continue;
                }
                if (!ClientCoreCache.matchesGenerator(k.status, loaded.bulwark$generatorClass())) {
                    continue;
                }
                be = loaded;
                FieldState shared = FieldRenderer.existingState(be);
                if (shared != null) {
                    k.state = shared;
                }
            }
            double range = VisibilityRange.of(k.shape.reach(), limit);
            if (k.shape.surfaceDistance(camera.x - k.pos.getX(), camera.y - k.pos.getY(), camera.z - k.pos.getZ()) >= range
                    || !e.getFrustum().isVisible(k.bounds)) {
                continue;
            }
            CoreStatusPayload fresh = be == null || k.ending ? null : ClientCoreCache.get(k.pos);
            CoreStatusPayload status = fresh != null && fresh.generatorClass() == k.status.generatorClass() ? fresh : k.status;
            boolean active = !k.ending && CoreState.byId(status.state()).projecting();
            PoseStack pose = new PoseStack();
            pose.translate(k.pos.getX() - camera.x, k.pos.getY() - camera.y, k.pos.getZ() - camera.z);
            FieldState st = k.state();
            FieldStage.add(pose.last(), (p, buffers) -> FieldRenderer.renderDistant(st, status, k.pos, level, now, p, buffers, active));
        }
    }
}
