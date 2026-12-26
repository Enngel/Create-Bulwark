package com.en001.bulwark.core;

public final class ShotPolicy {
    public enum ShotClass {
        OWN_OUTWARD,
        HOSTILE_OUTWARD,
        ALLY_FREQUENCY,
        ENEMY_INCOMING
    }

    public enum FieldState {
        UP, COLD_START, LOCKOUT
    }

    public enum Action {
        PASS,
        TURN_BACK,
        PAY_AND_PASS,
        DAMAGE
    }

    private ShotPolicy() {
    }

    public static ShotClass classify(boolean incoming, boolean alliedOrigin) {
        return classify(incoming, alliedOrigin, false);
    }

    public static ShotClass classify(boolean incoming, boolean alliedOrigin, boolean hostileOutbound) {
        if (!incoming) {
            return hostileOutbound ? ShotClass.HOSTILE_OUTWARD : ShotClass.OWN_OUTWARD;
        }
        return alliedOrigin ? ShotClass.ALLY_FREQUENCY : ShotClass.ENEMY_INCOMING;
    }

    public static Action decide(ShotClass c, FieldState s, Boolean rulesAllow, boolean sideOpen) {
        if (s == FieldState.LOCKOUT) {
            return Action.PASS;
        }
        return switch (c) {
            case ALLY_FREQUENCY -> Action.PASS;
            case OWN_OUTWARD -> sideOpen ? Action.PASS : Boolean.FALSE.equals(rulesAllow) ? Action.TURN_BACK : Action.PAY_AND_PASS;
            case HOSTILE_OUTWARD -> sideOpen || Boolean.TRUE.equals(rulesAllow) ? Action.PASS : Action.DAMAGE;
            case ENEMY_INCOMING -> Boolean.TRUE.equals(rulesAllow) ? Action.PASS : Action.DAMAGE;
        };
    }

    public static boolean mirrorOwnOutbound(ShotClass c, FieldState s, boolean mirror, Boolean rulesAllow, boolean sideOpen) {
        return c == ShotClass.OWN_OUTWARD && s != FieldState.LOCKOUT && mirror && !sideOpen && !Boolean.TRUE.equals(rulesAllow);
    }

    public static boolean paid(double cost, double taken) {
        return taken + 1.0e-6 >= cost;
    }
}
