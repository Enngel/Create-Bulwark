package com.en001.bulwark.core;

import java.util.Arrays;
import java.util.Locale;

public final class PassageRules {
    public enum Category {
        PLAYERS, HOSTILE, PASSIVE, VILLAGERS, ITEMS, XP, PROJECTILES, VEHICLES, CONTRAPTIONS, FALLING_BLOCKS, TNT;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Category byId(String id) {
            for (Category c : values()) {
                if (c.id().equals(id)) {
                    return c;
                }
            }
            return null;
        }
    }

    public enum Gate {
        PASS(true, true), BLOCK(false, false), IN_ONLY(true, false), OUT_ONLY(false, true);

        private final boolean in, out;

        Gate(boolean in, boolean out) {
            this.in = in;
            this.out = out;
        }

        public boolean allowsIn() {
            return in;
        }

        public boolean allowsOut() {
            return out;
        }

        public boolean allows(boolean incoming) {
            return incoming ? in : out;
        }

        public Gate next() {
            return values()[(ordinal() + 1) % values().length];
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Gate byId(String id) {
            for (Gate g : values()) {
                if (g.id().equals(id)) {
                    return g;
                }
            }
            return null;
        }
    }

    public enum Extra {
        SOLID,
        REPULSE,
        TELEPORT,
        SANCTUARY,
        FLUIDS,
        POCKET,
        WEATHER,
        MUFFLE,
        CONTAINMENT;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public int bit() {
            return 1 << ordinal();
        }

        public static Extra byId(String id) {
            for (Extra e : values()) {
                if (e.id().equals(id)) {
                    return e;
                }
            }
            return null;
        }
    }

    public static final double MAX_SPEED = 4.0;

    private final Gate[] gates = new Gate[Category.values().length];
    private double walkSpeed;
    private boolean alliesPass;
    private double repel = Double.NaN;
    private int extras;

    private PassageRules() {
    }

    public static PassageRules base() {
        PassageRules r = new PassageRules();
        Arrays.fill(r.gates, Gate.PASS);
        r.gates[Category.PROJECTILES.ordinal()] = Gate.OUT_ONLY;
        r.walkSpeed = 0;
        return r;
    }

    public PassageRules copy() {
        PassageRules r = new PassageRules();
        System.arraycopy(gates, 0, r.gates, 0, gates.length);
        r.walkSpeed = walkSpeed;
        r.alliesPass = alliesPass;
        r.repel = repel;
        r.extras = extras;
        return r;
    }

    public boolean has(Extra e) {
        return (extras & e.bit()) != 0;
    }

    public PassageRules set(Extra e, boolean on) {
        extras = on ? extras | e.bit() : extras & ~e.bit();
        return this;
    }

    public int extrasMask() {
        return extras;
    }

    public boolean blocksFluids() {
        return has(Extra.FLUIDS) || has(Extra.POCKET);
    }

    public Gate effectiveGate(Category c) {
        return has(Extra.SOLID) ? Gate.BLOCK : gate(c);
    }

    public double repel(double fallback) {
        return Double.isNaN(repel) ? fallback : repel;
    }

    public boolean hasRepel() {
        return !Double.isNaN(repel);
    }

    public PassageRules setRepel(double v) {
        repel = Double.isNaN(v) ? Double.NaN : Math.max(0, Math.min(1, Math.round(v * 20.0) / 20.0));
        return this;
    }

    public boolean alliesPass() {
        return alliesPass;
    }

    public PassageRules setAlliesPass(boolean v) {
        alliesPass = v;
        return this;
    }

    public Gate gate(Category c) {
        return gates[c.ordinal()];
    }

    public PassageRules setGate(Category c, Gate g) {
        gates[c.ordinal()] = g == null ? Gate.PASS : g;
        return this;
    }

    public double walkSpeed() {
        return walkSpeed;
    }

    public PassageRules setWalkSpeed(double v) {
        walkSpeed = clampSpeed(v);
        return this;
    }

    public boolean reflectsOutgoing() {
        return !gate(Category.PROJECTILES).allowsOut();
    }

    public boolean allows(Category c, boolean incoming, double speed) {
        if (has(Extra.SOLID)) {
            return false;
        }
        if (c == null || gate(c).allows(incoming)) {
            return true;
        }
        return walks(c) && walkSpeed > 0 && speed < walkSpeed;
    }

    public static boolean walks(Category c) {
        return c == Category.PLAYERS || c == Category.HOSTILE || c == Category.PASSIVE || c == Category.VILLAGERS;
    }

    public boolean watchesEntities() {
        if (has(Extra.SOLID) || has(Extra.REPULSE)) {
            return true;
        }
        for (Category c : Category.values()) {
            if (c != Category.PROJECTILES && gate(c) != Gate.PASS) {
                return true;
            }
        }
        return false;
    }

