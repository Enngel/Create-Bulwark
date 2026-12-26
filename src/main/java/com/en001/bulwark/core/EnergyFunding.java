package com.en001.bulwark.core;

final class EnergyFunding {
    record State(double actualPaid, double funded, int shortTicks) {
    }

    private EnergyFunding() {
    }

    static State advance(double actualPaid, int shortTicks, boolean enabled, int graceTicks, boolean graceReserveRecharged) {
        if (!enabled) {
            return new State(1.0, 1.0, 0);
        }
        if (actualPaid >= 0.999) {
            return new State(actualPaid, 1.0, graceReserveRecharged ? 0 : shortTicks);
        }
        int nextShortTicks = Math.min(shortTicks, graceTicks) + 1;
        return new State(actualPaid, EnergyModel.fundedFraction(actualPaid, nextShortTicks, graceTicks), nextShortTicks);
    }
}
