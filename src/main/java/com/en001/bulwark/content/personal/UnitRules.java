package com.en001.bulwark.content.personal;

public final class UnitRules {
    public static final int CAPACITY = 40_000;
    public static final int GRID_CAPACITY = 16_000;
    public static final int GRID_RATE = 100;
    public static final double FIELD_KEEPS = 0.5;
    public static final int RECHARGE_DELAY = 100, PROTOCOL_DELAY = 200;
    public static final double EMERGENCY_BELOW = 6.0;
    public static final int OPEN_TICKS = 60, REST_TICKS = 1_200;
    public static final double FULL = 0.95;

    private UnitRules() {
    }

    public record Outcome(double absorbed, boolean opened, UnitState after) {
    }

    public static Outcome hit(UnitState s, double damage, double health, long now, double perPoint) {
        if (!(damage > 0) || !(perPoint > 0) || s.charge() < 1) {
            return new Outcome(0, false, s);
        }
        double affordable = s.charge() / perPoint;
        if (s.protocol() != UnitProtocol.EMERGENCY) {
            double take = Math.min(affordable, Math.min(damage * s.protocol().share(), s.protocol().most()));
            return new Outcome(take, false, paid(s, take, perPoint, now, s.openUntil(), s.restUntil(), s.taken()));
        }
        boolean open = open(s, now), opens = !open && !resting(s, now) && health - damage < EMERGENCY_BELOW;
        if (!open && !opens) {
            return new Outcome(0, false, s);
        }
        double before = open ? s.taken() : 0;
        double take = Math.clamp(Math.min(damage, UnitProtocol.EMERGENCY.most() - before), 0.0, affordable);
        return new Outcome(take, opens, opens ? paid(s, take, perPoint, now, now + OPEN_TICKS, now + OPEN_TICKS + REST_TICKS, take)
                : paid(s, take, perPoint, now, s.openUntil(), s.restUntil(), before + take));
    }

    private static UnitState paid(UnitState s, double take, double perPoint, long now, long openUntil, long restUntil, double taken) {
        return new UnitState((int) Math.max(0, s.charge() - Math.ceil(take * perPoint - 1.0e-6)), s.protocol(), now, openUntil, restUntil, taken);
    }

    public static boolean open(UnitState s, long now) {
        return now < s.openUntil() && s.openUntil() - now <= OPEN_TICKS;
    }

    public static boolean resting(UnitState s, long now) {
        return now < s.restUntil() && s.restUntil() - now <= OPEN_TICKS + REST_TICKS;
    }

    public static int protocolLock(UnitState s, long now) {
        long since = now - s.hitAt();
        return s.hitAt() <= 0 || since < 0 || since >= PROTOCOL_DELAY ? 0 : (int) (PROTOCOL_DELAY - since);
    }

    public static int gridWants(UnitState s, long now, int ticks) {
        long since = now - s.hitAt();
        if (s.protocol() != UnitProtocol.GRID || s.hitAt() > 0 && since >= 0 && since < RECHARGE_DELAY) {
            return 0;
        }
        return Math.clamp(GRID_CAPACITY - s.charge(), 0, GRID_RATE * ticks);
    }

    public static int gridGives(int wants, double stored, double capacity, boolean hot) {
        return hot ? 0 : (int) Math.clamp(Math.floor(stored - capacity * FIELD_KEEPS), 0, wants);
    }

    public static boolean takesCell(UnitState s) {
        return s.charge() < CAPACITY * FULL;
    }
}
