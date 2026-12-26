package com.en001.bulwark.visibility;

import com.en001.bulwark.core.PassageRules;

public final class Barrier {
    public static final int PLAYERS_IN = 1 << 16;
    public static final int PLAYERS_OUT = 1 << 17;
    public static final int VEHICLES_IN = 1 << 18;
    public static final int VEHICLES_OUT = 1 << 19;
    public static final int ALLIES_PASS = 1 << 20;
    private static final int SOLID = PLAYERS_IN | PLAYERS_OUT | VEHICLES_IN | VEHICLES_OUT;

    private Barrier() {
    }

    public static int of(PassageRules rules) {
        if (rules == null) {
            return 0;
        }
        PassageRules.Gate players = rules.effectiveGate(PassageRules.Category.PLAYERS);
        PassageRules.Gate vehicles = rules.effectiveGate(PassageRules.Category.VEHICLES);
        PassageRules.Gate contraptions = rules.effectiveGate(PassageRules.Category.CONTRAPTIONS);
        int bits = (players.allowsIn() ? 0 : PLAYERS_IN) | (players.allowsOut() ? 0 : PLAYERS_OUT)
                | (vehicles.allowsIn() && contraptions.allowsIn() ? 0 : VEHICLES_IN)
                | (vehicles.allowsOut() && contraptions.allowsOut() ? 0 : VEHICLES_OUT);
        return bits != 0 && rules.alliesPass() ? bits | ALLIES_PASS : bits;
    }

    public static boolean solid(int bits) {
        return (bits & SOLID) != 0;
    }

    public static boolean stops(int bits, boolean inside, boolean inVehicle) {
        int players = inside ? PLAYERS_OUT : PLAYERS_IN, vehicles = inside ? VEHICLES_OUT : VEHICLES_IN;
        return (bits & players) != 0 || inVehicle && (bits & vehicles) != 0;
    }
}
