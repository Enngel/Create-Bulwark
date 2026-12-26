package com.en001.bulwark.core;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OutwardShotTest {
    private static final double EPS = PassageMath.OUTGOING_COS / 10;

    @Test
    void directionTable() {
        assertTrue(PassageMath.incoming(0, 0, 0, 1, 0, 0), "v = 0 counts as coming in");
        assertTrue(PassageMath.incoming(0, 1, 0, 1, 0, 0), "dot = 0 (tangential graze) counts as coming in");
        assertTrue(PassageMath.incoming(EPS, 1, 0, 1, 0, 0), "+eps (float noise over tangential) counts as coming in");
        assertTrue(PassageMath.incoming(-EPS, 1, 0, 1, 0, 0), "-eps counts as coming in");
        assertFalse(PassageMath.incoming(0.5, 1, 0, 1, 0, 0), "a clear outward motion is a shot leaving");
        assertTrue(PassageMath.incoming(-0.5, 1, 0, 1, 0, 0), "a clear inward motion is coming in");
        assertTrue(PassageMath.incoming(1, 0, 0, 0, 0, 0), "no normal: the safe side (blocked, never charged)");
        for (double[] v : new double[][]{{0, 0, 0}, {0, 1, 0}, {EPS, 1, 0}, {0.5, 1, 0}, {-0.5, 1, 0}}) {
            assertEquals(!PassageMath.incoming(v[0], v[1], v[2], 1, 0, 0), PassageMath.outgoing(v[0], v[1], v[2], 1, 0, 0));
        }
        assertEquals(PassageMath.incoming(0.002, 1, 0, 1, 0, 0), PassageMath.incoming(0.02, 10, 0, 2, 0, 0));
        assertFalse(PassageMath.incoming(1e-7, 0, 0, 1, 0, 0), "an arbitrarily slow exit must pay");
        assertTrue(PassageMath.incoming(-1e-7, 0, 0, 1, 0, 0));
    }

    @Test
    void zeroAndTangentialAreNeverChargedAsLeaving() {
        for (double[] v : new double[][]{{0, 0, 0}, {0, 1, 0}, {EPS, 1, 0}}) {
            boolean in = PassageMath.incoming(v[0], v[1], v[2], 1, 0, 0);
            ShotPolicy.ShotClass c = ShotPolicy.classify(in, false);
            assertEquals(ShotPolicy.ShotClass.ENEMY_INCOMING, c);
            assertEquals(ShotPolicy.Action.DAMAGE, ShotPolicy.decide(c, ShotPolicy.FieldState.UP, null, false));
        }
    }

    @Test
    void aShotLeavingIsOfferedThePaidExit() {
        ShotPolicy.ShotClass out = ShotPolicy.classify(false, false);
        assertEquals(ShotPolicy.ShotClass.OWN_OUTWARD, out);
        assertEquals(ShotPolicy.Action.PAY_AND_PASS, ShotPolicy.decide(out, ShotPolicy.FieldState.UP, null, false));
        assertTrue(ShotPolicy.paid(1250, 1250));
        assertTrue(ShotPolicy.paid(1250, 1250 - 1.0e-7));
        assertFalse(ShotPolicy.paid(1250, 1249), "unpaid: there is not enough Pulse to open the exit window");
    }

    @Test
    void aPaidShotTakesPulseAndLeavesFeUntouched() throws Exception {
        CoreAssembly a = new CoreAssembly();
        var capacitor = CoreAssembly.class.getDeclaredField("capacitorHealth");
        capacitor.setAccessible(true);
        capacitor.setDouble(a, 1.0);
        a.acceptFe(5000, false, false, 1);
        double feBefore = a.feStored();
        assertTrue(feBefore > 0);
        a.setPulseFraction(1.0);
        int shotsBefore = a.payableOutboundShots(10);
        assertTrue(shotsBefore * a.fcCapacity() * com.en001.bulwark.BulwarkConfig.get(
                com.en001.bulwark.BulwarkConfig.OUTWARD_SHOT_PULSE_FRACTION) > a.dischargeLimit());
        java.lang.reflect.Method m = CoreAssembly.class.getDeclaredMethod("payOutward", long.class, int.class, BlockPos.class,
                double.class);
        m.setAccessible(true);
        double cost = a.fcCapacity() * com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.OUTWARD_SHOT_PULSE_FRACTION);
        assertEquals(CoreAssembly.HitOutcome.LEAK, m.invoke(a, 10L, 1, BlockPos.ZERO, cost));
        assertEquals(a.fcCapacity() * (1.0 - com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.OUTWARD_SHOT_PULSE_FRACTION)),
                a.fcStored(), 1e-6);
        assertEquals(shotsBefore - 1, a.payableOutboundShots(10));
        assertEquals(feBefore, a.feStored(), 1e-6, "the shot is paid in Pulse: the FE is untouched");
        double spent = a.fcCapacity() - a.fcStored();
        a.setPulseFraction(1.0);
        assertEquals(shotsBefore, a.payableOutboundShots(11));
        assertEquals(1, a.outboundPaid());
        assertEquals(spent, a.outboundSpent(), 1e-6);
    }

    @Test
    void aShotIsPricedByItsOwnDamage() {
        double cap = 10_000, ref = 250, base = 0.05, min = 0.001;
        double he = PulseModel.outwardShotCost(cap, 250, ref, base, min);
        assertEquals(500, he, 1e-9, "a reference shot costs the base fraction of the capacity");
        assertEquals(1000, PulseModel.outwardShotCost(cap, 500, ref, base, min), 1e-9, "twice the damage, twice the price");
        assertEquals(10, PulseModel.outwardShotCost(cap, 5, ref, base, min), 1e-9, "a light shot hits the minimum");
        assertTrue(PulseModel.outwardShotCost(cap, 450, ref, base, min) > PulseModel.outwardShotCost(cap, 30, ref, base, min));
        assertEquals(0, PulseModel.outwardShotCost(cap, 250, ref, 0, min), 1e-9, "a base fraction of 0 makes shots free");
    }

    @Test
    void anUnpaidExitTurnsBackWithoutSpendingOrHeating() throws Exception {
        CoreAssembly a = new CoreAssembly();
        a.setTemperature(20);
        java.lang.reflect.Method pay = CoreAssembly.class.getDeclaredMethod("payOutward", long.class, int.class, BlockPos.class,
                double.class);
        pay.setAccessible(true);
        assertEquals(CoreAssembly.HitOutcome.TURN_BACK, pay.invoke(a, 10L, Integer.MAX_VALUE, BlockPos.ZERO, 100.0));
        assertEquals(CoreAssembly.HitOutcome.TURN_BACK, pay.invoke(a, 17L, Integer.MAX_VALUE, BlockPos.ZERO, 100.0));
        assertEquals(0, a.fcStored());
        assertEquals(20, a.temperature());
        assertEquals(0, a.lockoutRemaining());
        assertEquals(1, a.outboundDenied());
        assertEquals(0, a.outboundPaid());
    }
}
