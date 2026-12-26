package com.en001.bulwark.client.sound;

import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class MachineHum {
    private static final double RANGE = 17.0;
    static final int MAX_LOOPS = 3;
    private static final int GONE = 6;
    private static final Map<BlockPos, Machine> RUNNING = new HashMap<>();

    private static final class Machine {
        private SoundEvent event;
        private float volume, pitch;
        private long seen;
        private HumLoop loop;
    }

    private MachineHum() {
    }

    public static void run(BlockEntity be, SoundEvent loop, float load) {
        if (be.getLevel() == null || !be.getLevel().isClientSide) {
            return;
        }
        float l = Math.max(0f, Math.min(1f, load));
        Machine m = RUNNING.computeIfAbsent(be.getBlockPos().immutable(), p -> new Machine());
        m.event = loop;
        m.volume = 0.16f + 0.2f * l;
        m.pitch = 0.88f + 0.2f * l;
        m.seen = be.getLevel().getGameTime();
    }

    public static void onClientTick(ClientTickEvent.Post e) {
        if (RUNNING.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            RUNNING.values().forEach(m -> {
                if (m.loop != null) {
                    m.loop.cut();
                }
            });
            RUNNING.clear();
            return;
        }
        long now = mc.level.getGameTime();
        if (mc.isPaused() || now % 5 != 0) {
            return;
        }
        float gain = (float) BulwarkClientConfig.d(BulwarkClientConfig.HUM_VOLUME, 1.0);
        Vec3 me = mc.player.position();
        List<Map.Entry<BlockPos, Double>> near = new ArrayList<>();
        RUNNING.entrySet().removeIf(en -> {
            if (Math.abs(now - en.getValue().seen) > GONE) {
                quiet(en.getValue());
                return true;
            }
            double d = WorldPos.of(mc.level, Vec3.atCenterOf(en.getKey())).distanceToSqr(me);
            if (gain > 0 && d <= RANGE * RANGE) {
                near.add(Map.entry(en.getKey(), d));
            } else {
                quiet(en.getValue());
            }
            return false;
        });
        near.sort(Comparator.comparingDouble(Map.Entry::getValue));
        for (int i = 0; i < near.size(); i++) {
            Machine m = RUNNING.get(near.get(i).getKey());
            if (i >= MAX_LOOPS) {
                quiet(m);
                continue;
            }
            if (m.loop != null && (m.loop.event != m.event || !m.loop.alive())) {
                quiet(m);
            }
            boolean fresh = m.loop == null;
            if (fresh) {
                m.loop = new HumLoop(m.event, near.get(i).getKey());
            }
            m.loop.want(m.volume * gain, m.pitch);
            if (fresh) {
                mc.getSoundManager().play(m.loop);
            }
        }
    }

    private static void quiet(Machine m) {
        if (m.loop != null) {
            m.loop.leave();
            m.loop = null;
        }
    }
}
