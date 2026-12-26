package com.en001.bulwark.core;

import com.en001.bulwark.shape.PerkAbility;
import com.en001.bulwark.shape.ShieldTypeDef.Perk;
import net.minecraft.nbt.CompoundTag;

final class PerkState {
    private static final String EXPLOSIVE = "create_bulwark:explosive", SHRAPNEL = "create_bulwark:shrapnel",
            KINETIC = "create_bulwark:kinetic", PIERCING = "create_bulwark:piercing", THERMAL = "create_bulwark:thermal",
            ENERGY = "create_bulwark:energy", IMPACT = "create_bulwark:impact";
    private static final long NEVER = Long.MIN_VALUE / 2;
    private static final int MEMORY_GAP = 5;

    private String kind = "";
    private int repeats;
    private long kindAt = NEVER, countedAt = NEVER;
    private long blastAt = NEVER, usedAt = NEVER;
    private double owed, owedPerTick;
    private long dawnAt = NEVER;
    private boolean dawn;
    private double speed;
    private long bracedAt = NEVER;
    private long stillSince = NEVER;
    private long auraUntil = NEVER;

    double multiplier(Perk p, String type, double damage, double maximum, boolean rim, long now) {
        return switch (p.ability()) {
            case HIT_CAP -> {
                double most = p.param("cap", 0.08) * maximum;
                yield rim && most > 0 && damage > most ? most / damage : 1.0;
            }
            case MEMORY -> remembers(p, type, now)
                    ? 1.0 - Math.min(p.param("max", 0.42), repeats * p.param("step", 0.07)) : p.param("first", 1.1);
            case CHAIN_BLAST -> blast(type) && now > blastAt && now - blastAt <= p.param("window", 2) * 20
                    ? p.param("share", 0.5) : 1.0;
            case SLIPSTREAM -> !KINETIC.equals(type) && !PIERCING.equals(type) ? 1.0
                    : speed < p.param("from", 4) ? p.param("still", 1.1) : 1.0 - p.param("max", 0.4) * slip(p);
            case RAM_ENERGY -> braced(p, now) > 0 ? p.param("brace", 0.75) : 1.0;
            default -> 1.0;
        };
    }

    void landed(Perk p, String type, boolean abilityUsed, long now) {
        if (blast(type)) {
            blastAt = now;
        }
        if (!type.equals(kind) || now - kindAt > p.param("window", 10) * 20) {
            kind = type;
            repeats = 1;
            countedAt = now;
        } else if (now - countedAt >= MEMORY_GAP) {
            repeats++;
            countedAt = now;
        }
        kindAt = now;
        if (collision(type)) {
            bracedAt = now;
        }
        if (abilityUsed) {
            usedAt = now;
        }
    }

    void used(long now) {
        usedAt = now;
    }

    long usedAt() {
        return usedAt;
    }

    private boolean remembers(Perk p, String type, long now) {
        return type.equals(kind) && now - kindAt <= p.param("window", 10) * 20;
    }

    private static boolean blast(String type) {
        return EXPLOSIVE.equals(type) || SHRAPNEL.equals(type);
    }

    static boolean warms(String type) {
        return THERMAL.equals(type) || ENERGY.equals(type);
    }

    static boolean collision(String type) {
        return IMPACT.equals(type);
    }

    void owe(Perk p, double amount) {
        if (amount > 0 && Double.isFinite(amount)) {
            owed += amount;
            owedPerTick = owed / Math.max(1.0, p.param("seconds", 6) * 20);
        }
    }

    double due() {
        double step = Math.min(owed, owedPerTick);
        owed -= step;
        if (owed < 1.0e-6) {
            owed = 0;
        }
        return step;
    }

    double owed() {
        return owed;
    }

    void scaleDebt(double factor) {
        if (owed > 0 && factor > 0 && Double.isFinite(factor)) {
            owed *= factor;
            owedPerTick *= factor;
        }
    }

    boolean dawnReady(Perk p, long now) {
        return p.ability() == PerkAbility.SECOND_DAWN && (now >= dawnAt || dawnAt - now > p.param("cooldown", 600) * 20);
    }

    void startDawn(Perk p, long now) {
        dawnAt = now + (long) (p.param("cooldown", 600) * 20);
        dawn = true;
    }

