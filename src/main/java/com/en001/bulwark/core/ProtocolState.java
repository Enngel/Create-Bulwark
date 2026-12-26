package com.en001.bulwark.core;

final class ProtocolState {
    private static final int LONGEST = 12_000;
    static final int QUIET = 1200, CALM = 200;
    static final double AUTOMATIC_OVERHEAD = 1.1;

    private Protocol chosen = Protocol.BALANCED;
    private Protocol asked;
    private Protocol running = Protocol.BALANCED;
    private Protocol leaving = Protocol.BALANCED;
    private long readyAt = Long.MIN_VALUE / 2;

    Protocol chosen() {
        return chosen;
    }

    Protocol running() {
        return running;
    }

    boolean changing(long now) {
        return now < readyAt && readyAt - now <= LONGEST;
    }

    boolean choose(Protocol p) {
        Protocol v = p == null ? Protocol.BALANCED : p;
        if (v == chosen) {
            return false;
        }
        chosen = v;
        return true;
    }

    void ask(Protocol p) {
        asked = p;
    }

    private Protocol goal() {
        return asked != null ? asked : chosen;
    }

    boolean tick(boolean sensor, long ticksSinceHit, double fraction, int changeover, long now) {
        Protocol goal = goal();
        Protocol want = goal != Protocol.AUTOMATIC ? goal : !sensor ? Protocol.BALANCED : automatic(ticksSinceHit, fraction);
        if (want == running || changing(now) && goal == Protocol.AUTOMATIC) {
            return false;
        }
        leaving = running;
        running = want;
        readyAt = now + Math.max(0, changeover);
        return true;
    }

    private static Protocol automatic(long ticksSinceHit, double fraction) {
        if (ticksSinceHit <= CALM) {
            return Protocol.FORTIFY;
        }
        return fraction < 0.95 ? Protocol.RECOVERY : ticksSinceHit > QUIET ? Protocol.CONSERVATION : Protocol.BALANCED;
    }

    double upkeep(long now) {
        double u = changing(now) ? Math.max(running.upkeep(), leaving.upkeep()) : running.upkeep();
        return goal() == Protocol.AUTOMATIC ? u * AUTOMATIC_OVERHEAD : u;
    }

    double damage(long now) {
        return changing(now) ? Math.max(running.damage(), leaving.damage()) : running.damage();
    }

    double regen(long ticksSinceHit, long now) {
        double r = running.regen(ticksSinceHit);
        return changing(now) ? Math.min(r, leaving.regen(ticksSinceHit)) : r;
    }

    void load(String chosenId, String runningId, long ready) {
        chosen = Protocol.parse(chosenId, Protocol.BALANCED);
        running = Protocol.parse(runningId, chosen == Protocol.AUTOMATIC ? Protocol.BALANCED : chosen);
        leaving = running;
        readyAt = ready;
    }

    long readyAt() {
        return readyAt;
    }
}
