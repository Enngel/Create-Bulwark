package com.en001.bulwark.client;

import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.GeneratorClass;
import com.en001.bulwark.network.CoreStatusPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ClientCoreCache {
    private static final Map<BlockPos, CoreStatusPayload> STATUS = new ConcurrentHashMap<>();
    private static final int SWEEP_TICKS = 20;
    private static final Set<BlockPos> EMPTY_BEFORE = new HashSet<>();
    private static int sweepClock;

    private ClientCoreCache() {
    }

    public static void put(CoreStatusPayload p) {
        CoreStatusPayload old = STATUS.put(p.pos(), p);
        if ((old != null && old.bulwark()) != p.bulwark()) {
            redrawSection(p.pos());
        }
        com.en001.bulwark.client.block.ModuleReactions.onStatus(p);
    }

    public static CoreStatusPayload get(BlockPos pos) {
        return pos == null ? null : STATUS.get(pos);
    }

    public static boolean matchesGenerator(CoreStatusPayload status, GeneratorClass cls) {
        return status != null && cls != null && status.generatorClass() == cls.ordinal();
    }

    public static boolean governs(BlockPos pos) {
        CoreStatusPayload p = get(pos);
        return p != null && p.bulwark();
    }

    private static void redrawSection(BlockPos pos) {
        try {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.levelRenderer != null && mc.level != null) {
                mc.levelRenderer.setSectionDirty(net.minecraft.core.SectionPos.blockToSectionCoord(pos.getX()),
                        net.minecraft.core.SectionPos.blockToSectionCoord(pos.getY()),
                        net.minecraft.core.SectionPos.blockToSectionCoord(pos.getZ()));
            }
        } catch (Throwable ignored) {
        }
    }

    public static java.util.Collection<CoreStatusPayload> all() {
        return STATUS.values();
    }

    public static void forgetProjection(CoreStatusPayload last) {
        CoreStatusPayload p = get(last.pos());
        if (p != null && p.generatorClass() == last.generatorClass() && p.shapeVersion() == last.shapeVersion()
                && !p.has(CoreStatusPayload.FLAG_ON_SHIP) && CoreState.byId(p.state()).projecting() && STATUS.remove(last.pos(), p)) {
            redrawSection(last.pos());
        }
    }

    static void sweep(Level level) {
        if (++sweepClock < SWEEP_TICKS) {
            return;
        }
        sweepClock = 0;
        EMPTY_BEFORE.retainAll(STATUS.keySet());
        for (BlockPos pos : STATUS.keySet()) {
            if (!level.isLoaded(pos) || level.getBlockEntity(pos) instanceof BulwarkCoreHolder) {
                EMPTY_BEFORE.remove(pos);
            } else if (!EMPTY_BEFORE.add(pos)) {
                EMPTY_BEFORE.remove(pos);
                STATUS.remove(pos);
                redrawSection(pos);
            }
        }
    }

    static void unload(ChunkPos chunk) {
        if (!STATUS.isEmpty()) {
            STATUS.keySet().removeIf(pos -> pos.getX() >> 4 == chunk.x && pos.getZ() >> 4 == chunk.z);
        }
    }

    public static void clear() {
        STATUS.clear();
        EMPTY_BEFORE.clear();
    }

    public static int tint(BlockPos pos, int baseColor, long gameTime) {
        CoreStatusPayload p = STATUS.get(pos);
        if (p == null || !p.bulwark()) {
            return baseColor;
        }
        CoreState state = CoreState.byId(p.state());
        int color;
        if (state == CoreState.COLD_START) {
            color = ((gameTime / 2) % 2 == 0) ? 0xBFD8E8 : 0x6F8899;
        } else if (!p.has(CoreStatusPayload.FLAG_POOL) || p.maxIntegrity() <= 0) {
            color = baseColor;
        } else {
            double f = Math.max(0, Math.min(1, p.integrity() / p.maxIntegrity()));
            if (f > 0.5) {
                color = lerp(0xF2C14E, 0x5FD3FF, (f - 0.5) / 0.5);
            } else if (f > 0.25) {
                color = lerp(0xFF7A2F, 0xF2C14E, (f - 0.25) / 0.25);
            } else {
                color = lerp(0xFF2D2D, 0xFF7A2F, f / 0.25);
                if ((gameTime / 3) % 2 == 0) {
                    color = scale(color, 0.55);
                }
            }
            if (p.resonance() > 0.05f) {
                color = lerp(color, 0xFFFFFF, Math.min(0.35, p.resonance() * 0.35));
            }
        }
        return color;
    }

    private static int lerp(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static int scale(int c, double k) {
        int r = (int) (((c >> 16) & 255) * k);
        int g = (int) (((c >> 8) & 255) * k);
        int b = (int) ((c & 255) * k);
        return (r << 16) | (g << 8) | b;
    }
}
