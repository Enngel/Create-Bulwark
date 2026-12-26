package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeneratorClassTest {
    private static double dome(double r) {
        return 2.0 * Math.PI * r * r;
    }

    private static double classFe(GeneratorClass c, double area, double s, int m) {
        return GeneratorClass.upkeepFe(area, c.costAt(s, m));
    }

    private static final GeneratorClass[] LADDER = {GeneratorClass.SMALL, GeneratorClass.MEDIUM, GeneratorClass.BIG,
            GeneratorClass.LARGE, GeneratorClass.GIGANTIC};

    @Test
    void theGroundClassesFormALadder() {
        for (int i = 1; i < LADDER.length; i++) {
            GeneratorClass lo = LADDER[i - 1], hi = LADDER[i];
            String step = lo + " -> " + hi;
            assertTrue(hi.maxRadius() > lo.maxRadius(), step + " reach");
            assertTrue(hi.baseIntegrity() > lo.baseIntegrity(), step + " integrity");
            assertTrue(hi.maxStrength() >= lo.maxStrength(), step + " strength");
            assertTrue(hi.slots() > lo.slots(), step + " module slots");
            assertTrue(hi.bodyFeInput() > lo.bodyFeInput(), step + " body intake");
            assertTrue(hi.efficiency() < lo.efficiency(), step + " efficiency");
            assertTrue(hi.integrityAt(hi.maxStrength(), hi.slots()) > lo.integrityAt(lo.maxStrength(), lo.slots()),
                    step + " maximum integrity");
        }
    }

    @Test
    void upkeepGrowsWithTheShellSurfaceToThePowerOneAndAHalf() {
        assertEquals(6.0, GeneratorClass.upkeepFe(100, 1.0), 1e-9);
        assertEquals(6.0 * 8.0 * 0.5, GeneratorClass.upkeepFe(400, 0.5), 1e-9);
        assertEquals(GeneratorClass.MIN_UPKEEP_FE, GeneratorClass.upkeepFe(0.5, 1.0), 1e-9, "a tiny shell still pays the minimum");
        assertEquals(0.0, GeneratorClass.upkeepFe(0, 1.0), 1e-9);
        assertEquals(0.0, GeneratorClass.upkeepFe(Double.NaN, 1.0), 1e-9);
        assertEquals(8.0, GeneratorClass.upkeepFe(dome(16), 1.0) / GeneratorClass.upkeepFe(dome(8), 1.0), 1e-9,
                "twice the radius, eight times the FE");
    }

    @Test
    void anchorValuesMatchTheEnergyModelScript() {
        double small = classFe(GeneratorClass.SMALL, dome(8), 1, 0);
        assertEquals(38.7, small, 0.05);
        assertEquals(85.2, GeneratorClass.SMALL.peakDraw(small), 0.05);
        assertTrue(48_000 / small / 20 >= 45, "one coal lasts at least 45 s");
        assertTrue(GeneratorClass.SMALL.peakDraw(small) <= 240, "furnace fuel alone covers its peak draw");
        GeneratorClass g = GeneratorClass.GIGANTIC;
        double max = classFe(g, dome(g.maxRadius()), g.maxStrength(), g.slots());
        assertEquals(354.5e6, max, 0.05e6);
        assertTrue(max > 1.0e8 && max < 1.0e9, "reactor scale");
    }

    @Test
    void eachBodyIntakeCoversItsDefaultFieldAndPortsCoverTheRest() {
        for (GeneratorClass c : LADDER) {
            double peak = c.peakDraw(classFe(c, dome(c.defaultRadius()), 1, 0));
            assertTrue(c.bodyFeInput() >= 2 * peak, c + " body " + c.bodyFeInput() + " < 2 x " + peak);
            double maxPeak = c.peakDraw(classFe(c, dome(c.maxRadius()), c.maxStrength(), c.slots()));
            assertTrue(c.bodyFeInput() + 64.0 * 100_000_000 >= maxPeak, c + " cannot be paid through 64 ports");
        }
    }

    @Test
    void recoveringTheWholePoolCostsThirtySecondsOfUpkeep() {
        double upkeep = 500, pool = 12_000;
        assertEquals(GeneratorClass.RECOVERY_SECONDS * 20 * upkeep, GeneratorClass.recoveryFePerPoint(upkeep, pool) * pool, 1e-6);
        assertEquals(0.0, GeneratorClass.recoveryFePerPoint(0, pool), 1e-9);
        assertEquals(0.0, GeneratorClass.recoveryFePerPoint(upkeep, 0), 1e-9);
        assertEquals(upkeep * (1 + 0.3 * 4.0), GeneratorClass.SMALL.peakDraw(upkeep), 1e-9);
        assertEquals(upkeep * (1 + 0.3 * 1.5), GeneratorClass.GIGANTIC.peakDraw(upkeep), 1e-9);
    }

    @Test
    void theSameFieldCostsLessOnAHigherClass() {
        double a = dome(48);
        for (int i = 1; i < LADDER.length; i++) {
            assertTrue(classFe(LADDER[i], a, 1, 0) < classFe(LADDER[i - 1], a, 1, 0), LADDER[i] + " vs " + LADDER[i - 1]);
        }
    }

    @Test
    void costGrowsWithStrengthFasterThanIntegrity() {
        GeneratorClass c = GeneratorClass.LARGE;
        assertEquals(12.0 * 32_000, c.integrityAt(12, 0), 1e-6);
        assertEquals(Math.pow(12, 1.5), c.costAt(12, 0) / c.costAt(1, 0), 1e-9);
        assertEquals(2.0, c.costAt(1, 16) / c.costAt(1, 0), 1e-9, "16 matrices double the cost");
    }

    @Test
    void clampsRadiusAndStrengthToTheClass() {
        GeneratorClass m = GeneratorClass.MEDIUM;
        assertEquals(8.0, m.clampRadius(2));
        assertEquals(96.0, m.clampRadius(500));
        assertEquals(m.defaultRadius(), m.clampRadius(Double.NaN));
        assertEquals(5.0, m.clampStrength(9));
        assertEquals(GeneratorClass.MIN_STRENGTH, m.clampStrength(0.1));
    }

    @Test
    void hullStrengthNeedsHardwareThatGrowsWithTheShip() {
        GeneratorClass h = GeneratorClass.HULL;
        assertEquals(2, GeneratorClass.hardwareFor(3, 400));
        assertEquals(19, GeneratorClass.hardwareFor(20, 400));
        assertEquals(20, GeneratorClass.hardwareFor(3, 4_000));
        assertEquals(190, GeneratorClass.hardwareFor(20, 4_000));
        assertEquals(0, GeneratorClass.hardwareFor(1, 4_000), "x1 needs none");
        assertEquals(1.0, h.strengthCap(0, 4_000), 1e-9, "no hardware: x1");
        assertEquals(3.0, h.strengthCap(20, 4_000), 1e-9);
        assertEquals(20.0, h.strengthCap(10_000, 400), 1e-9, "never past the class maximum");
        assertTrue(h.strengthCap(20, 8_000) < h.strengthCap(20, 4_000), "a bigger ship lowers its own maximum");
        assertEquals(GeneratorClass.GIGANTIC.maxStrength(), GeneratorClass.GIGANTIC.strengthCap(0, 1e6), 1e-9,
                "ground classes are not limited by hardware");
        assertEquals(1.0, h.clampRadius(0), 1e-9, "a ground field is never under 1 block");
    }

    @Test
    void footprintsMatchTheTable() {
        assertEquals(1, GeneratorClass.SMALL.footprint().parts().size() + 1);
        assertEquals(2, GeneratorClass.MEDIUM.footprint().parts().size() + 1);
        assertEquals(18, GeneratorClass.BIG.footprint().parts().size() + 1);
        assertEquals(27, GeneratorClass.LARGE.footprint().parts().size() + 1);
        assertEquals(75, GeneratorClass.GIGANTIC.footprint().parts().size() + 1);
        for (GeneratorClass c : GeneratorClass.values()) {
            GeneratorClass.Footprint f = c.footprint();
            for (net.minecraft.core.BlockPos off : f.parts()) {
                net.minecraft.core.Direction d = GeneratorClass.Footprint.stepToMain(off.getX(), off.getY(), off.getZ());
                net.minecraft.core.BlockPos next = off.relative(d);
                assertTrue(f.contains(next.getX(), next.getY(), next.getZ()), c + " " + off);
                assertTrue(next.distManhattan(net.minecraft.core.BlockPos.ZERO) < off.distManhattan(net.minecraft.core.BlockPos.ZERO), c + " " + off);
            }
        }
    }
}
