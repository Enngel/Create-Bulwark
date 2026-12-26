package com.en001.bulwark.core;

import com.en001.bulwark.shape.PerkAbility;

final class PerkCues {
    enum Cue {
        NONE,
        WORKS,
        ENDS
    }

    private static final long NEVER = Long.MIN_VALUE / 2;

    private PerkAbility watched = PerkAbility.NONE;
    private double before;
    private long usedBefore = NEVER, last = NEVER;
    private boolean armed = true;

    Cue step(PerkAbility ability, double shown, long used, long now) {
        if (ability != watched || now < last) {
            watched = ability;
            before = shown;
            usedBefore = used;
            last = NEVER;
            armed = shown < 0.1;
            return Cue.NONE;
        }
        boolean worked = used > usedBefore, rose = shown > 0.5 && before <= 0.5, fell = shown <= 0.5 && before > 0.5;
        Cue cue = switch (ability) {
            case HIT_CAP, COOL_HITS -> worked ? after(30, now, Cue.WORKS) : Cue.NONE;
            case CHAIN_BLAST -> worked && before > 0.5 ? after(20, now, Cue.WORKS) : Cue.NONE;
            case ELASTIC -> shown > before + 0.02 ? after(25, now, Cue.WORKS) : Cue.NONE;
            case MEMORY -> shown > 0.99 && before <= 0.99 ? after(100, now, Cue.WORKS) : Cue.NONE;
            case RAM_ENERGY -> shown > before + 0.05 ? after(40, now, Cue.WORKS) : Cue.NONE;
            case SENTRY, HEARTH, DOCK -> rose ? after(300, now, Cue.WORKS) : Cue.NONE;
            case SLIPSTREAM -> armed && shown > 0.35 ? after(200, now, Cue.WORKS) : Cue.NONE;
            case SILENT -> rose ? after(60, now, Cue.WORKS) : fell ? after(20, now, Cue.ENDS) : Cue.NONE;
            case NONE, REBOUND, DEEP_SKIRT, FEATHER, SECOND_DAWN -> Cue.NONE;
        };
        if (ability == PerkAbility.SLIPSTREAM) {
            armed = cue == Cue.NONE && (armed || shown < 0.1);
        }
        before = shown;
        usedBefore = used;
        return cue;
    }

    private Cue after(int rest, long now, Cue cue) {
        if (now - last < rest) {
            return Cue.NONE;
        }
        last = now;
        return cue;
    }

    void reset() {
        watched = PerkAbility.NONE;
    }
}
