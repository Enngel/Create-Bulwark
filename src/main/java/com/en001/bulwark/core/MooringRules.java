package com.en001.bulwark.core;

public final class MooringRules {
    public enum Wish {
        AUTO, GIVE, TAKE, OFF
    }

    static final double DEAD_BAND = 0.05;

    private MooringRules() {
    }

    public static int direction(Wish a, boolean shipA, double fillA, Wish b, boolean shipB, double fillB) {
        if (a == Wish.OFF || b == Wish.OFF || a == b && a != Wish.AUTO) {
            return 0;
        }
        if (a == Wish.GIVE || b == Wish.TAKE) {
            return 1;
        }
        if (a == Wish.TAKE || b == Wish.GIVE) {
            return -1;
        }
        if (shipA != shipB) {
            return shipB ? 1 : -1;
        }
        double d = fillA - fillB;
        return d > DEAD_BAND ? 1 : d < -DEAD_BAND ? -1 : 0;
    }

    public static int leaves(double stored, double capacity, double reserve, double room, double rate, double loss) {
        double kept = 1 - Math.max(0, Math.min(0.95, loss));
        double can = Math.min(Math.min(rate, stored - capacity * reserve), room / kept);
        return can >= 1 && Double.isFinite(can) ? (int) Math.min(Integer.MAX_VALUE, Math.floor(can)) : 0;
    }

    public static int arrives(int left, double loss) {
        return (int) Math.floor(left * (1 - Math.max(0, Math.min(0.95, loss))));
    }
}