    boolean dawning() {
        return dawn;
    }

    void risen() {
        dawn = false;
    }

    void fell() {
        owed = 0;
        owedPerTick = 0;
        repeats = 0;
        kind = "";
        auraUntil = NEVER;
    }

    void moved(double blocksPerSecond, long now) {
        moved(blocksPerSecond, Double.POSITIVE_INFINITY, now);
    }

    void moved(double blocksPerSecond, double knock, long now) {
        double before = speed;
        speed = Double.isFinite(blocksPerSecond) ? blocksPerSecond : 0;
        if (before - speed >= knock) {
            bracedAt = now;
        }
        if (speed > 0.5) {
            stillSince = NEVER;
        } else if (stillSince == NEVER) {
            stillSince = now;
        }
    }

    double braced(Perk p, long now) {
        double ticks = Math.max(1, p.param("hold", 6) * 20);
        return bracedAt == NEVER || now < bracedAt ? 0 : BulwarkMath.clamp(1 - (now - bracedAt) / ticks, 0, 1);
    }

    double slip(Perk p) {
        double from = p.param("from", 4), full = Math.max(from + 0.1, p.param("full", 20));
        return BulwarkMath.clamp((speed - from) / (full - from), 0, 1);
    }

    boolean docked(Perk p, long now) {
        return stillSince != NEVER && now - stillSince >= p.param("wait", 5) * 20;
    }

    double regen(Perk p, long now) {
        return p.ability() != PerkAbility.DOCK ? 1.0 : docked(p, now) ? p.param("boost", 2) : speed > 0.5 ? p.param("moving", 0.75) : 1.0;
    }

    int regenDelay(Perk p, int delay, boolean pulse, long now) {
        return pulse && regen(p, now) > 1.0 ? delay / 2 : delay;
    }

    void auraUntil(long tick) {
        auraUntil = tick;
    }

    boolean auraOn(long now) {
        return now <= auraUntil;
    }

    double charge(Perk p, double maximum, long lastHit, long now) {
        double flash = usedAt == NEVER ? 0 : Math.max(0, 1 - (now - usedAt) / 30.0);
        return switch (p.ability()) {
            case NONE -> 0;
            case REBOUND, HIT_CAP, COOL_HITS, FEATHER, DEEP_SKIRT -> flash;
            case CHAIN_BLAST -> now - blastAt <= p.param("window", 2) * 20 ? 1 : 0;
            case RAM_ENERGY -> Math.sqrt(braced(p, now));
            case SENTRY, HEARTH -> auraOn(now) ? 1 : 0;
            case SECOND_DAWN -> dawnReady(p, now) ? 1 : 0;
            case ELASTIC -> maximum <= 0 ? 0 : Math.min(1, owed / (maximum * 0.08));
            case MEMORY -> now - kindAt > p.param("window", 10) * 20 ? 0
                    : Math.min(1, repeats * p.param("step", 0.07) / Math.max(0.01, p.param("max", 0.42)));
            case SLIPSTREAM -> slip(p);
            case DOCK -> docked(p, now) ? 1 : 0;
            case SILENT -> hidden(p, lastHit, now) ? 1 : 0;
        };
    }

    boolean hidden(Perk p, long lastHit, long now) {
        return p.ability() == PerkAbility.SILENT && auraOn(now) && now - lastHit > p.param("reveal", 10) * 20;
    }

    void save(CompoundTag t) {
        if (owed > 0) {
            t.putDouble("PerkOwed", owed);
            t.putDouble("PerkOwedStep", owedPerTick);
        }
        if (dawnAt != NEVER) {
            t.putLong("PerkDawnAt", dawnAt);
        }
        if (dawn) {
            t.putBoolean("PerkDawn", true);
        }
    }

    void load(CompoundTag t) {
        owed = BulwarkMath.storedAmount(t.getDouble("PerkOwed"));
        owedPerTick = owed > 0 ? Math.max(owed / 1200.0, BulwarkMath.storedAmount(t.getDouble("PerkOwedStep"))) : 0;
        dawnAt = t.contains("PerkDawnAt") ? t.getLong("PerkDawnAt") : NEVER;
        dawn = t.getBoolean("PerkDawn");
    }
}
