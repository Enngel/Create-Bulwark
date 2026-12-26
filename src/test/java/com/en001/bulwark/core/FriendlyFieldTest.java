package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FriendlyFieldTest {
    private static final UUID A = UUID.randomUUID(), B = UUID.randomUUID(), C = UUID.randomUUID();
    private static final String KEY = "minecraft:amethyst_shard+create:rose_quartz";

    @Test
    void theKeyAloneIsNotEnough() {
        assertFalse(Affiliation.sameSide(null, null, Set.of(), Set.of(), (x, y) -> true));
        assertFalse(Affiliation.alliedRule(KEY, KEY, false, false, true));
        assertFalse(Affiliation.sameSide(A, B, Set.of(), Set.of(), (x, y) -> false));
    }

    @Test
    void sameSideIsOwnerTrustOrTeam() {
        assertTrue(Affiliation.sameSide(A, A, Set.of(), Set.of(), (x, y) -> false));
        assertTrue(Affiliation.sameSide(A, B, Set.of(B), Set.of(), (x, y) -> false), "A trusts B");
        assertTrue(Affiliation.sameSide(A, B, Set.of(), Set.of(A), (x, y) -> false), "B trusts A");
        assertTrue(Affiliation.sameSide(A, B, Set.of(), Set.of(), (x, y) -> true), "team allies");
        assertFalse(Affiliation.sameSide(A, C, Set.of(B), Set.of(), (x, y) -> false));
    }

    @Test
    void aKnownShooterMustBeOnTheSideOfTheFieldThatIsHit() {
        assertTrue(Affiliation.alliedShot(true, true));
        assertTrue(Affiliation.alliedShot(null, true), "a dispenser or a cannon in an allied field");
        assertFalse(Affiliation.alliedShot(false, true), "a stranger in an allied field");
        assertFalse(Affiliation.alliedShot(true, false), "an ally outside every allied field pays like anyone");
    }

    @Test
    void anOriginCannotGrantItselfPassageThroughTheOtherField() {
        var trustedByA = Set.of(B);
        Set<UUID> trustedByB = Set.of();
        assertTrue(Affiliation.alliedRule(KEY, KEY,
                Affiliation.admits(A, B, trustedByA, (x, y) -> false), false, true));
        assertFalse(Affiliation.alliedRule(KEY, KEY,
                Affiliation.admits(B, A, trustedByB, (x, y) -> false), false, true));
        assertTrue(Affiliation.admits(B, B, trustedByB, (x, y) -> false));
        assertTrue(Affiliation.admits(B, A, trustedByB, (x, y) -> x.equals(B) && y.equals(A)));
        assertFalse(Affiliation.admits(B, null, trustedByB, (x, y) -> true));
    }

    @Test
    void insideTheRealShapeNotASphereAndNeverTheHitField() {
        assertTrue(Affiliation.alliedRule(KEY, KEY, true, false, true));
        assertFalse(Affiliation.alliedRule(KEY, KEY, true, false, false), "outside the other field's shape: an enemy");
        assertFalse(Affiliation.alliedRule(KEY, KEY, true, true, true), "the field that is hit never vouches for a shot");
        assertFalse(Affiliation.alliedRule(KEY, "minecraft:diamond+-", true, false, true));
        assertFalse(Affiliation.alliedRule("", "", true, false, true), "no frequency: nothing is allied");
    }
}
