package com.en001.bulwark.client;

import com.en001.bulwark.network.ShotCaughtPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

public final class ClientShots {
    static final long HOLD_NANOS = TimeUnit.SECONDS.toNanos(15);
    private static final Holds<Entity> HELD = new Holds<>(System::nanoTime);

    private ClientShots() {
    }

    public static void caught(ShotCaughtPayload shot) {
        ClientLevel level = Minecraft.getInstance().level;
        Entity entity = level == null ? null : level.getEntity(shot.entityId());
        if (entity == null || !Double.isFinite(shot.x()) || !Double.isFinite(shot.y()) || !Double.isFinite(shot.z())) {
            return;
        }
        Vec3 at = new Vec3(shot.x(), shot.y(), shot.z());
        HELD.put(entity, at);
        pin(entity, at);
        for (int i = 0; i < 12; i++) {
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, shot.x(), shot.y(), shot.z(),
                    level.random.nextGaussian() * 0.5, level.random.nextGaussian() * 0.5, level.random.nextGaussian() * 0.5);
        }
    }

    public static void onEntityTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            Vec3 at = HELD.position(entity);
            if (at != null) {
                pin(entity, at);
                event.setCanceled(true);
            }
        }
    }

    public static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            HELD.remove(event.getEntity());
        }
    }

    public static void clear() {
        HELD.clear();
    }

    private static void pin(Entity entity, Vec3 at) {
        entity.setPos(at.x, at.y, at.z);
        entity.setOldPosAndRot();
        entity.setDeltaMovement(Vec3.ZERO);
    }

    static final class Holds<T> {
        private record Hold(Vec3 position, long started) {
        }

        private final Map<T, Hold> byEntity = new IdentityHashMap<>();
        private final LongSupplier clock;

        Holds(LongSupplier clock) {
            this.clock = clock;
        }

        void put(T entity, Vec3 position) {
            byEntity.put(entity, new Hold(position, clock.getAsLong()));
        }

        Vec3 position(T entity) {
            Hold hold = byEntity.get(entity);
            if (hold == null) {
                return null;
            }
            if (clock.getAsLong() - hold.started() >= HOLD_NANOS) {
                remove(entity);
                return null;
            }
            return hold.position();
        }

        void remove(T entity) {
            byEntity.remove(entity);
        }

        void clear() {
            byEntity.clear();
        }
    }
}
