package com.en001.bulwark.core;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnergyBudgetTest {
    @Test
    void budgetFollowsTheIntakeAndTheStoreFill() {
        assertEquals(150, EnergyBudget.budget(100, 1.0, 0.5, 1.0), 1e-9);
        assertEquals(100, EnergyBudget.budget(100, 0.5, 0.5, 1.0), 1e-9);
        assertEquals(50, EnergyBudget.budget(100, 0.0, 0.5, 1.0), 1e-9);
        assertEquals(0, EnergyBudget.budget(0, 1.0, 0.5, 1.0), 1e-9);
        assertEquals(0, EnergyBudget.budget(Double.NaN, 1.0, 0.5, 1.0), 1e-9);
        assertEquals(200, EnergyBudget.budget(100, 9.0, 0.5, 1.0), 1e-9);
    }

    @Test
    void powerForFitsTheBudgetAndRoundsDown() {
        assertEquals(2.0, EnergyBudget.powerFor(450, 100, 50, 2.0, 0.5, 3.0), 1e-9);
        double p = EnergyBudget.powerFor(440, 100, 50, 2.0, 0.5, 3.0);
        assertEquals(1.95, p, 1e-9);
        assertTrue(100 * p * p + 50 <= 440);
        assertEquals(1.0, EnergyBudget.powerFor(1e9, 100, 50, 2.0, 0.5, 1.0), 1e-9);
        assertEquals(0.5, EnergyBudget.powerFor(10, 100, 50, 2.0, 0.5, 3.0), 1e-9);
        assertEquals(0.5, EnergyBudget.powerFor(0, 100, 50, 2.0, 0.5, 3.0), 1e-9);
        assertEquals(3.0, EnergyBudget.powerFor(10, 0, 50, 2.0, 0.5, 3.0), 1e-9);
    }

    @Test
    void reserveSecondsIsHowLongTheStoreLasts() {
        assertTrue(Double.isInfinite(EnergyBudget.reserveSeconds(1000, 100, 100)));
        assertTrue(Double.isInfinite(EnergyBudget.reserveSeconds(1000, 100, 200)));
        assertEquals(1.0, EnergyBudget.reserveSeconds(1000, 100, 50), 1e-9);
        assertEquals(0.0, EnergyBudget.reserveSeconds(0, 100, 50), 1e-9);
    }

    @Test
    void sidesAreDroppedInOrderAndNeverFore() {
        int mask = 0;
        int[] order = new int[5];
        for (int i = 0; i < 5; i++) {
            int s = EnergyBudget.nextSideToDrop(mask, 0);
            order[i] = s;
            mask |= 1 << s;
        }
        assertEquals(SectorModel.VENTRAL, order[0]);
        assertEquals(SectorModel.AFT, order[1]);
        assertEquals(-1, EnergyBudget.nextSideToDrop(mask, 0));
        assertEquals(0, mask & (1 << SectorModel.FORE));
        assertEquals(SectorModel.STARBOARD, EnergyBudget.lastDroppedSide(mask));
        assertEquals(SectorModel.AFT, EnergyBudget.nextSideToDrop(0, 1 << SectorModel.VENTRAL));
        assertEquals(1.0, EnergyBudget.heldShare(0), 1e-9);
        assertEquals(4.0 / 6.0, EnergyBudget.heldShare((1 << SectorModel.VENTRAL) | (1 << SectorModel.AFT)), 1e-9);
    }

    @Test
    void pulseFloorBelongsToTheOtherUse() {
        assertEquals(0, EnergyBudget.pulseFloor(EnergyBudget.PulsePriority.BALANCED, EnergyBudget.PulseUse.REGEN, 1000, 0.3), 1e-9);
        assertEquals(0, EnergyBudget.pulseFloor(EnergyBudget.PulsePriority.BALANCED, EnergyBudget.PulseUse.ACTION, 1000, 0.3), 1e-9);
        assertEquals(300, EnergyBudget.pulseFloor(EnergyBudget.PulsePriority.REGENERATION, EnergyBudget.PulseUse.ACTION, 1000, 0.3), 1e-9);
        assertEquals(0, EnergyBudget.pulseFloor(EnergyBudget.PulsePriority.REGENERATION, EnergyBudget.PulseUse.REGEN, 1000, 0.3), 1e-9);
        assertEquals(300, EnergyBudget.pulseFloor(EnergyBudget.PulsePriority.DEFENSE, EnergyBudget.PulseUse.REGEN, 1000, 0.3), 1e-9);
        assertEquals(0, EnergyBudget.pulseFloor(EnergyBudget.PulsePriority.DEFENSE, EnergyBudget.PulseUse.ACTION, 1000, 0.3), 1e-9);
    }

    @Test
    void parsingIsLenientAndFallsBack() {
        assertEquals(EnergyBudget.Brownout.SHRINK, EnergyBudget.Brownout.parse(" Shrink ", null));
        assertNull(EnergyBudget.Brownout.parse("nope", null));
        assertEquals(EnergyBudget.Brownout.WEAKEN, EnergyBudget.Brownout.parse(null, EnergyBudget.Brownout.WEAKEN));
        assertEquals(EnergyBudget.PulsePriority.DEFENSE, EnergyBudget.PulsePriority.parse("defense", null));
    }

    @Test
    void shrinkDrawFollowsTheArea() {
        double d = EnergyBudget.shrinkDraw(0.5, 100, 40, 1.25);
        assertEquals(100 * Math.pow(0.25, 1.25) + 10, d, 1e-9);
        assertEquals(140, EnergyBudget.shrinkDraw(1.0, 100, 40, 1.25), 1e-9);
    }

    @Test
    void policyAndPrioritySurviveSaveAndLoad() {
        CoreAssembly a = new CoreAssembly();
        assertFalse(a.brownoutSet());
        a.setBrownout(EnergyBudget.Brownout.SECTORS);
        a.setPulsePriority(EnergyBudget.PulsePriority.DEFENSE);
        CompoundTag t = a.save();
        CoreAssembly b = new CoreAssembly();
        b.load(t);
        assertTrue(b.brownoutSet());
        assertEquals(EnergyBudget.Brownout.SECTORS, b.brownout());
        assertEquals(EnergyBudget.PulsePriority.DEFENSE, b.pulsePriority());
        CoreAssembly c = new CoreAssembly();
        CoreAssembly d = new CoreAssembly();
        d.load(c.save());
        assertFalse(d.brownoutSet());
        assertEquals(EnergyBudget.PulsePriority.BALANCED, d.pulsePriority());
    }

    @Test
    void busAttenuationRewardsCompactBuilds() {
        assertEquals(1.0, CoreAssembly.busTransfer(0, 0.005, 0.5), 1e-9);
        assertEquals(0.99, CoreAssembly.busTransfer(2, 0.005, 0.5), 1e-9);
        assertEquals(0.5, CoreAssembly.busTransfer(1000, 0.005, 0.5), 1e-9);
        assertEquals(1.0, CoreAssembly.busTransfer(-3, 0.005, 0.5), 1e-9);
    }

    @Test
    void flywheelDischargeIsCappedPerTick() {
        CoreAssembly a = new CoreAssembly();
        assertEquals(2000, a.dischargeLimit(), 1e-9);
    }

    @Test
    void portIntakeCountsTowardTheMeasuredIntakeAndTheStoreIsNeverCut() {
        CoreAssembly a = new CoreAssembly();
        int got = a.acceptFe(500, false, false, 100);
        assertEquals(500, got);
        assertEquals(500, a.feStored(), 1e-9);
        a.setPower(0.5);
        assertEquals(500, a.feStored(), 1e-9);
    }
}
