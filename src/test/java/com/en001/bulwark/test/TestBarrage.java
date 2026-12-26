package com.en001.bulwark.test;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class TestBarrage {
    private static final List<Volley> ACTIVE = new ArrayList<>();

    private TestBarrage() {
    }

    private static final class Volley {
        final ServerLevel level;
        final Entity owner;
        final Supplier<Vec3> origin;
        final Vec3 target;
        final double speed;
        final int perTick;
        int remaining;
        int fired;
        boolean paused;

        Volley(ServerLevel level, Entity owner, Supplier<Vec3> origin, Vec3 target, double speed, int perTick, int count) {
            this.level = level;
            this.owner = owner;
            this.origin = origin;
            this.target = target;
            this.speed = speed;
            this.perTick = perTick;
            this.remaining = count;
        }
    }

    public static Object arrows(ServerLevel level, Supplier<Vec3> origin, Vec3 target, double speed, int perTick, int count) {
        return arrows(level, null, origin, target, speed, perTick, count);
    }

    public static Object arrows(ServerLevel level, Entity owner, Supplier<Vec3> origin, Vec3 target, double speed, int perTick,
                                int count) {
        Volley v = new Volley(level, owner, origin, target, speed, perTick, count);
        synchronized (ACTIVE) {
            ACTIVE.add(v);
        }
        return v;
    }

    public static void setPaused(Object handle, boolean paused) {
        if (handle instanceof Volley v) {
            v.paused = paused;
        }
    }

    public static void stop(Object handle) {
        if (handle instanceof Volley v) {
            v.remaining = 0;
        }
    }

    public static int fired(Object handle) {
        return handle instanceof Volley v ? v.fired : 0;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        synchronized (ACTIVE) {
            if (ACTIVE.isEmpty()) {
                return;
            }
            ACTIVE.removeIf(v -> v.remaining <= 0);
            for (Volley v : ACTIVE) {
                if (v.paused) {
                    continue;
                }
                for (int i = 0; i < v.perTick && v.remaining > 0; i++) {
                    Vec3 o = v.origin.get();
                    Vec3 dir = v.target.subtract(o);
                    Arrow a = new Arrow(v.level, o.x, o.y, o.z, new ItemStack(Items.ARROW), null);
                    a.setOwner(v.owner);
                    a.pickup = AbstractArrow.Pickup.DISALLOWED;
                    a.shoot(dir.x, dir.y, dir.z, (float) v.speed, 0.0f);
                    v.level.addFreshEntity(a);
                    v.remaining--;
                    v.fired++;
                }
            }
        }
    }
}
