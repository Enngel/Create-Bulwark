package com.en001.bulwark.core;

import com.en001.bulwark.core.PassageRules.Category;
import com.en001.bulwark.core.PassageRules.Gate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PassageRulesTest {
    @Test
    void containmentIsOptInAndUsesAnIndependentSaveKey() {
        PassageRules defaults = PassageRules.base().setGate(Category.PROJECTILES, Gate.BLOCK);
        assertFalse(defaults.has(PassageRules.Extra.CONTAINMENT));
        PassageRules closed = defaults.with("extras=weather;containment=on");
        String encoded = closed.encode();
        assertTrue(encoded.endsWith(";extras=weather;containment=on"));
        assertEquals(closed, PassageRules.base().with(encoded));
        PassageRules venting = closed.with("containment=off");
        assertFalse(venting.has(PassageRules.Extra.CONTAINMENT));
        assertTrue(venting.has(PassageRules.Extra.WEATHER));
    }
    private static PassageRules base() {
        return PassageRules.base();
    }

    @Test
    void defaultRulesStopEveryShotComingInAndLetShotsLeave() {
        PassageRules r = base();
        for (double speed : new double[]{0.0, 0.01, 0.1, 0.2, 0.3, 0.35, 0.5, 1.5, 4.0}) {
            assertFalse(r.allows(Category.PROJECTILES, true, speed), "incoming at " + speed);
            assertTrue(r.allows(Category.PROJECTILES, false, speed), "outgoing at " + speed);
        }
        for (Category c : Category.values()) {
            if (c != Category.PROJECTILES) {
                assertTrue(r.allows(c, true, 2.0), c.id());
                assertTrue(r.allows(c, false, 2.0), c.id());
            }
        }
        assertFalse(r.watchesEntities());
        assertFalse(r.reflectsOutgoing());
        assertTrue(r.isBase());
    }

    @Test
    void reflectOutgoingBouncesEveryShotFromInsideWhateverItsSpeed() {
        PassageRules r = base().setGate(Category.PROJECTILES, Gate.BLOCK);
        assertTrue(r.reflectsOutgoing());
        assertFalse(r.allows(Category.PROJECTILES, false, 1.0));
        assertFalse(r.allows(Category.PROJECTILES, false, 0.1), "no speed threshold: a slow shot is turned back too");
        assertFalse(r.allows(Category.PROJECTILES, true, 0.05));
    }

    @Test
    void projectileGateAloneDecidesInBothDirections() {
        PassageRules in = base().setGate(Category.PROJECTILES, Gate.IN_ONLY);
        assertTrue(in.allows(Category.PROJECTILES, true, 0.01));
        assertFalse(in.allows(Category.PROJECTILES, false, 0.01));
        PassageRules open = base().setGate(Category.PROJECTILES, Gate.PASS);
        assertTrue(open.allows(Category.PROJECTILES, true, 3.0));
        assertTrue(open.allows(Category.PROJECTILES, false, 3.0));
    }

    @Test
    void olderRuleTextWithSpeedThresholdsLoadsWithoutThem() {
        PassageRules r = PassageRules.decode("players=block,projectiles=block;in=0.35;out=1.25;walk=0.15");
        assertEquals(Gate.BLOCK, r.gate(Category.PLAYERS));
        assertEquals(Gate.BLOCK, r.gate(Category.PROJECTILES));
        assertEquals(0.15, r.walkSpeed(), 1e-9);
        assertFalse(r.allows(Category.PROJECTILES, true, 0.3), "the old 0.35 threshold no longer lets a slow shot in");
        assertFalse(r.encode().contains("in="), "speed thresholds are not written any more");
        assertFalse(r.encode().contains("out="));
    }

    @Test
    void oneWayGates() {
        PassageRules r = base().setGate(Category.HOSTILE, Gate.OUT_ONLY).setGate(Category.ITEMS, Gate.IN_ONLY);
        assertFalse(r.allows(Category.HOSTILE, true, 0.3));
        assertTrue(r.allows(Category.HOSTILE, false, 0.3));
        assertTrue(r.allows(Category.ITEMS, true, 0.3));
        assertFalse(r.allows(Category.ITEMS, false, 0.3));
        assertTrue(r.watchesEntities());
    }

    @Test
    void walkThroughLetsSlowThingsPass() {
        PassageRules r = base().setGate(Category.PLAYERS, Gate.BLOCK).setWalkSpeed(0.15);
        assertTrue(r.allows(Category.PLAYERS, true, 0.065));
        assertFalse(r.allows(Category.PLAYERS, true, 0.28));
        r.setWalkSpeed(0);
        assertFalse(r.allows(Category.PLAYERS, true, 0.001));
        r.setGate(Category.PROJECTILES, Gate.BLOCK).setWalkSpeed(2.0);
        assertFalse(r.allows(Category.PROJECTILES, true, 0.5));
    }

    @Test
    void walkThroughOnlyAppliesToPlayersAndMobs() {
        PassageRules r = base().setWalkSpeed(2.0);
        for (Category c : Category.values()) {
            r.setGate(c, Gate.BLOCK);
        }
        for (Category c : new Category[]{Category.PLAYERS, Category.HOSTILE, Category.PASSIVE, Category.VILLAGERS}) {
            assertTrue(r.allows(c, true, 0.1), c.id() + " walks through slowly");
        }
        for (Category c : new Category[]{Category.ITEMS, Category.XP, Category.PROJECTILES, Category.VEHICLES,
                Category.CONTRAPTIONS, Category.FALLING_BLOCKS, Category.TNT}) {
            assertFalse(r.allows(c, true, 0.01), c.id() + " is never let through by its speed");
        }
    }

    @Test
    void nullCategoryAlwaysPasses() {
        PassageRules r = base();
        for (Category c : Category.values()) {
            r.setGate(c, Gate.BLOCK);
        }
        assertTrue(r.allows(null, true, 9));
    }

    @Test
    void gateCycleVisitsEveryGate() {
        Gate g = Gate.PASS;
        for (int i = 0; i < Gate.values().length; i++) {
            g = g.next();
        }
        assertEquals(Gate.PASS, g);
        assertEquals(Gate.BLOCK, Gate.PASS.next());
    }

    @Test
    void encodeDecodeRoundTrip() {
        PassageRules r = base().setGate(Category.PLAYERS, Gate.IN_ONLY).setGate(Category.TNT, Gate.BLOCK)
                .setGate(Category.PROJECTILES, Gate.BLOCK).setWalkSpeed(0.15);
        String text = r.encode();
        PassageRules back = PassageRules.decode(text);
        assertEquals(r, back);
        assertEquals(text, back.encode());
        assertTrue(text.contains("players=in_only"));
        assertTrue(text.contains(";walk=0.15"));
    }

    @Test
    void decodeIsTolerant() {
        PassageRules r = PassageRules.decode("players=block,dragons=block,hostile=sideways;in=abc;walk=0.1;future=1");
        assertEquals(Gate.BLOCK, r.gate(Category.PLAYERS));
        assertEquals(Gate.PASS, r.gate(Category.HOSTILE));
        assertEquals(Gate.OUT_ONLY, r.gate(Category.PROJECTILES));
        assertEquals(0.1, r.walkSpeed(), 1e-9);
        assertEquals(base(), PassageRules.decode(null));
        assertEquals(base(), PassageRules.decode(""));
    }

    @Test
    void speedsAreClamped() {
        assertEquals(0, base().setWalkSpeed(-3).walkSpeed(), 1e-9);
        assertEquals(PassageRules.MAX_SPEED, base().setWalkSpeed(99).walkSpeed(), 1e-9);
        assertEquals(0, base().setWalkSpeed(Double.NaN).walkSpeed(), 1e-9, "junk turns walk-through off");
    }

    @Test
    void copyIsIndependent() {
        PassageRules r = base();
        PassageRules c = r.copy().setGate(Category.PLAYERS, Gate.BLOCK);
        assertEquals(Gate.PASS, r.gate(Category.PLAYERS));
        assertEquals(Gate.BLOCK, c.gate(Category.PLAYERS));
    }

    @Test
    void crossingDirectionFollowsTheOutwardNormal() {
        assertTrue(PassageMath.incoming(-1, 0, 0, 1, 0, 0));
        assertFalse(PassageMath.incoming(1, 0, 0, 1, 0, 0));
        assertTrue(PassageMath.incoming(0, 0, 0, 0, 1, 0));
    }

    @Test
    void slowProjectilesFollowTheGateLikeFastOnes() {
        PassageRules rules = base().setGate(Category.PROJECTILES, Gate.OUT_ONLY);

        assertFalse(rules.allows(Category.PROJECTILES, true, 0.1), "a slow shot coming in is stopped");
        assertTrue(rules.allows(Category.PROJECTILES, false, 0.1), "the outgoing gate still permits outward travel");
    }

    @Test
    void bounceSendsThingsBackWhereTheyCameFrom() {
        double[] v = PassageMath.bounce(-0.3, 0, 0.2, 1, 0, 0, true);
        assertTrue(v[0] > 0, "pushed back out");
        assertEquals(0.1, v[2], 1e-9);
        double[] w = PassageMath.bounce(0.3, 0, 0, 1, 0, 0, false);
        assertTrue(w[0] < 0, "pushed back in");
    }

    @Test
    void withChangesOnlyTheGivenKeys() {
        PassageRules own = base().setGate(Category.PLAYERS, Gate.BLOCK).setWalkSpeed(0.15);
        PassageRules r = own.with("hostile=block; TNT = block ;in=0.5");
        assertEquals(Gate.BLOCK, r.gate(Category.PLAYERS));
        assertEquals(0.15, r.walkSpeed(), 1e-9);
        assertEquals(Gate.BLOCK, r.gate(Category.HOSTILE));
        assertEquals(Gate.BLOCK, r.gate(Category.TNT));
        assertEquals(r, own.with("hostile=block;tnt=block"), "an old in= speed changes nothing");
        assertEquals(Gate.PASS, own.gate(Category.HOSTILE), "the original is untouched");
        assertEquals(own, own.with(null));
        assertEquals(own, own.with("  "));
    }

    @Test
    void unknownPartsAreReported() {
        assertTrue(PassageRules.unknownParts("players=block;walk=0").isEmpty());
        assertTrue(PassageRules.unknownParts(null).isEmpty());
        assertEquals(java.util.List.of("in=0.2", "out=1"), PassageRules.unknownParts("in=0.2;out=1"),
                "speed thresholds are reported to the command user: there are none any more");
        assertEquals(java.util.List.of("dragons=block", "hostile=sideways", "in=fast", "oops"),
                PassageRules.unknownParts("dragons=block, hostile=sideways ;in=fast;oops;;players=pass"));
    }

    @Test
    void alliesPassIsOptInAndRoundTrips() {
        PassageRules b = base();
        assertFalse(b.alliesPass(), "off by default: the owner bounces off their own wall like anyone");
        assertFalse(b.encode().contains("allies"), "older rule text reads the same");
        PassageRules on = b.copy().setGate(Category.PLAYERS, Gate.BLOCK).setAlliesPass(true);
        assertTrue(on.encode().endsWith(";allies=pass"));
        assertEquals(on, base().with(on.encode()));
        assertTrue(base().with("allies=pass").alliesPass());
        assertFalse(on.with("allies=rules").alliesPass());
        assertFalse(base().setAlliesPass(true).isBase(), "allies on is not the base behaviour");
        assertTrue(PassageRules.unknownParts("allies=pass;allies=rules").isEmpty());
        assertEquals(java.util.List.of("allies=maybe"), PassageRules.unknownParts("allies=maybe"));
        assertNotEquals(on.hashCode(), on.copy().setAlliesPass(false).hashCode());
    }

    @Test
    void repelIsOptionalClampedAndRoundTrips() {
        PassageRules b = base();
        assertFalse(b.hasRepel(), "unset: the server default applies");
        assertEquals(0.35, b.repel(0.35), 1e-9);
        assertFalse(b.encode().contains("repel"), "older rule text reads the same");
        PassageRules r = b.copy().setRepel(0.2);
        assertTrue(r.encode().contains(";repel=0.2"));
        assertEquals(r, base().with(r.encode()));
        assertEquals(0.5, base().with("repel=50%").repel(0), 1e-9, "a percentage works too");
        assertEquals(1.0, base().with("repel=3").repel(0), 1e-9, "clamped to 1");
        assertEquals(0.0, base().with("repel=-1").repel(1), 1e-9, "clamped to 0");
        assertFalse(base().setRepel(0.5).isBase(), "a Repel setting is the field's own rule");
        assertTrue(PassageRules.unknownParts("repel=0.4;repel=40%").isEmpty());
        assertEquals(java.util.List.of("repel=hard"), PassageRules.unknownParts("repel=hard"));
    }
}
