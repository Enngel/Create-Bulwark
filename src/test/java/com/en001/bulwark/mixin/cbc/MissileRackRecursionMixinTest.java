package com.en001.bulwark.mixin.cbc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MissileRackRecursionMixinTest {
    @Test
    void blocksOnlyReentryOfTheSameRackAndReleasesTheGuard() {
        MissileRackRecursionMixin.ReentryGuard<String> guard = new MissileRackRecursionMixin.ReentryGuard<>();

        assertTrue(guard.enter("rack-a"));
        assertFalse(guard.enter("rack-a"));
        assertTrue(guard.enter("rack-b"));
        guard.exit("rack-b");
        guard.exit("rack-a");
        assertTrue(guard.enter("rack-a"));
        guard.exit("rack-a");
    }
}
