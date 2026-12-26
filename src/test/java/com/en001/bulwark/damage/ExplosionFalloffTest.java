package com.en001.bulwark.damage;

import com.en001.bulwark.core.BlastTopUp;
import com.en001.bulwark.core.ExplosionLedger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExplosionFalloffTest {
    @Test
    void containmentUsesDoubleFullImpact() {
        var nearby = DamagePipeline.forExplosion(4, 0);
        var contained = DamagePipeline.forContainment(4);
        assertEquals(nearby.damage() * 2, contained.damage(), 1.0e-9);
        assertEquals(nearby.typeId(), contained.typeId());
    }
    private static final double RAW = 20 * 8 * 8;

    @Test
    void falloffAtTheQuartersOfTheRadius() {
        assertEquals(RAW, DamagePipeline.blastDamage(RAW, 8, 0), 1e-9);
        assertEquals(RAW, DamagePipeline.blastDamage(RAW, 8, 2), 1e-9);
        assertEquals(RAW * 0.625, DamagePipeline.blastDamage(RAW, 8, 4), 1e-9);
        assertEquals(RAW * 0.25, DamagePipeline.blastDamage(RAW, 8, 6), 1e-9);
        assertEquals(RAW * 0.25, DamagePipeline.blastDamage(RAW, 8, 8), 1e-9);
        assertEquals(0, DamagePipeline.blastDamage(-5, 8, 0), 1e-9);
    }

    @Test
    void theLedgerHolds4096ExplosionsPerTick() {
        ExplosionLedger l = new ExplosionLedger();
        for (long k = 0; k < 4097; k++) {
            assertTrue(l.accept(k, 1));
        }
        assertEquals(ExplosionLedger.CAPACITY, l.size());
    }

    @Test
    void twoReportsOfOneExplosionGiveTheSameDamageInAnyOrder() {
        double near = DamagePipeline.blastDamage(RAW, 8, 1), far = DamagePipeline.blastDamage(RAW, 8, 6);
        ExplosionLedger l1 = new ExplosionLedger();
        BlastTopUp t1 = new BlastTopUp();
        double total1 = 0;
        assertTrue(l1.accept(42, 5));
        total1 += t1.add(42, 5, near);
        assertFalse(l1.accept(42, 5), "the ledger still counts the explosion once");
        total1 += t1.add(42, 5, far);
        ExplosionLedger l2 = new ExplosionLedger();
        BlastTopUp t2 = new BlastTopUp();
        double total2 = 0;
        assertTrue(l2.accept(42, 5));
        total2 += t2.add(42, 5, far);
        assertFalse(l2.accept(42, 5));
        total2 += t2.add(42, 5, near);
        assertEquals(near, total1, 1e-9);
        assertEquals(near, total2, 1e-9, "the damage is the one at the closest point, whatever the order");
    }

    @Test
    void aClusterOfNExplosionsDoesNDamages() {
        ExplosionLedger l = new ExplosionLedger();
        BlastTopUp t = new BlastTopUp();
        double one = DamagePipeline.blastDamage(20 * 2 * 2, 2, 0);
        double total = 0;
        for (long k = 0; k < 20; k++) {
            assertTrue(l.accept(k, 9));
            total += t.add(k, 9, one);
        }
        assertEquals(20 * one, total, 1e-9);
        assertEquals(one, t.add(0, 10, one), 1e-9);
    }
}
