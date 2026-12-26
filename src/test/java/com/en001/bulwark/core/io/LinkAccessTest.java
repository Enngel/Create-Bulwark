package com.en001.bulwark.core.io;

import com.en001.bulwark.core.FieldAccess;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LinkAccessTest {
    private final UUID owner = UUID.randomUUID(), friend = UUID.randomUUID(), stranger = UUID.randomUUID();

    @Test
    void aFieldObeysItsOwnPeopleOnly() {
        assertTrue(LinkAccess.accepted(owner, Set.of(), owner.toString()));
        assertTrue(LinkAccess.accepted(owner, Set.of(friend), friend.toString()));
        assertFalse(LinkAccess.accepted(owner, Set.of(friend), stranger.toString()));
        assertFalse(LinkAccess.accepted(owner, Set.of(), friend.toString()), "taken off the list: their links go quiet");
    }

    @Test
    void blocksWithoutAPlayer() {
        assertFalse(LinkAccess.accepted(owner, Set.of(), LinkAccess.NOBODY), "a schematic needs one use");
        assertFalse(LinkAccess.accepted(owner, Set.of(), "not a uuid"));
        assertFalse(LinkAccess.accepted(owner, null, null));
        assertTrue(LinkAccess.accepted(owner, Set.of(), LinkAccess.GRANDFATHERED), "older worlds keep working");
        assertTrue(LinkAccess.accepted(null, Set.of(), LinkAccess.NOBODY), "nobody's field obeys everybody");
    }

    @Test
    void theOldWorldMarkCannotBeForgedOrCarried() {
        assertEquals(LinkAccess.NOBODY, LinkAccess.read(LinkAccess.GRANDFATHERED), "an item, a schematic or a command that claims it");
        assertEquals(friend.toString(), LinkAccess.read(friend.toString()));
        assertEquals(owner.toString(), LinkAccess.settle(owner, LinkAccess.GRANDFATHERED), "an old block becomes the owner's");
        assertEquals(LinkAccess.GRANDFATHERED, LinkAccess.settle(null, LinkAccess.GRANDFATHERED), "until the field has an owner");
        assertEquals(stranger.toString(), LinkAccess.settle(owner, stranger.toString()));
        assertEquals(LinkAccess.NOBODY, LinkAccess.settle(owner, LinkAccess.NOBODY));
    }

    @Test
    void operatorsActForTheOwner() {
        assertEquals(owner.toString(), LinkAccess.author(FieldAccess.Decision.OPERATOR, owner, stranger));
        assertEquals(owner.toString(), LinkAccess.author(FieldAccess.Decision.CREATIVE, owner, stranger));
        assertEquals(friend.toString(), LinkAccess.author(FieldAccess.Decision.TRUSTED, owner, friend));
        assertEquals(stranger.toString(), LinkAccess.author(null, null, stranger), "placed away from any field");
    }
}
