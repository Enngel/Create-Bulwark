package com.en001.bulwark.client;

import com.en001.bulwark.core.PassageRules;
import com.en001.bulwark.network.CoreStatusPayload;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ClientWeather {
    private static final int NONE = Integer.MIN_VALUE;
    private static final float MUFFLE_VOLUME = 0.3f, MUFFLE_PITCH = 0.75f;

    private static final class Roofs {
        long version = Long.MIN_VALUE;
        int count = -1;
        final Long2IntOpenHashMap byColumn = new Long2IntOpenHashMap();

        Roofs() {
            byColumn.defaultReturnValue(NONE + 1);
        }

        boolean matches(ClientFields.Shell s) {
            return s.version() == version && s.count() == count;
        }

        void reset(ClientFields.Shell s) {
            version = s.version();
            count = s.count();
            byColumn.clear();
        }
    }

    private static final Map<BlockPos, Roofs> ROOFS = new HashMap<>();
    private static List<BlockEntity> weatherFields = List.of();
    private static Level listLevel;
    private static long listTick = Long.MIN_VALUE;

    private ClientWeather() {
    }

    static void remove(BlockPos pos) {
        ROOFS.remove(pos);
        weatherFields = List.of();
        listTick = Long.MIN_VALUE;
    }

    static void clear() {
        ROOFS.clear();
        weatherFields = List.of();
        listLevel = null;
        listTick = Long.MIN_VALUE;
    }

    public static void install() {
        com.en001.bulwark.core.WeatherCover.client = (level, pos) -> pos.getY() < roof(level, pos.getX(), pos.getZ());
    }

    public static int roof(Level level, int x, int z) {
        try {
            List<BlockEntity> list = weatherFields(level);
            if (list.isEmpty()) {
                return NONE;
            }
            int best = NONE;
            double cx = x + 0.5, cz = z + 0.5;
            for (BlockEntity be : list) {
                ClientFields.Shell shell = ClientFields.shell(be.getBlockPos());
                if (shell == null || shell.count() == 0) {
                    continue;
                }
                AABB wb = shell.bounds();
                if (cx < wb.minX || cx > wb.maxX || cz < wb.minZ || cz > wb.maxZ) {
                    continue;
                }
                Roofs r = ROOFS.computeIfAbsent(be.getBlockPos().immutable(), k -> new Roofs());
                if (!r.matches(shell)) {
                    r.reset(shell);
                }
                long key = BlockPos.asLong(x, 0, z);
                int y = r.byColumn.get(key);
                if (y == NONE + 1) {
                    y = computeRoof(be.getBlockPos(), shell, wb, cx, cz);
                    r.byColumn.put(key, y);
                }
                if (y > best) {
                    best = y;
                }
            }
            return best;
        } catch (Throwable t) {
            return NONE;
        }
    }

    private static int computeRoof(BlockPos o, ClientFields.Shell shell, AABB wb, double cx, double cz) {
        double top = wb.maxY + 1.0, drop = wb.maxY - wb.minY + 2.0;
        double t = ClientFields.firstEntering(shell, cx - o.getX(), top - o.getY(), cz - o.getZ(), 0, -drop, 0);
        return t <= 1.0 ? (int) Math.round(top - drop * t) : NONE;
    }

    private static List<BlockEntity> weatherFields(Level level) {
        long now = level.getGameTime();
        if (level == listLevel && now == listTick) {
            return weatherFields;
        }
        listLevel = level;
        listTick = now;
        List<BlockEntity> out = new ArrayList<>();
        for (BlockEntity be : ClientFields.active(level)) {
            CoreStatusPayload p = ClientCoreCache.get(be.getBlockPos());
            if (p != null && p.hasExtra(PassageRules.Extra.WEATHER.bit()) && !p.has(CoreStatusPayload.FLAG_ON_SHIP)) {
                out.add(be);
            }
        }
        if (out.isEmpty() && !ROOFS.isEmpty() && now % 200 == 0) {
            ROOFS.clear();
        }
        weatherFields = out;
        return out;
    }

    public static void onPlaySound(PlaySoundEvent event) {
        try {
            SoundInstance s = event.getSound();
            if (s == null || s instanceof Muffled || s instanceof TickableSoundInstance || s.isRelative() || !loud(s.getLocation())) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            Level level = mc.level;
            if (level == null || mc.gameRenderer == null) {
                return;
            }
            Vec3 ear = mc.gameRenderer.getMainCamera().getPosition();
            Vec3 src = new Vec3(s.getX(), s.getY(), s.getZ());
            for (BlockEntity be : ClientFields.active(level)) {
                CoreStatusPayload p = ClientCoreCache.get(be.getBlockPos());
                if (p == null || !p.hasExtra(PassageRules.Extra.MUFFLE.bit())) {
                    continue;
                }
                if (inside(be, ear) && !inside(be, src)) {
                    event.setSound(new Muffled(s));
                    return;
                }
            }
        } catch (Throwable t) {
        }
    }

    static boolean loud(ResourceLocation id) {
        if (id == null) {
            return false;
        }
        String p = id.getPath();
        return p.contains("explo") || p.contains("blast") || p.contains("boom") || p.contains("thunder") || p.contains("detonat")
                || p.contains("cannon") || p.contains("artillery") || p.contains("shell_impact");
    }

    private static boolean inside(BlockEntity be, Vec3 p) {
        CoreStatusPayload st = ClientCoreCache.get(be.getBlockPos());
        if (st != null && st.has(CoreStatusPayload.FLAG_ON_SHIP)) {
            return false;
        }
        ClientFields.Shell shell = ClientFields.shell(be.getBlockPos());
        if (shell == null || shell.count() == 0) {
            return false;
        }
        AABB wb = shell.bounds();
        if (!wb.contains(p)) {
            return false;
        }
        BlockPos o = be.getBlockPos();
        double ox = p.x - o.getX(), oy = p.y - o.getY(), oz = p.z - o.getZ(), dy = wb.maxY - p.y + 1.0;
        double best = Double.MAX_VALUE;
        double ny = 0;
        for (int i = 0; i < shell.count(); i++) {
            double hit = ClientFields.rayTriangle(shell, i, ox, oy, oz, 0, dy, 0);
            if (hit >= 0 && hit <= 1 && hit < best) {
                best = hit;
                ny = shell.ny()[i];
            }
        }
        return best <= 1 && ny > 0;
    }

    private static final class Muffled implements SoundInstance {
        private final SoundInstance in;

        Muffled(SoundInstance in) {
            this.in = in;
        }

        @Override
        public ResourceLocation getLocation() {
            return in.getLocation();
        }

        @Override
        public WeighedSoundEvents resolve(SoundManager manager) {
            return in.resolve(manager);
        }

        @Override
        public net.minecraft.client.resources.sounds.Sound getSound() {
            return in.getSound();
        }

        @Override
        public SoundSource getSource() {
            return in.getSource();
        }

        @Override
        public boolean isLooping() {
            return in.isLooping();
        }

        @Override
        public boolean isRelative() {
            return in.isRelative();
        }

        @Override
        public int getDelay() {
            return in.getDelay();
        }

        @Override
        public float getVolume() {
            return in.getVolume() * MUFFLE_VOLUME;
        }

        @Override
        public float getPitch() {
            return in.getPitch() * MUFFLE_PITCH;
        }

        @Override
        public double getX() {
            return in.getX();
        }

        @Override
        public double getY() {
            return in.getY();
        }

        @Override
        public double getZ() {
            return in.getZ();
        }

        @Override
        public Attenuation getAttenuation() {
            return in.getAttenuation();
        }

        @Override
        public boolean canStartSilent() {
            return in.canStartSilent();
        }

        @Override
        public boolean canPlaySound() {
            return in.canPlaySound();
        }
    }
}
