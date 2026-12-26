package com.en001.bulwark.field;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public interface FieldShell {
    BlockPos generator();

    AABB bounds();

    Optional<ShellHit> clip(Vec3 from, Vec3 to);

    default Optional<ShellHit> clipInstant(Vec3 from, Vec3 to) {
        return clip(from, to);
    }

    void allowThrough(int entityId, long gameTime);

    default boolean contains(Vec3 p) {
        AABB b = bounds();
        if (b == null || !b.inflate(0.01).contains(p)) {
            return false;
        }
        return clipInstant(p, new Vec3(p.x, b.maxY + 1.0, p.z)).map(h -> h.normal() != null && h.normal().y > 0).orElse(false);
    }
}
