package com.en001.bulwark.content.reactor;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ReactorCoreTest {
    private static final double CIRCULATORS = 3 * 256 * ReactorRules.MB_PER_RPM;

    @AfterEach
    void plainScales() {
        ReactorRules.tune(1, 1, 1);
    }

    private static final class Fuel implements ReactorCore.Supply {
        final ArrayDeque<FuelGrade> items = new ArrayDeque<>();
        FuelGrade endless;
        boolean full;
        int taken, spent;
        long energy;

        static Fuel endless(FuelGrade g) {
            Fuel f = new Fuel();
            f.endless = g;
            return f;
        }

        static Fuel of(FuelGrade... grades) {
            Fuel f = new Fuel();
            f.items.addAll(List.of(grades));
            return f;
        }

        @Override
        public FuelGrade take(FuelGrade preferred) {
            FuelGrade g = endless != null ? endless : items.poll();
            if (g != null) {
                taken++;
                energy += g.itemEnergy();
            }
            return g;
        }

        @Override
        public boolean eject(FuelGrade grade) {
            if (full) {
                return false;
            }
            spent++;
            return true;
        }
    }

    private static ReactorCore.Inputs in(int stages, boolean run, long demand, double coolant) {
        return new ReactorCore.Inputs(stages, run, 1, demand, 0, coolant, 0);
    }

    private static long run(ReactorCore c, Fuel fuel, ReactorCore.Inputs in, double seconds) {
        long sent = 0;
        for (int i = 0; i < Math.round(seconds * 20); i++) {
            c.tick(in, fuel);
            sent += c.drain(in.demand());
        }
        return sent;
    }

    private static ReactorCore running(FuelGrade g, int stages) {
        ReactorCore c = new ReactorCore();
        run(c, Fuel.endless(g), in(stages, true, g.output(stages), CIRCULATORS), 600);
        assertEquals(ReactorState.RUNNING, c.state());
        assertTrue(c.level() > (g == FuelGrade.CRUDE ? 0.7 : 0.98), "full output: " + c.level());
        return c;
    }

    @Test
    void outputAndItemEnergyMatchTheBalanceTable() {
        long[][] want = {{20_000, 50_000, 100_000}, {640_000, 1_600_000, 3_200_000}, {20_000_000, 50_000_000, 100_000_000}};
        long[] item = {10_000_000L, 800_000_000L, 25_000_000_000L};
        for (FuelGrade g : FuelGrade.values()) {
            for (int n = 1; n <= 3; n++) {
                assertEquals(want[g.ordinal()][n - 1], g.output(n), g + " " + n);
            }
            assertEquals(item[g.ordinal()], g.itemEnergy(), g.id());
        }
    }

    @Test
    void steadyTemperaturesMatchTheModelScript() {
        ReactorCore dry = new ReactorCore();
        Fuel crude = Fuel.endless(FuelGrade.CRUDE);
        for (int i = 0; i < 2400; i++) {
            run(dry, crude, in(1, true, 20_000, 0), 1);
            dry.fouling = 0;
        }
        assertEquals(788, dry.temperature(), 6, "crude, one stage, dry");
        assertEquals(553, running(FuelGrade.CLAD, 3).temperature(), 5, "clad, three stages, three circulators");
        assertEquals(691, running(FuelGrade.RESONANT, 3).temperature(), 5, "resonant, three stages, three circulators");
    }

    @Test
    void aColdStartGivesPowerWithinTwoMinutes() {
        double[] seconds = {71, 46, 34};
        for (FuelGrade g : FuelGrade.values()) {
            ReactorCore c = new ReactorCore();
            Fuel fuel = Fuel.endless(g);
            long sent = 0, ticks = 0, second = g.output(3) * 20;
            while (sent < second && ticks < 4000) {
                c.tick(in(3, true, g.output(3), CIRCULATORS), fuel);
                sent += c.drain(g.output(3));
                ticks++;
            }
            assertEquals(seconds[g.ordinal()], ticks / 20.0, 2.0, g.id());
        }
    }

    @Test
    void briquettesLastAsLongAsTheTableSays() {
        ReactorCore c = new ReactorCore();
        Fuel fuel = Fuel.endless(FuelGrade.CRUDE);
        while (c.state() != ReactorState.RUNNING) {
            c.tick(in(3, true, c.fullOutput(), CIRCULATORS), fuel);
        }
        assertEquals(1, fuel.taken);
        assertEquals(0.5, 1 - (double) c.charge() / FuelGrade.CRUDE.itemEnergy(), 0.05, "share of a briquette that the warm-up took");
        for (int i = 0; i < 1200; i++) {
            run(c, fuel, in(3, true, c.fullOutput(), CIRCULATORS), 1);
            c.fouling = 0;
        }
        int before = fuel.taken;
        for (int i = 0; i < 600; i++) {
            run(c, fuel, in(3, true, c.fullOutput(), CIRCULATORS), 1);
            c.fouling = 0;
        }
        assertEquals(120, fuel.taken - before, 2, "briquettes in ten minutes at full output");
    }

    @Test
    void losingTheCoolantLeavesTimeToAct() {
        double[] seconds = {0, 147, 27};
        for (FuelGrade g : new FuelGrade[]{FuelGrade.CLAD, FuelGrade.RESONANT}) {
            ReactorCore c = running(g, 3);
            int t = 0;
            Fuel fuel = Fuel.endless(g);
            while (c.trips() == 0 && t < 6000) {
                run(c, fuel, in(3, true, g.output(3), 0), 0.05);
                t++;
            }
            assertEquals(seconds[g.ordinal()], t / 20.0, 8.0, g.id());
            ReactorCore scrammed = running(g, 3);
            double peak = 0;
            for (int i = 0; i < 6000; i++) {
                scrammed.tick(in(3, false, 0, 0), fuel);
                peak = Math.max(peak, scrammed.temperature());
            }
            assertTrue(peak < ReactorRules.HOT, g + " scrammed in time peaks at " + peak);
            assertEquals(0, scrammed.trips(), "a scram in time never trips");
        }
    }

    @Test
    void noSettingOfTheConfigMakesEnergy() {
        for (double output : new double[]{0.01, 20}) {
            for (double fuel : new double[]{0.01, 100}) {
                for (double heat : new double[]{0, 10}) {
                    ReactorRules.tune(output, fuel, heat);
                    everyFeComesFromAFuelItem();
                }
            }
        }
    }

    @Test
    void everyFeComesFromAFuelItem() {
        Random random = new Random(20261223);
        for (FuelGrade g : FuelGrade.values()) {
            ReactorCore c = new ReactorCore();
            Fuel fuel = Fuel.endless(g);
            long delivered = 0, made = 0;
            for (int i = 0; i < 40_000; i++) {
                int stages = 1 + i / 13_334;
                boolean on = random.nextInt(400) != 0;
                long demand = (long) (random.nextDouble() * 2 * g.output(stages));
                long buffer = c.buffer();
                c.tick(new ReactorCore.Inputs(stages, on, random.nextDouble(), demand, random.nextInt(17), random.nextDouble() * 200,
                        random.nextInt(9)), fuel);
                assertTrue(c.buffer() - buffer <= c.made(), "the buffer only gains what was made");
                made += c.made();
                delivered += c.drain((long) (random.nextDouble() * demand));
                assertTrue(c.temperature() >= ReactorRules.AMBIENT && c.temperature() < 3 * ReactorRules.TRIP && c.charge() >= 0, "it stays a reactor");
            }
            assertTrue(made > 0 && delivered > 0);
            assertTrue(delivered + c.buffer() <= made, "delivered and stored is at most what was made");
            assertTrue(made + c.charge() <= fuel.energy, "made and left is at most what the items held");
            assertEquals(fuel.taken, fuel.spent + (c.charge() > 0 ? 1 : 0) + (c.spentBlocked() ? 1 : 0), "one spent item for each used one");
        }
    }

    @Test
    void steadyRunningWastesNothing() {
        ReactorCore c = running(FuelGrade.CLAD, 2);
        Fuel fuel = Fuel.endless(FuelGrade.CLAD);
        long before = c.charge() + c.buffer();
        long sent = run(c, fuel, in(2, true, 1_000_000, CIRCULATORS), 300);
        assertEquals(1_000_000L * 6000, sent, "the demand is met");
        assertEquals(before + fuel.energy, sent + c.charge() + c.buffer(), "to the last FE");
    }

    @Test
    void anEmptyInjectorStopsTheReactorAndLeavesNoDebt() {
        ReactorCore c = new ReactorCore();
        Fuel fuel = Fuel.of(FuelGrade.CRUDE, FuelGrade.CRUDE);
        long sent = run(c, fuel, in(1, true, 20_000, 0), 1200);
        assertEquals(ReactorState.NO_FUEL, c.state());
        assertEquals(2, fuel.spent);
        assertEquals(0, c.charge());
        assertTrue(sent + c.buffer() <= 50_000_000L && sent > 15_000_000L, "sent " + sent);
        run(c, fuel, in(1, true, 20_000, 0), 60);
        assertEquals(0, c.made());
    }

    @Test
    void spentFuelWithoutRoomHoldsTheNextCharge() {
        ReactorCore c = new ReactorCore();
        Fuel fuel = Fuel.of(FuelGrade.CRUDE, FuelGrade.CRUDE);
        fuel.full = true;
        run(c, fuel, in(1, true, 20_000, 0), 600);
        assertTrue(c.spentBlocked());
        assertEquals(1, fuel.taken, "the second item stays where it is");
        fuel.full = false;
        run(c, fuel, in(1, true, 20_000, 0), 5);
        assertEquals(2, fuel.taken);
        assertEquals(1, fuel.spent);
    }

    @Test
    void aChangeOfFuelNeverMakesTheOutputJump() {
        ReactorCore c = running(FuelGrade.CLAD, 1);
        c.charge = c.grade().output(1) * 3;
        Fuel next = Fuel.endless(FuelGrade.RESONANT);
        long step = Math.round(FuelGrade.RESONANT.output(1) * FuelGrade.RESONANT.risePerSecond / 20) + 1;
        long last = c.made();
        for (int i = 0; i < 400; i++) {
            c.tick(in(1, true, 640_000, CIRCULATORS), next);
            c.drain(640_000);
            assertTrue(c.made() <= last + step, "tick " + i + ": " + last + " -> " + c.made());
            last = Math.max(c.made(), 640_000);
        }
        assertEquals(FuelGrade.RESONANT, c.grade());
    }

    @Test
    void theLevelFollowsTheDemandAtTheGradesOwnRate() {
        ReactorCore c = running(FuelGrade.CLAD, 1);
        Fuel fuel = Fuel.endless(FuelGrade.CLAD);
        run(c, fuel, in(1, true, 256_000, CIRCULATORS), 1);
        assertTrue(c.level() > 0.95, "it does not jump: " + c.level());
        run(c, fuel, in(1, true, 256_000, CIRCULATORS), 300);
        assertEquals(0.4, c.level(), 0.02, "it settles on the demand");
    }

    @Test
    void withoutDemandTheRodsGoInAndFuelIsKept() {
        ReactorCore c = running(FuelGrade.RESONANT, 1);
        Fuel fuel = Fuel.endless(FuelGrade.RESONANT);
        run(c, fuel, in(1, true, 0, CIRCULATORS), 120);
        assertEquals(ReactorState.STANDBY, c.state());
        assertEquals(0.0, c.level(), 1e-9);
        int used = fuel.taken;
        run(c, fuel, in(1, true, 0, CIRCULATORS), 600);
        assertEquals(used, fuel.taken, "standby burns nothing");
        run(c, fuel, in(1, true, FuelGrade.RESONANT.output(1), CIRCULATORS), 60);
        assertTrue(c.state() == ReactorState.RUNNING && c.level() > 0.9, "it comes back: " + c.state() + " " + c.level());
    }

    @Test
    void theOutputLimitHolds() {
        ReactorCore c = running(FuelGrade.CLAD, 1);
        Fuel fuel = Fuel.endless(FuelGrade.CLAD);
        run(c, fuel, new ReactorCore.Inputs(1, true, 0.5, 640_000, 0, CIRCULATORS, 0), 60);
        assertEquals(320_000, c.made(), 1);
        run(c, fuel, new ReactorCore.Inputs(1, true, 0.0, 640_000, 0, CIRCULATORS, 0), 60);
        assertEquals(FuelGrade.CLAD.minLevel, c.level(), 1e-9, "never under the least level the fuel holds");
    }

    private static ReactorCore tripped(ReactorCore c, Fuel fuel) {
        int before = c.trips();
        for (int i = 0; i < 40_000 && c.trips() == before; i++) {
            c.tick(in(3, true, c.fullOutput(), 0), fuel);
            c.drain(c.fullOutput());
        }
        assertEquals(before + 1, c.trips());
        return c;
    }

    @Test
    void aTripDropsTheChargeVentsAndComesBack() {
        Fuel fuel = Fuel.endless(FuelGrade.RESONANT);
        ReactorCore c = tripped(running(FuelGrade.RESONANT, 3), fuel);
        assertEquals(ReactorState.TRIPPED, c.state());
        assertEquals(0, c.charge(), "the item in the core is lost");
        assertEquals(0.0, c.level(), 1e-9);
        assertTrue(c.venting());
        long buffer = c.buffer();
        int taken = fuel.taken, ticks = 0;
        while (c.state() == ReactorState.TRIPPED && ticks < 6000) {
            assertEquals(buffer, c.buffer(), "a trip keeps the buffer");
            assertEquals(taken, fuel.taken, "no fuel is taken while it vents");
            c.tick(in(3, true, 0, 0), fuel);
            ticks++;
        }
        assertTrue(ticks >= 200 && ticks <= 800, "vents for " + ticks / 20.0 + " s");
        assertTrue(c.temperature() <= ReactorRules.RESTART + 1);
    }

    @Test
    void repeatedTripsLockTheReactorUntilSomeoneResetsIt() {
        ReactorCore c = running(FuelGrade.RESONANT, 3);
        Fuel fuel = Fuel.endless(FuelGrade.RESONANT);
        for (int i = 0; i < ReactorRules.LOCKOUT_TRIPS; i++) {
            tripped(c, fuel);
        }
        run(c, fuel, in(3, true, FuelGrade.RESONANT.output(3), CIRCULATORS), 300);
        assertEquals(ReactorState.LOCKED, c.state());
        int taken = fuel.taken;
        run(c, fuel, in(3, false, 0, CIRCULATORS), 10);
        run(c, fuel, in(3, true, FuelGrade.RESONANT.output(3), CIRCULATORS), 60);
        assertEquals(ReactorState.LOCKED, c.state(), "redstone does not clear it");
        assertEquals(taken, fuel.taken);
        assertTrue(c.reset());
        assertFalse(c.reset());
        run(c, fuel, in(3, true, FuelGrade.RESONANT.output(3), CIRCULATORS), 120);
        assertEquals(ReactorState.RUNNING, c.state());
        assertEquals(0, c.trips());
    }

    @Test
    void healthyRunningForgetsATrip() {
        Fuel fuel = Fuel.endless(FuelGrade.RESONANT);
        ReactorCore c = tripped(running(FuelGrade.RESONANT, 3), fuel);
        run(c, fuel, in(3, true, FuelGrade.RESONANT.output(3), CIRCULATORS), 500);
        assertEquals(1, c.trips());
        run(c, fuel, in(3, true, FuelGrade.RESONANT.output(3), CIRCULATORS), 200);
        assertEquals(0, c.trips());
    }

    @Test
    void aScramDropsTheRodsAtOnceAndKeepsTheCharge() {
        ReactorCore c = running(FuelGrade.CLAD, 3);
        long charge = c.charge();
        c.tick(in(3, false, 0, CIRCULATORS), Fuel.of());
        assertEquals(ReactorState.OFF, c.state());
        assertEquals(0.0, c.level(), 1e-9);
        assertEquals(charge, c.charge());
        assertEquals(0, c.made());
    }

    @Test
    void anOpenedVesselLosesItsBufferButNotItsFuel() {
        ReactorCore c = running(FuelGrade.CLAD, 3);
        long charge = c.charge();
        c.open();
        assertEquals(0, c.buffer());
        assertEquals(charge, c.charge());
        double hot = c.temperature();
        c.coolOpen();
        assertTrue(c.temperature() < hot);
    }

    @Test
    void crudeFuelFoulsTheCoreAndFlushingCleansIt() {
        ReactorCore c = new ReactorCore();
        Fuel fuel = Fuel.endless(FuelGrade.CRUDE);
        run(c, fuel, in(3, true, 100_000, CIRCULATORS), 1200);
        double dirty = c.fouling();
        assertTrue(dirty > 0.3 && dirty < 0.7, "after 20 minutes at full output: " + dirty);
        assertTrue(c.level() < 0.9, "a fouled core gives less: " + c.level());
        run(c, fuel, in(3, false, 0, CIRCULATORS), 3600);
        assertEquals(0.0, c.fouling(), 1e-9, "stopped, cold and with coolant it washes itself, at " + c.temperature());
        assertEquals(0.0, running(FuelGrade.RESONANT, 1).fouling(), 1e-9);
    }

    @Test
    void aSavedReactorGoesOnExactlyWhereItWas() {
        for (FuelGrade g : FuelGrade.values()) {
            ReactorCore a = new ReactorCore();
            Fuel fuel = Fuel.endless(g);
            for (int step = 0; step < 40; step++) {
                run(a, fuel, new ReactorCore.Inputs(3, step % 9 != 8, 1, step % 4 == 0 ? 0 : g.output(3) / 2, 4, step > 25 ? 0 : 60, 0), 30.35);
                ReactorCore b = new ReactorCore(), a2 = new ReactorCore();
                b.load(a.save());
                assertEquals(a.save(), b.save(), g + " step " + step);
                a2.load(a.save());
                run(a2, fuel, in(3, true, g.output(3), 60), 45);
                run(b, fuel, in(3, true, g.output(3), 60), 22.5);
                ReactorCore b2 = new ReactorCore();
                b2.load(b.save());
                run(b2, fuel, in(3, true, g.output(3), 60), 22.5);
                assertEquals(a2.save(), b2.save(), g + ": a reload on the way changes nothing, step " + step);
            }
        }
    }

    @Test
    void brokenNumbersInASaveAreHarmless() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("State", 99);
        tag.putString("Fuel", "clad");
        tag.putLong("Charge", Long.MAX_VALUE);
        tag.putLong("Buffer", -5);
        tag.putDouble("Level", Double.NaN);
        tag.putDouble("Temperature", Double.POSITIVE_INFINITY);
        tag.putDouble("DecayHeat", Double.NaN);
        tag.putDouble("Fouling", -3);
        tag.putDouble("WarmDebt", Double.NaN);
        tag.putInt("Trips", -4);
        ReactorCore c = new ReactorCore();
        c.load(tag);
        assertEquals(FuelGrade.CLAD.itemEnergy(), c.charge(), "never more than one item");
        assertEquals(0, c.buffer());
        run(c, Fuel.of(), in(3, true, 1000, 10), 120);
        assertTrue(Double.isFinite(c.temperature()) && Double.isFinite(c.level()) && c.trips() >= 0);
        tag.putString("Fuel", "no such fuel");
        tag.putLong("Buffer", 1_000_000);
        c.load(tag);
        assertEquals(0, c.charge());
        assertEquals(0, c.buffer());
    }
}