    public boolean isBase() {
        return equals(base());
    }

    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (Category c : Category.values()) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(c.id()).append('=').append(gate(c).id());
        }
        sb.append(";walk=").append(fmt(walkSpeed));
        if (alliesPass) {
            sb.append(";allies=pass");
        }
        if (!Double.isNaN(repel)) {
            sb.append(";repel=").append(fmt(repel));
        }
        int legacyExtras = extras & ~Extra.CONTAINMENT.bit();
        if (legacyExtras != 0) {
            sb.append(";extras=").append(extrasText(legacyExtras));
        }
        if (has(Extra.CONTAINMENT)) {
            sb.append(";containment=on");
        }
        return sb.toString();
    }

    public static PassageRules decode(String text) {
        return base().with(text);
    }

    public PassageRules with(String text) {
        PassageRules r = copy();
        if (text == null || text.isBlank()) {
            return r;
        }
        for (String part : text.split("[;,]")) {
            int eq = part.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String k = part.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            String v = part.substring(eq + 1).trim().toLowerCase(Locale.ROOT);
            switch (k) {
                case "in", "out" -> {
                }
                case "walk" -> r.setWalkSpeed(parse(v, r.walkSpeed));
                case "repel" -> {
                    double rv = parse(v0(v), Double.NaN);
                    if (Double.isFinite(rv)) {
                        r.setRepel(rv);
                    }
                }
                case "allies" -> {
                    Boolean a = alliesValue(v);
                    if (a != null) {
                        r.alliesPass = a;
                    }
                }
                case "extras" -> {
                    int m = extrasValue(v);
                    if (m >= 0) {
                        r.extras = m | (r.extras & Extra.CONTAINMENT.bit());
                    }
                }
                case "containment" -> {
                    if ("on".equals(v) || "off".equals(v)) {
                        r.set(Extra.CONTAINMENT, "on".equals(v));
                    }
                }
                default -> {
                    Category c = Category.byId(k);
                    Gate g = Gate.byId(v);
                    if (c != null && g != null) {
                        r.setGate(c, g);
                    }
                }
            }
        }
        return r;
    }

    public static java.util.List<String> unknownParts(String text) {
        java.util.List<String> bad = new java.util.ArrayList<>();
        if (text == null || text.isBlank()) {
            return bad;
        }
        for (String raw : text.split("[;,]")) {
            String part = raw.trim();
            if (part.isEmpty()) {
                continue;
            }
            int eq = part.indexOf('=');
            if (eq <= 0) {
                bad.add(part);
                continue;
            }
            String k = part.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            String v = part.substring(eq + 1).trim().toLowerCase(Locale.ROOT);
            boolean ok = switch (k) {
                case "walk" -> Double.isFinite(parse(v, Double.NaN));
                case "allies" -> alliesValue(v) != null;
                case "repel" -> Double.isFinite(parse(v0(v), Double.NaN));
                case "extras" -> extrasValue(v) >= 0;
                case "containment" -> "on".equals(v) || "off".equals(v);
                default -> Category.byId(k) != null && Gate.byId(v) != null;
            };
            if (!ok) {
                bad.add(part);
            }
        }
        return bad;
    }

    public static String extrasText(int mask) {
        StringBuilder sb = new StringBuilder();
        for (Extra e : Extra.values()) {
            if ((mask & e.bit()) != 0) {
                if (sb.length() > 0) {
                    sb.append('+');
                }
                sb.append(e.id());
            }
        }
        return sb.length() == 0 ? "none" : sb.toString();
    }

    private static int extrasValue(String v) {
        if (v.isEmpty() || v.equals("none")) {
            return 0;
        }
        int m = 0;
        for (String part : v.split("[+ ]")) {
            if (part.isEmpty()) {
                continue;
            }
            Extra e = Extra.byId(part.trim());
            if (e == null) {
                return -1;
            }
            m |= e.bit();
        }
        return m;
    }

    private static Boolean alliesValue(String v) {
        return switch (v) {
            case "pass", "true", "1", "yes" -> Boolean.TRUE;
            case "rules", "false", "0", "no" -> Boolean.FALSE;
            default -> null;
        };
    }

    private static String v0(String v) {
        if (v.endsWith("%")) {
            try {
                return Double.toString(Double.parseDouble(v.substring(0, v.length() - 1).trim()) / 100.0);
            } catch (NumberFormatException e) {
                return v;
            }
        }
        return v;
    }

    private static double parse(String v, double fallback) {
        try {
            double d = Double.parseDouble(v);
            return Double.isFinite(d) ? d : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String fmt(double d) {
        String s = String.format(Locale.ROOT, "%.3f", d);
        s = s.replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }

    private static double clampSpeed(double v) {
        return Double.isFinite(v) ? Math.max(0, Math.min(MAX_SPEED, Math.round(v * 1000.0) / 1000.0)) : 0;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof PassageRules r && Arrays.equals(gates, r.gates)
                && walkSpeed == r.walkSpeed && alliesPass == r.alliesPass && extras == r.extras
                && (Double.isNaN(repel) ? Double.isNaN(r.repel) : repel == r.repel);
    }

    @Override
    public int hashCode() {
        return ((Arrays.hashCode(gates) * 31 + Double.hashCode(13 * walkSpeed)) * 2 + (alliesPass ? 1 : 0)) * 31
                + (Double.isNaN(repel) ? 0 : Double.hashCode(repel)) + 17 * extras;
    }

    @Override
    public String toString() {
        return encode();
    }
}
