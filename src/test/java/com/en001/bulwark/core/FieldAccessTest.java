package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import static com.en001.bulwark.core.FieldAccess.Decision.CLAIM;
import static com.en001.bulwark.core.FieldAccess.Decision.CREATIVE;
import static com.en001.bulwark.core.FieldAccess.Decision.DENIED_NOT_TRUSTED;
import static com.en001.bulwark.core.FieldAccess.Decision.DENIED_NO_BUILD;
import static com.en001.bulwark.core.FieldAccess.Decision.OPERATOR;
import static com.en001.bulwark.core.FieldAccess.Decision.OWNER;
import static com.en001.bulwark.core.FieldAccess.Decision.TRUSTED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldAccessTest {
    private static final UUID OWNER_ID = UUID.randomUUID(), FRIEND = UUID.randomUUID(), STRANGER = UUID.randomUUID(),
            ADMIN = UUID.randomUUID();

    private static FieldAccess.Decision d(UUID owner, Set<UUID> trusted, UUID who, boolean op, boolean creative, boolean build) {
        return FieldAccess.decide(owner, trusted, who, op, creative, true, true, build);
    }

    @Test
    void theMatrix() {
        Set<UUID> t = Set.of(FRIEND);
        assertEquals(OWNER, d(OWNER_ID, t, OWNER_ID, false, false, true));
        assertEquals(TRUSTED, d(OWNER_ID, t, FRIEND, false, false, true));
        assertEquals(DENIED_NOT_TRUSTED, d(OWNER_ID, t, STRANGER, false, false, true), "build rights alone are no longer enough (A1)");
        assertEquals(OPERATOR, d(OWNER_ID, t, ADMIN, true, false, false), "operators bypass, even where they cannot build");
        assertEquals(CREATIVE, d(OWNER_ID, t, STRANGER, false, true, true));
        assertEquals(CLAIM, d(null, Set.of(), STRANGER, false, false, true), "an old field without owner: the first editor claims it");
        assertEquals(DENIED_NO_BUILD, d(null, Set.of(), STRANGER, false, false, false));
        assertEquals(DENIED_NO_BUILD, d(OWNER_ID, t, OWNER_ID, false, false, false), "spawn protection still applies to the owner");
        assertEquals(DENIED_NOT_TRUSTED, d(OWNER_ID, t, null, false, false, true));
    }

    @Test
    void bypassesAreConfigurable() {
        assertEquals(DENIED_NOT_TRUSTED, FieldAccess.decide(OWNER_ID, Set.of(), ADMIN, true, false, false, true, true));
        assertEquals(DENIED_NOT_TRUSTED, FieldAccess.decide(OWNER_ID, Set.of(), STRANGER, false, true, true, false, true));
    }

    @Test
    void removingAPlayerRevokesAtOnce() {
        Set<UUID> t = new HashSet<>(Set.of(FRIEND));
        assertTrue(d(OWNER_ID, t, FRIEND, false, false, true).allowed());
        t.remove(FRIEND);
        assertFalse(d(OWNER_ID, t, FRIEND, false, false, true).allowed());
    }

    @Test
    void onlyTheOwnerOrAnOperatorManagesTheList() {
        assertTrue(FieldAccess.mayManageTrust(OWNER_ID, OWNER_ID, false, true));
        assertFalse(FieldAccess.mayManageTrust(OWNER_ID, FRIEND, false, true), "a trusted player cannot add others");
        assertTrue(FieldAccess.mayManageTrust(OWNER_ID, ADMIN, true, true));
        assertFalse(FieldAccess.mayManageTrust(null, STRANGER, false, true));
    }

    @Test
    void theStoredListRoundTripsAndSkipsDamage() {
        Set<UUID> s = new LinkedHashSet<>(java.util.List.of(FRIEND, STRANGER));
        assertEquals(s, FieldAccess.decode(FieldAccess.encode(s)));
        assertEquals(Set.of(FRIEND), FieldAccess.decode(FRIEND + ",not-a-uuid,"));
        assertTrue(FieldAccess.decode("").isEmpty());
        assertTrue(Affiliation.sameSide(OWNER_ID, FRIEND, Set.of(FRIEND), Set.of(), (a, b) -> false));
    }
}
