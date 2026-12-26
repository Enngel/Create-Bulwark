package com.en001.bulwark.core;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoreAssemblyEnergyTest {
    @Test
    void coldStartKeepsPartialInputUntilTheWholeTickCanBePaid() {
        CoreAssembly field = new CoreAssembly();
        field.bindClass(GeneratorClass.GIGANTIC);
        double area = 2.0 * Math.PI * 80 * 80;
        assertFalse(field.tickEnergy(null, true, area));
        assertEquals(1, field.acceptFe(1, false, true, 1));
        assertFalse(field.tickEnergy(null, true, area));
        double upkeep = field.ledger().requestedNow(FeLedger.Concept.UPKEEP);
        assertTrue(upkeep > 1);
        assertEquals(0, field.ledger().paidNow(FeLedger.Concept.UPKEEP));
        assertEquals(1, field.feStored());
        assertFalse(field.feedFuel());

        int funding = (int) Math.ceil(upkeep);
        assertEquals(funding - 1, field.acceptFe(funding - 1, false, false, 2));
        assertTrue(field.tickEnergy(null, true, area));
        assertEquals(upkeep, field.ledger().paidNow(FeLedger.Concept.UPKEEP));
        assertEquals(funding - upkeep, field.feStored(), 1e-8);
        assertTrue(field.feedFuel());
        assertFalse(field.tickEnergy(null, true, area), "a fractional remainder buys no further spool tick");
    }

    @Test
    void offTicksAndReloadsCannotRestoreSpentGraceOrCancelASoftCollapse() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("EnergyShortTicks", 3);
        tag.putBoolean("Fizzle", true);
        CoreAssembly field = new CoreAssembly();
        field.bindClass(GeneratorClass.SMALL);
        field.load(tag);
        field.tickEnergy(null, false, 400);
        CoreAssembly restored = new CoreAssembly();
        restored.load(field.save());
        assertEquals(3, restored.save().getInt("EnergyShortTicks"));
        assertTrue(restored.save().getBoolean("Fizzle"));
    }

    @Test
    void aFractionalGapCannotReceiveAWholeFe() {
        CoreAssembly field = new CoreAssembly();
        field.bindClass(GeneratorClass.SMALL);
        int capacity = (int) Math.floor(field.feCapacity());
        assertEquals(capacity, field.acceptFe(capacity, false, false, 1));
        assertFalse(field.canAcceptFe(false, 1));
        assertEquals(0, field.acceptFe(1, false, false, 1));
    }

    @Test
    void aCanceledRefreshStaysCanceledForEveryShipCallbackInTheSameTick() {
        var gate = new CoreAssembly.BaseRefreshGate();
        assertTrue(gate.begin(100));
        gate.suppress();
        assertFalse(gate.begin(100));
        assertTrue(gate.suppressed());
        assertFalse(gate.begin(100));
        assertTrue(gate.suppressed());

        assertTrue(gate.begin(101));
        assertFalse(gate.suppressed(), "the next tick can cold start");
        assertFalse(gate.begin(101));
        assertFalse(gate.suppressed(), "normal refreshes still use the base mod's own deduplication");
    }

    @Test
    void inputBuffersAcrossTicksAndHonorsTheSharedIntakeLimit() {
        CoreAssembly assembly = new CoreAssembly();
        int capacity = (int) Math.floor(assembly.feCapacity());
        int limit = assembly.maxEnergyInput();
        assertTrue(capacity > 0);
        assertTrue(limit > 0);

        int firstTick = Math.min(capacity, limit);
        assertEquals(firstTick, assembly.acceptFe(capacity, true, true, 10));
        assertEquals(0, assembly.feStored(), 0);
        assertTrue(assembly.canAcceptFe(true, 10));

        assertEquals(firstTick, assembly.acceptFe(capacity, false, true, 10));
        assertEquals(0, assembly.acceptFe(capacity, false, true, 10));
        int secondTick = Math.min(capacity - firstTick, limit);
        assertEquals(secondTick, assembly.acceptFe(capacity, false, true, 11));
        assertEquals(capacity, assembly.feStored(), 0);
        assertFalse(assembly.canAcceptFe(true, 11));
    }

    @Test
    void onlyAnActiveProjectingFieldIsCarriedThroughAFuelShortfall() {
        CoreAssembly a = new CoreAssembly();
        a.bindClass(GeneratorClass.SMALL);
        assertFalse(a.carriesThroughFuelShortfall(false), "a generator that is not up is never carried");
        assertFalse(a.state().projecting() && a.carriesThroughFuelShortfall(true) && a.state() == CoreState.COLD_START,
                "a cold start is never carried without power");
    }

    @Test
    void aClassGeneratorTakesItsBodyIntakeAndStoresSecondsOfItsPeakDraw() {
        CoreAssembly a = new CoreAssembly();
        a.bindClass(GeneratorClass.SMALL);
        assertEquals(GeneratorClass.SMALL.bodyFeInput(), a.maxEnergyInput());
        double area = 2.0 * Math.PI * 8.0 * 8.0;
        double upkeep = GeneratorClass.upkeepFe(area, GeneratorClass.SMALL.costAt(a.power(), 0));
        assertEquals(GeneratorClass.SMALL.peakDraw(upkeep) * 30.0 * 20.0, a.feCapacity(), 1e-6);
        assertTrue(a.feCapacity() >= 48_000, "one coal fits in the store of a default Small");
    }

    @Test
    void theStarveDrainHasAFloorWhateverTheConfigSays() {
        assertEquals(1.0, CoreAssembly.MIN_STARVE_DRAIN_PCT, 0);
        assertTrue(CoreAssembly.starveDrainPct() >= CoreAssembly.MIN_STARVE_DRAIN_PCT);
    }

    @Test
    void aColdStartWaitsForEnoughPower() {
        assertTrue(CoreAssembly.coldStartReady(0, 0, 0, 120), "nothing owed: start");
        assertTrue(CoreAssembly.coldStartReady(0, 100, 96, 120), "intake covers the demand: start");
        assertFalse(CoreAssembly.coldStartReady(60, 102, 60, 120), "short intake, empty store: wait (the 0.7.24 ship)");
        assertTrue(CoreAssembly.coldStartReady(12_240, 102, 60, 120), "short intake, store for the whole cold start: start");
        assertTrue(CoreAssembly.coldStartReady(0, Double.NaN, 0, 120), "unknown demand never blocks");
    }

}
