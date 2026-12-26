package com.en001.bulwark.client.block;

import com.en001.bulwark.content.module.MachineMotion;
import com.en001.bulwark.shape.ShapeSpec;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HologramFitTest {
    private static final List<ShapeSpec> SHAPES = List.of(
            ShapeSpec.sphere(3, 4, -2, 24),
            ShapeSpec.dome(0, 0, 0, 8),
            ShapeSpec.capsule(0, 2, 0, new double[]{1, 0, 0}, 30, 12),
            ShapeSpec.roundedBox(0, 5, 0, 40, 10, 25, 3),
            ShapeSpec.band(0, 0, 0, 16, 6),
            ShapeSpec.cap(0, 0, 0, 20, new double[]{0, 0, -1}, Math.toRadians(60)),
            ShapeSpec.wall(0, 4, -10, new double[]{0, 0, -1}, 12, 6),
            ShapeSpec.cone(0, 0, 0, new double[]{0, 0, -1}, 30, 10),
            ShapeSpec.sphere(0, 0, 0, 20).withInner(0.7));

    @Test
    void fitsBudgetAndVolume() {
        for (ShapeSpec s : SHAPES) {
            HologramFit f = HologramFit.of(s);
            assertTrue(f.triangles > 0, s.kind() + " has triangles");
            assertTrue(f.triangles <= HologramFit.MAX_TRIANGLES, s.kind() + " within budget: " + f.triangles);
            assertEquals(f.triangles * 3, f.x.length);
            assertEquals(f.triangles, f.shade.length);
            double minX = 9, maxX = -9, minZ = 9, maxZ = -9;
            for (int i = 0; i < f.x.length; i++) {
                double tol = 1.0e-3;
                assertTrue(Math.abs(f.x[i] - HologramFit.CX) <= HologramFit.RADIUS + tol, s.kind() + " x inside");
                assertTrue(Math.abs(f.y[i] - HologramFit.CY) <= HologramFit.RADIUS + tol, s.kind() + " y inside");
                assertTrue(Math.abs(f.z[i] - HologramFit.CZ) <= HologramFit.RADIUS + tol, s.kind() + " z inside");
                minX = Math.min(minX, f.x[i]);
                maxX = Math.max(maxX, f.x[i]);
                minZ = Math.min(minZ, f.z[i]);
                maxZ = Math.max(maxZ, f.z[i]);
            }
            double ext = Math.max(maxX - minX, Math.max(maxZ - minZ, f.maxY - f.minY));
            assertTrue(ext > HologramFit.RADIUS * 1.6, s.kind() + " fills the hologram: " + ext);
            for (float sh : f.shade) {
                assertTrue(sh >= 0.35f && sh <= 1f);
            }
            assertTrue(f.minY >= 0.99f, s.kind() + " clears the board: " + f.minY);
        }
    }

    @Test
    void dumpReferenceMeshes() throws IOException {
        Path dir = Path.of("build", "reports", "hologram");
        Files.createDirectories(dir);
        for (ShapeSpec s : SHAPES) {
            HologramFit f = HologramFit.of(s);
            StringBuilder b = new StringBuilder("{\"kind\":\"").append(s.kind().id()).append("\",\"inner\":")
                    .append(s.inner() > 0).append(",\"triangles\":").append(f.triangles).append(",\"v\":[");
            for (int i = 0; i < f.x.length; i++) {
                b.append(i > 0 ? "," : "").append(f.x[i]).append(',').append(f.y[i]).append(',').append(f.z[i]);
            }
            b.append("],\"shade\":[");
            for (int t = 0; t < f.triangles; t++) {
                b.append(t > 0 ? "," : "").append(f.shade[t]);
            }
            b.append("]}");
            Files.writeString(dir.resolve(s.kind().id() + (s.inner() > 0 ? "_layered" : "") + ".json"), b, StandardCharsets.UTF_8);
        }
    }

    @Test
    void scaleIsUniformAndCentred() {
        assertEquals(HologramFit.RADIUS / 5.0, HologramFit.scale(new double[]{-5, 0, -1, 5, 2, 1}), 1e-12);
        assertEquals(1.0, HologramFit.scale(new double[]{0, 0, 0, 0, 0, 0}), 1e-12);
    }

    @Test
    void flywheelSpinsUpAndRunsDown() {
        float target = 4 * MachineMotion.RING_SPEED_PER_LEVEL;
        float v = 0;
        for (int i = 0; i < 400; i++) {
            float before = v;
            v = MachineMotion.spin(v, target, 1);
            assertTrue(v >= before && v <= target + 1e-4f, "spins up monotonically");
        }
        assertEquals(target, v, 0.01f);
        float half = MachineMotion.spin(target, 0, MachineMotion.RING_SPIN_TICKS);
        assertEquals(target / Math.E, half, 0.01f, "one time constant later about 37 % is left");
        for (int i = 0; i < 2000 && v > 0; i++) {
            v = MachineMotion.spin(v, 0, 1);
        }
        assertEquals(0f, v, "comes to a full stop at zero charge");
        assertEquals(0f, MachineMotion.spin(0, 0, 5));
    }

    @Test
    void dishSlewsTheShortWay() {
        assertEquals(10f, MachineMotion.slew(0, 90, 10), 1e-4);
        assertEquals(90f, MachineMotion.slew(85, 90, 10), 1e-4);
        assertEquals(-175f, MachineMotion.slew(175, -170, 10), 1e-4, "crosses 180 instead of going round");
        assertEquals(0f, MachineMotion.slew(0, 0, 10), 1e-4);
        assertEquals(170f, MachineMotion.wrap(-190), 1e-4);
        assertEquals(180f, MachineMotion.wrap(-180), 1e-4);
    }

    @Test
    void dishYawPointsAtTheTarget() {
        assertEquals(0, MachineMotion.dishYaw(0, -5), 1e-9);
        assertEquals(90, MachineMotion.dishYaw(-5, 0), 1e-9);
        assertEquals(-90, MachineMotion.dishYaw(5, 0), 1e-9);
        assertEquals(180, Math.abs(MachineMotion.dishYaw(0, 5)), 1e-9);
        double a = Math.toRadians(MachineMotion.dishYaw(3, 4));
        assertEquals(3 / 5.0, -Math.sin(a), 1e-9);
        assertEquals(4 / 5.0, -Math.cos(a), 1e-9);
        assertEquals(0, MachineMotion.dishYaw(0, 0), 1e-9);
    }

    @Test
    void modulatorDialsShowTheChannel() {
        assertEquals(-1, MachineMotion.dialDetent(""));
        assertEquals(-1, MachineMotion.dialDetent(null));
        assertEquals(0f, MachineMotion.dialAngle(-1));
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (String id : List.of("minecraft:diamond", "minecraft:gold_ingot", "minecraft:redstone", "minecraft:emerald",
                "create:brass_ingot", "minecraft:iron_ingot", "minecraft:lapis_lazuli", "minecraft:quartz")) {
            int d = MachineMotion.dialDetent(id);
            assertTrue(d >= 0 && d < MachineMotion.DIAL_DETENTS, id);
            assertEquals(d, MachineMotion.dialDetent(new String(id)), "same item, same detent");
            float a = MachineMotion.dialAngle(d);
            assertTrue(a >= 0 && a < 360);
            seen.add(d);
        }
        assertTrue(seen.size() >= 4, "common channel items spread over the dial: " + seen);
    }
}
