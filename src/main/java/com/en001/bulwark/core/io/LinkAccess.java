package com.en001.bulwark.core.io;

import com.en001.bulwark.core.FieldAccess;

import java.util.Set;
import java.util.UUID;

public final class LinkAccess {
    public static final String NOBODY = "";
    public static final String GRANDFATHERED = "*";

    private LinkAccess() {
    }

    public static boolean accepted(UUID owner, Set<UUID> trusted, String author) {
        if (owner == null || GRANDFATHERED.equals(author)) {
            return true;
        }
        if (author == null || author.isEmpty()) {
            return false;
        }
        UUID who;
        try {
            who = UUID.fromString(author);
        } catch (IllegalArgumentException e) {
            return false;
        }
        return owner.equals(who) || trusted != null && trusted.contains(who);
    }

    public static String read(String saved) {
        return GRANDFATHERED.equals(saved) ? NOBODY : saved;
    }

    public static String settle(UUID owner, String author) {
        return owner != null && GRANDFATHERED.equals(author) ? owner.toString() : author;
    }

    public static String author(FieldAccess.Decision decision, UUID owner, UUID player) {
        boolean stands = decision == FieldAccess.Decision.OPERATOR || decision == FieldAccess.Decision.CREATIVE;
        UUID who = stands && owner != null ? owner : player;
        return who == null ? NOBODY : who.toString();
    }
}
