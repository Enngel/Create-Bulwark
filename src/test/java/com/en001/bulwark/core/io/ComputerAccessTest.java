package com.en001.bulwark.core.io;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.en001.bulwark.core.io.ComputerRequests.Answer.*;
import static org.junit.jupiter.api.Assertions.*;

class ComputerAccessTest {
    private static final UUID OWNER = new UUID(1, 1), FRIEND = new UUID(2, 2), STRANGER = new UUID(3, 3);

    @Test
    void anOwnedFieldObeysOnlyApprovedComputers() {
        assertFalse(ComputerAccess.allowed(true, OWNER, Set.of(), Set.of(), 7, null));
        assertFalse(ComputerAccess.allowed(true, OWNER, Set.of(), Set.of(8), 7, null));
        assertTrue(ComputerAccess.allowed(true, OWNER, Set.of(), Set.of(7), 7, null));
        assertTrue(ComputerAccess.allowed(true, null, Set.of(), Set.of(), 7, null), "nobody's field");
        assertTrue(ComputerAccess.allowed(false, OWNER, Set.of(), Set.of(), 7, null), "a server may switch the rule off");
    }

    @Test
    void anApprovedComputerThatWasTakenAwayObeysOnlyWhereItsPlacerMay() {
        assertFalse(ComputerAccess.allowed(true, OWNER, Set.of(FRIEND), Set.of(7), 7, STRANGER), "a thief put it down");
        assertFalse(ComputerAccess.allowed(true, OWNER, Set.of(FRIEND), Set.of(7), 7, new UUID(0, 0)), "a machine put it down");
        assertTrue(ComputerAccess.allowed(true, OWNER, Set.of(FRIEND), Set.of(7), 7, OWNER), "the owner moved it");
        assertTrue(ComputerAccess.allowed(true, OWNER, Set.of(FRIEND), Set.of(7), 7, FRIEND));
        assertFalse(ComputerAccess.allowed(true, OWNER, Set.of(FRIEND), Set.of(), 7, OWNER), "placing is not approving");
    }

    @Test
    void whoPlacedAComputerSurvivesASave() {
        ComputerPlacers p = new ComputerPlacers();
        p.put(7, STRANGER);
        p.put(-1, STRANGER);
        p.put(8, OWNER);
        p.forget(8);
        CompoundTag tag = p.save(new CompoundTag(), null);
        tag.putString("x", "damaged");
        ComputerPlacers q = ComputerPlacers.load(tag, null);
        assertEquals(STRANGER, q.get(7));
        assertNull(q.get(8));
        assertNull(q.get(-1), "a computer without a number yet");
    }

    @Test
    void theSavedListSurvivesDamage() {
        assertEquals("3,7,12", ComputerAccess.encode(Set.of(12, 3, 7)));
        assertEquals(Set.of(3, 7, 12), ComputerAccess.decode("3,7,12"));
        assertEquals(Set.of(3), ComputerAccess.decode("3,x,-4,,99999999999"));
        assertEquals(Set.of(), ComputerAccess.decode(null));
        String many = IntStream.range(0, 500).mapToObj(Integer::toString).collect(Collectors.joining(","));
        assertEquals(ComputerAccess.MAX, ComputerAccess.decode(many).size());
    }

    private static ComputerRequests.Request before(long asked, boolean refused) {
        return new ComputerRequests.Request(1, null, null, 7, asked, refused);
    }

    @Test
    void aProgramCannotFillTheChat() {
        assertEquals(ASKED, ComputerRequests.judge(null, null, 1000));
        assertEquals(BUSY, ComputerRequests.judge(null, 1000L, 1000 + ComputerRequests.GAP - 1), "another computer of the same field");
        assertEquals(ASKED, ComputerRequests.judge(null, 1000L, 1000 + ComputerRequests.GAP));
        assertEquals(WAITING, ComputerRequests.judge(before(1000, false), 1000L, 1000 + ComputerRequests.LIFE - 1));
        assertEquals(ASKED, ComputerRequests.judge(before(1000, false), 1000L, 1000 + ComputerRequests.LIFE), "nobody answered");
        assertEquals(REFUSED, ComputerRequests.judge(before(1000, true), 1000L, 1000 + ComputerRequests.QUIET - 1));
        assertEquals(ASKED, ComputerRequests.judge(before(1000, true), 1000L, 1000 + ComputerRequests.QUIET));
    }
}
