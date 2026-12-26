package com.en001.bulwark.client.sound;

import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.registry.BulwarkSounds;
import com.en001.bulwark.shape.PerkAbility;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FieldHum {
    private static final double RANGE = 26.0;
    private static final int MAX_LOOPS = 4;
    private static final int MIN_STAY = 40;
    private static final Map<BlockPos, Voice> VOICES = new HashMap<>();
    private static final Map<BlockPos, FieldMood> MOODS = new HashMap<>();

    private record Voice(HumLoop loop, long since) {
    }

    private FieldHum() {
    }

    public static void onClientTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            VOICES.values().forEach(v -> v.loop.cut());
            VOICES.clear();
            MOODS.clear();
            return;
        }
        long now = mc.level.getGameTime();
        if (mc.isPaused() || now % 5 != 0) {
            return;
        }
        double gain = BulwarkClientConfig.d(BulwarkClientConfig.HUM_VOLUME, 1.0);
        Vec3 me = mc.player.position();
        List<Map.Entry<CoreStatusPayload, Double>> near = new ArrayList<>();
        Set<BlockPos> heard = new HashSet<>();
        for (CoreStatusPayload p : ClientCoreCache.all()) {
            CoreState state = CoreState.byId(p.state());
            if (!p.bulwark() || !state.projecting()) {
                continue;
            }
            double d = WorldPos.of(mc.level, Vec3.atCenterOf(p.pos())).distanceToSqr(me);
            if (d <= RANGE * RANGE) {
                near.add(Map.entry(p, d));
                heard.add(p.pos().immutable());
                MOODS.computeIfAbsent(p.pos().immutable(), k -> new FieldMood())
                        .step(p.integrity(), p.maxIntegrity(), state == CoreState.CRITICAL, now);
            }
        }
        MOODS.keySet().retainAll(heard);
        heard.clear();
        near.sort(Comparator.comparingDouble(Map.Entry::getValue));
        for (int i = 0; gain > 0 && i < Math.min(MAX_LOOPS, near.size()); i++) {
            CoreStatusPayload p = near.get(i).getKey();
            BlockPos pos = p.pos().immutable();
            heard.add(pos);
            Voice v = VOICES.get(pos);
            if (v != null && !v.loop.alive()) {
                v = null;
            }
            boolean climbing = MOODS.get(pos).climbing(now);
            SoundEvent loop = loopFor(p, climbing);
            if (v == null || v.loop.event != loop && now - v.since >= MIN_STAY) {
                if (v != null) {
                    v.loop.leave();
                }
                v = new Voice(new HumLoop(loop, pos), now);
                VOICES.put(pos, v);
                steer(v.loop, p, climbing, gain, now);
                mc.getSoundManager().play(v.loop);
            } else {
                steer(v.loop, p, climbing, gain, now);
            }
        }
        VOICES.entrySet().removeIf(en -> {
            if (!heard.contains(en.getKey())) {
                en.getValue().loop.leave();
                return true;
            }
            return false;
        });
    }

    public static boolean alarming(BlockPos core) {
        FieldMood mood = MOODS.get(core);
        Minecraft mc = Minecraft.getInstance();
        return mood == null || mc.level == null || mood.alarming(mc.level.getGameTime());
    }

    private static SoundEvent loopFor(CoreStatusPayload p, boolean climbing) {
        return switch (climbing ? CoreState.ONLINE : CoreState.byId(p.state())) {
            case STRAINED -> BulwarkSounds.FIELD_HUM_STRAINED.get();
            case CRITICAL -> BulwarkSounds.FIELD_HUM_CRITICAL.get();
            default -> BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse(ShapeVoice.of(p).hum()));
        };
    }

    private static void steer(HumLoop loop, CoreStatusPayload p, boolean climbing, double gain, long now) {
        CoreState state = climbing ? CoreState.COLD_START : CoreState.byId(p.state());
        float f = p.maxIntegrity() > 0 ? Math.max(0f, Math.min(1f, p.integrity() / p.maxIntegrity())) : 1f;
        float volume = 0.18f + 0.18f * f, pitch = 0.94f + 0.06f * f;
        switch (state) {
            case COLD_START -> {
                volume = 0.12f + 0.2f * f;
                pitch = 0.8f + 0.2f * f;
            }
            case STRAINED -> volume = 0.3f;
            case CRITICAL -> {
                volume = 0.34f;
                pitch = 0.95f + 0.02f * (float) Math.sin(now * 0.12);
            }
            default -> {
            }
        }
        if (p.perk() == PerkAbility.SILENT) {
            volume *= 1f - 0.7f * Math.max(0f, Math.min(1f, p.classInfo().perkCharge()));
        }
        loop.want((float) (volume * gain), pitch);
    }
}
