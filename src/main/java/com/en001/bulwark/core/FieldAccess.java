package com.en001.bulwark.core;

import java.util.Set;
import java.util.UUID;

public final class FieldAccess {
    public enum Decision {
        OWNER, TRUSTED, OPERATOR, CREATIVE, CLAIM, DENIED_NOT_TRUSTED, DENIED_NO_BUILD;

        public boolean allowed() {
            return this == OWNER || this == TRUSTED || this == OPERATOR || this == CREATIVE || this == CLAIM;
        }
    }

    private FieldAccess() {
    }

    public static Decision decide(UUID owner, Set<UUID> trusted, UUID player, boolean operator, boolean creative,
                                  boolean opBypass, boolean creativeBypass, boolean mayBuild) {
        if (player == null) {
            return Decision.DENIED_NOT_TRUSTED;
        }
        if (operator && opBypass) {
            return Decision.OPERATOR;
        }
        if (!mayBuild) {
            return Decision.DENIED_NO_BUILD;
        }
        if (creative && creativeBypass) {
            return Decision.CREATIVE;
        }
        if (owner == null) {
            return Decision.CLAIM;
        }
        if (owner.equals(player)) {
            return Decision.OWNER;
        }
        if (trusted != null && trusted.contains(player)) {
            return Decision.TRUSTED;
        }
        return Decision.DENIED_NOT_TRUSTED;
    }

    public static boolean mayManageTrust(UUID owner, UUID player, boolean operator, boolean opBypass) {
        return player != null && ((operator && opBypass) || (owner != null && owner.equals(player)));
    }

    public static String encode(Set<UUID> trusted) {
        StringBuilder b = new StringBuilder();
        for (UUID u : trusted) {
            if (b.length() > 0) {
                b.append(',');
            }
            b.append(u);
        }
        return b.toString();
    }

    public static Set<UUID> decode(String s) {
        java.util.LinkedHashSet<UUID> out = new java.util.LinkedHashSet<>();
        if (s == null || s.isEmpty()) {
            return out;
        }
        for (String part : s.split(",")) {
            if (out.size() >= 64) {
                break;
            }
            try {
                out.add(UUID.fromString(part.trim()));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return out;
    }
}
