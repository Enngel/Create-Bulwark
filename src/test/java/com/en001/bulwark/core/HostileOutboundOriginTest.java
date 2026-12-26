package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostileOutboundOriginTest {
    @Test
    void onlyUnaffiliatedShotsBornInsideAreHostileWhenLeaving() {
        assertTrue(Affiliation.hostileOutboundRule(true, false, false),
                "unknown-owner submunitions born inside must not be mistaken for the field owner's shots");
        assertFalse(Affiliation.hostileOutboundRule(false, false, false), "outside-origin shots are not inside threats");
        assertFalse(Affiliation.hostileOutboundRule(true, true, false), "the owner's shots remain own shots");
        assertFalse(Affiliation.hostileOutboundRule(true, false, true), "allied field shots retain their affiliation");
    }
}
