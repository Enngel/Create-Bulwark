package com.en001.bulwark.visibility;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.core.Affiliation;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.FieldEventPayload;
import com.en001.bulwark.network.FieldPresencePayload;
import com.en001.bulwark.shape.ShapeKind;
import com.en001.bulwark.shape.ShapeSpec;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class FieldPresence {
    private static final int CHECK_TICKS = 10;
    private static final int FORGET_TICKS = 100;
    private static final int GROUND_CHECK_TICKS = 200;
    private static final double LEAVE_MARGIN = 16.0;
    private static final double EVENT_RANGE = 160.0;
    private static final double BURIED_WARNING = 48.0;

    private static final Map<ResourceKey<Level>, Dimension> DIMENSIONS = new HashMap<>();

    private static final class Field {
        final BlockPos pos;
        ShapeSpec shape;
        CoreStatusPayload status;
        double range;
        Outline outline;
        int look;
        long published;
        long groundCheckedAt = Long.MIN_VALUE / 2;
        boolean buried;

        Field(BlockPos pos) {
            this.pos = pos;
        }

        double distance(Vec3 at) {
            return shape.surfaceDistance(at.x - pos.getX(), at.y - pos.getY(), at.z - pos.getZ());
        }
    }

    private static final class Dimension {
        final Map<BlockPos, Field> fields = new HashMap<>();
        final RegionIndex<BlockPos> regions = new RegionIndex<>();
        final Map<UUID, Map<BlockPos, Sent>> known = new HashMap<>();
    }

    record Outline(ShapeSpec shape, byte generator, String type, String style, int color, int passage) {
    }

    record Sent(Outline outline, int look, boolean onMap) {
        boolean current(Outline next, int nextLook, boolean allowed, boolean tracking) {
            return onMap == allowed && outline.equals(next) && (tracking || look == nextLook);
        }
    }

    private FieldPresence() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(FieldPresence::onLevelTick);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> forget(e.getEntity().getUUID()));
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> forget(e.getEntity().getUUID()));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> forget(e.getEntity().getUUID()));
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> forget(e.getEntity().getUUID()));
    }

    public static void clear() {
        DIMENSIONS.clear();
    }

    private static void forget(UUID player) {
        for (Dimension d : DIMENSIONS.values()) {
            d.known.remove(player);
        }
    }

    public static void publish(ServerLevel level, BlockPos pos, CoreStatusPayload status, ShapeSpec shape) {
        Dimension d = DIMENSIONS.get(level.dimension());
        boolean large = VisibilityConfig.enabled() && status.bulwark() && shape != null && shape.kind() != ShapeKind.HULL
                && !status.has(CoreStatusPayload.FLAG_ON_SHIP) && shape.reach() >= VisibilityConfig.minimumRadius();
        Field f = d == null ? null : d.fields.get(pos);
        boolean projecting = CoreState.byId(status.state()).projecting();
        if (!large || !projecting) {
            if (f != null) {
                remove(level, d, f, large ? status.fromAfar() : null, false);
            }
            return;
        }
        if (f == null) {
            if (d == null) {
                d = DIMENSIONS.computeIfAbsent(level.dimension(), k -> new Dimension());
            }
            f = new Field(pos.immutable());
            d.fields.put(f.pos, f);
        }
        boolean reshaped = !shape.equals(f.shape);
        f.shape = shape;
        f.status = status;
        f.outline = new Outline(shape, status.generatorClass(), status.shapeInUse(), status.style(), status.styleColor(), status.passExtras());
        f.look = look(status);
        f.published = level.getGameTime();
        index(d, f, reshaped);
    }

    private static void index(Dimension d, Field f, boolean reshaped) {
        double range = VisibilityRange.of(f.shape.reach(), VisibilityConfig.maximumRange());
        if (reshaped || range != f.range) {
            f.range = range;
            f.groundCheckedAt = Long.MIN_VALUE / 2;
            double[] b = f.shape.bounds();
            BlockPos pos = f.pos;
            double margin = range + LEAVE_MARGIN;
            d.regions.put(f.pos, pos.getX() + b[0] - margin, pos.getZ() + b[2] - margin, pos.getX() + b[3] + margin, pos.getZ() + b[5] + margin);
        }
    }

    public static void sendEvent(ServerLevel level, BlockPos pos, FieldEventPayload event) {
        Dimension d = DIMENSIONS.get(level.dimension());
        Field f = d == null ? null : d.fields.get(pos);
        if (f == null) {
            return;
        }
        ChunkPos chunk = new ChunkPos(pos);
        boolean located = !Float.isNaN(event.x());
        for (ServerPlayer player : level.players()) {
            Map<BlockPos, Sent> known = d.known.get(player.getUUID());
            if (known == null || !known.containsKey(f.pos) || tracks(player, chunk)) {
                continue;
            }
            if (located && player.distanceToSqr(pos.getX() + event.x(), pos.getY() + event.y(), pos.getZ() + event.z()) > EVENT_RANGE * EVENT_RANGE) {
                continue;
            }
            PacketDistributor.sendToPlayer(player, event);
        }
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % CHECK_TICKS != 0) {
            return;
        }
        Dimension d = DIMENSIONS.get(level.dimension());
        if (d == null) {
            return;
        }
        long now = level.getGameTime();
        for (Field f : d.fields.values().toArray(Field[]::new)) {
            if (now - f.published > FORGET_TICKS || now < f.published || generator(level, f) == null) {
                remove(level, d, f, null, true);
                continue;
            }
            if (!VisibilityConfig.enabled() || f.shape.reach() < VisibilityConfig.minimumRadius()) {
                remove(level, d, f, null, false);
                continue;
            }
            index(d, f, false);
            if (now - f.groundCheckedAt >= GROUND_CHECK_TICKS) {
                f.groundCheckedAt = now;
                f.buried = buried(level, f);
            }
        }
        for (ServerPlayer player : level.players()) {
            if (player.connection.hasChannel(FieldPresencePayload.TYPE)) {
                update(level, d, player);
            }
        }
        if (d.fields.isEmpty()) {
            DIMENSIONS.remove(level.dimension());
        }
    }

    private static void update(ServerLevel level, Dimension d, ServerPlayer player) {
        Vec3 at = WorldPos.of(level, player.position());
        Map<BlockPos, Sent> known = d.known.get(player.getUUID());
        if (known != null) {
            for (Iterator<BlockPos> it = known.keySet().iterator(); it.hasNext(); ) {
                Field f = d.fields.get(it.next());
                if (f == null || !visible(f, at, true)) {
                    it.remove();
                    if (f != null) {
                        PacketDistributor.sendToPlayer(player, new FieldPresencePayload(level.dimension(), f.pos, null, false, false));
                    }
                }
            }
        }
        for (BlockPos pos : d.regions.near(at.x, at.z)) {
            Field f = d.fields.get(pos);
            Sent sent = known == null ? null : known.get(pos);
            if (sent == null && !visible(f, at, false)) {
                continue;
            }
            boolean allowed = (!f.buried || VisibilityConfig.buriedFields()) && f.distance(at) <= f.range && onMap(level, f, player);
            if (sent != null && sent.current(f.outline, f.look, allowed, tracks(player, new ChunkPos(pos)))) {
                continue;
            }
            if (known == null) {
                known = d.known.computeIfAbsent(player.getUUID(), k -> new HashMap<>());
            }
            known.put(f.pos, new Sent(f.outline, f.look, allowed));
            PacketDistributor.sendToPlayer(player, new FieldPresencePayload(level.dimension(), f.pos, f.status.fromAfar(),
                    allowed, false));
        }
    }

    private static boolean visible(Field f, Vec3 at, boolean known) {
        return visible(f.distance(at), f.range, known, f.buried && !VisibilityConfig.buriedFields(), f.status.passExtras());
    }

    static boolean visible(double distance, double range, boolean known, boolean hidden, int passage) {
        if (hidden) {
            return Barrier.solid(passage) && distance <= Math.min(range, BURIED_WARNING);
        }
        return distance <= range + (known ? LEAVE_MARGIN : 0);
    }

    private static void remove(ServerLevel level, Dimension d, Field f, CoreStatusPayload last, boolean gone) {
        d.fields.remove(f.pos);
        d.regions.remove(f.pos);
        for (ServerPlayer player : level.players()) {
            Map<BlockPos, Sent> known = d.known.get(player.getUUID());
            if (known != null && known.remove(f.pos) != null) {
                PacketDistributor.sendToPlayer(player, new FieldPresencePayload(level.dimension(), f.pos, last, false, gone));
            }
        }
    }

    private static boolean tracks(ServerPlayer player, ChunkPos chunk) {
        return player.getChunkTrackingView().contains(chunk);
    }

    private static BlockEntity generator(ServerLevel level, Field f) {
        if (!level.shouldTickBlocksAt(f.pos)) {
            return null;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(f.pos.getX() >> 4, f.pos.getZ() >> 4);
        BlockEntity be = chunk == null ? null : chunk.getBlockEntities().get(f.pos);
        return be instanceof BulwarkGeneratorBlockEntity core && !core.isRemoved()
                && core.bulwark$generatorClass() == f.status.generatorClassOrNull() ? core : null;
    }

    private static boolean onMap(ServerLevel level, Field f, ServerPlayer player) {
        return switch (VisibilityConfig.mapAccess()) {
            case OFF -> false;
            case NEARBY -> true;
            case ALLIES -> {
                BlockEntity core = generator(level, f);
                yield core != null && Affiliation.entityOnSide(level, core, player);
            }
        };
    }

    private static boolean buried(ServerLevel level, Field f) {
        double[] b = f.shape.bounds();
        double cx = (b[0] + b[3]) / 2, cz = (b[2] + b[5]) / 2;
        double half = Math.min(b[3] - b[0], b[5] - b[2]) / 2;
        if (!covered(level, f, 0.5, 0.5)) {
            return false;
        }
        for (int i = 0; i < 16; i++) {
            double a = Math.PI / 4 * (i & 7), share = i < 8 ? 0.5 : 0.9;
            if (!covered(level, f, cx + Math.cos(a) * half * share, cz + Math.sin(a) * half * share)) {
                return false;
            }
        }
        return true;
    }

    private static boolean covered(ServerLevel level, Field f, double x, double z) {
        int bx = (int) Math.floor(f.pos.getX() + x), bz = (int) Math.floor(f.pos.getZ() + z);
        LevelChunk chunk = level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
        return chunk == null || chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx & 15, bz & 15) >= f.pos.getY() + f.shape.topAt(x, z);
    }

    static int look(CoreStatusPayload p) {
        int[] fill = new int[p.sectorFill().length];
        for (int i = 0; i < fill.length; i++) {
            fill[i] = (p.sectorFill()[i] & 0xFF) >> 3;
        }
        return Objects.hash(p.state(), Math.round(p.integrity() / Math.max(1f, p.maxIntegrity()) * 25), p.shapeVersion(), p.style(), p.styleColor(),
                p.opacityMul(), p.speedMul(), p.scaleMul(), p.band(), Math.round(p.temperature() / 10), p.typeFlags(), p.sectorDown(),
                Arrays.hashCode(fill), p.sectorStyles(), p.passExtras(), Math.round(p.power() * 5), Math.round(p.resonance() * 5));
    }
}
