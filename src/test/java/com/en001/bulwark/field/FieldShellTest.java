package com.en001.bulwark.field;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldShellTest {
    private record Sphere(Vec3 c, double r) implements FieldShell {
        @Override
        public BlockPos generator() {
            return BlockPos.ZERO;
        }

        @Override
        public AABB bounds() {
            return new AABB(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r);
        }

        @Override
        public Optional<ShellHit> clip(Vec3 from, Vec3 to) {
            Vec3 d = to.subtract(from), m = from.subtract(c);
            double a = d.dot(d), b = m.dot(d), k = m.dot(m) - r * r, disc = b * b - a * k;
            if (a == 0 || disc < 0) {
                return Optional.empty();
            }
            double s = Math.sqrt(disc);
            for (double t : new double[]{(-b - s) / a, (-b + s) / a}) {
                if (t >= 0 && t <= 1) {
                    Vec3 p = from.add(d.scale(t));
                    Vec3 n = p.subtract(c).normalize();
                    return Optional.of(new ShellHit(p, n, p, n));
                }
            }
            return Optional.empty();
        }

        @Override
        public void allowThrough(int entityId, long gameTime) {
        }
    }

    private final Sphere sphere = new Sphere(new Vec3(0, 0, 0), 10);

    @Test
    void centreAndPointsNearTheShellAreInside() {
        assertTrue(sphere.contains(new Vec3(0, 0, 0)));
        assertTrue(sphere.contains(new Vec3(0, -9.5, 0)));
        assertTrue(sphere.contains(new Vec3(6, 6, 0)));
    }

    @Test
    void pointsOutsideTheShellButInsideItsBoxAreOutside() {
        assertFalse(sphere.contains(new Vec3(8, 8, 0)), "corner of the box, outside the sphere");
        assertFalse(sphere.contains(new Vec3(0, -9.99, 9)), "below the sphere's side");
    }

    @Test
    void pointsOutsideTheBoxAreOutside() {
        assertFalse(sphere.contains(new Vec3(0, 20, 0)));
        assertFalse(sphere.contains(new Vec3(11, 0, 0)));
    }
}
