package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static com.en001.bulwark.core.ShotPolicy.Action.DAMAGE;
import static com.en001.bulwark.core.ShotPolicy.Action.PASS;
import static com.en001.bulwark.core.ShotPolicy.Action.PAY_AND_PASS;
import static com.en001.bulwark.core.ShotPolicy.Action.TURN_BACK;
import static com.en001.bulwark.core.ShotPolicy.FieldState.COLD_START;
import static com.en001.bulwark.core.ShotPolicy.FieldState.LOCKOUT;
import static com.en001.bulwark.core.ShotPolicy.FieldState.UP;
import static com.en001.bulwark.core.ShotPolicy.ShotClass.ALLY_FREQUENCY;
import static com.en001.bulwark.core.ShotPolicy.ShotClass.ENEMY_INCOMING;
import static com.en001.bulwark.core.ShotPolicy.ShotClass.HOSTILE_OUTWARD;
import static com.en001.bulwark.core.ShotPolicy.ShotClass.OWN_OUTWARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShotPolicyTest {
    @Test
    void classOfTheShot() {
        assertEquals(OWN_OUTWARD, ShotPolicy.classify(false, false));
        assertEquals(OWN_OUTWARD, ShotPolicy.classify(false, true), "a frequency never makes the field's own shots free");
        assertEquals(ALLY_FREQUENCY, ShotPolicy.classify(true, true));
        assertEquals(ENEMY_INCOMING, ShotPolicy.classify(true, false));
        assertEquals(HOSTILE_OUTWARD, ShotPolicy.classify(false, false, true));
        assertEquals(OWN_OUTWARD, ShotPolicy.classify(false, true, false), "frequency does not make an own shot free");
    }

    @Test
    void m1MatrixWithoutPassageRules() {
        Object[][] rows = {
                {ENEMY_INCOMING, UP, false, DAMAGE},
                {HOSTILE_OUTWARD, UP, false, DAMAGE},
                {OWN_OUTWARD, UP, false, PAY_AND_PASS},
                {ALLY_FREQUENCY, UP, false, PASS},
                {ENEMY_INCOMING, UP, true, DAMAGE},
                {HOSTILE_OUTWARD, UP, true, PASS},
                {OWN_OUTWARD, UP, true, PASS},
                {ALLY_FREQUENCY, UP, true, PASS},
                {ENEMY_INCOMING, COLD_START, false, DAMAGE},
                {HOSTILE_OUTWARD, COLD_START, false, DAMAGE},
                {OWN_OUTWARD, COLD_START, false, PAY_AND_PASS},
                {ALLY_FREQUENCY, COLD_START, false, PASS},
                {ENEMY_INCOMING, LOCKOUT, false, PASS},
                {HOSTILE_OUTWARD, LOCKOUT, false, PASS},
                {OWN_OUTWARD, LOCKOUT, false, PASS},
                {ALLY_FREQUENCY, LOCKOUT, false, PASS},
        };
        for (Object[] r : rows) {
            assertEquals(r[3], ShotPolicy.decide((ShotPolicy.ShotClass) r[0], (ShotPolicy.FieldState) r[1], null, (Boolean) r[2]),
                    r[0] + " / " + r[1] + " / open " + r[2]);
        }
    }

    @Test
    void ds01ASavedRuleNeverMakesALeavingShotFree() {
        assertEquals(PAY_AND_PASS, ShotPolicy.decide(OWN_OUTWARD, UP, Boolean.TRUE, false));
        assertEquals(PAY_AND_PASS, ShotPolicy.decide(OWN_OUTWARD, UP, null, false));
        assertEquals(TURN_BACK, ShotPolicy.decide(OWN_OUTWARD, UP, Boolean.FALSE, false));
        assertEquals(PASS, ShotPolicy.decide(OWN_OUTWARD, UP, Boolean.FALSE, true));
    }

    @Test
    void rulesOnlyOpenForEnemiesAndNeverCloseForAllies() {
        assertEquals(PASS, ShotPolicy.decide(ENEMY_INCOMING, UP, Boolean.TRUE, false));
        assertEquals(DAMAGE, ShotPolicy.decide(ENEMY_INCOMING, UP, Boolean.FALSE, false));
        assertEquals(PASS, ShotPolicy.decide(HOSTILE_OUTWARD, UP, Boolean.TRUE, false));
        assertEquals(DAMAGE, ShotPolicy.decide(HOSTILE_OUTWARD, UP, Boolean.FALSE, false));
        assertEquals(PASS, ShotPolicy.decide(ALLY_FREQUENCY, UP, Boolean.FALSE, false));
    }

    @Test
    void mirrorReflectsItsOwnersOutboundShotsUnlessPassageIsExplicitlyOpen() {
        assertTrue(ShotPolicy.mirrorOwnOutbound(OWN_OUTWARD, UP, true, null, false));
        assertTrue(ShotPolicy.mirrorOwnOutbound(OWN_OUTWARD, UP, true, false, false));
        assertFalse(ShotPolicy.mirrorOwnOutbound(OWN_OUTWARD, UP, true, true, false));
        assertFalse(ShotPolicy.mirrorOwnOutbound(OWN_OUTWARD, UP, true, null, true));
        assertTrue(ShotPolicy.mirrorOwnOutbound(OWN_OUTWARD, COLD_START, true, null, false));
        assertFalse(ShotPolicy.mirrorOwnOutbound(OWN_OUTWARD, LOCKOUT, true, null, false));
        assertFalse(ShotPolicy.mirrorOwnOutbound(HOSTILE_OUTWARD, UP, true, null, false));
    }
}
