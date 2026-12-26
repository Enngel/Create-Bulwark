package com.en001.bulwark.content.reactor;

import net.minecraft.nbt.CompoundTag;

public final class ReactorCore {
    public interface Supply {
        FuelGrade take(FuelGrade preferred);

        boolean eject(FuelGrade grade);
    }

    public record Inputs(int stages, boolean run, double limit, long demand, double fins, double coolant, double burner) {
    }

    ReactorState state = ReactorState.OFF;
    FuelGrade grade;
    long charge;
    long buffer;
    double level;
    double temperature = ReactorRules.AMBIENT;
    double decayHeat;
    double fouling;
    int trips;
    int healthyTicks;
    int tripTicks;
    FuelGrade spent;
    private int fullTicks;
    private double warmDebt;

    private long made;
    private double coolantUsed;
    private boolean flushing;
    private int stages = 1;

    public void tick(Inputs in, Supply supply) {
        stages = Math.max(1, Math.min(ReactorRules.MAX_STAGES, in.stages()));
        made = 0;
        coolantUsed = 0;
        flushing = false;
        if (spent != null && supply.eject(spent)) {
            spent = null;
        }
        advanceState(in, supply);
        double heat = react(in, supply);
        cool(in, heat);
        if (temperature >= ReactorRules.TRIP && state != ReactorState.TRIPPED && state != ReactorState.LOCKED) {
            trip(supply);
        }
    }

    private void advanceState(Inputs in, Supply supply) {
        if (state == ReactorState.TRIPPED) {
            level = 0;
            tripTicks++;
            if (tripTicks < ReactorRules.TRIP_TICKS || temperature > ReactorRules.RESTART) {
                return;
            }
            if (trips >= ReactorRules.LOCKOUT_TRIPS) {
                state = ReactorState.LOCKED;
                return;
            }
            state = ReactorState.OFF;
        }
        if (state == ReactorState.LOCKED) {
            level = 0;
            return;
        }
        if (!in.run()) {
            state = ReactorState.OFF;
            level = 0;
            return;
        }
        if (charge <= 0 && !load(supply)) {
            state = ReactorState.NO_FUEL;
            level = 0;
            return;
        }
        boolean hot = temperature >= ReactorRules.IGNITION;
        switch (state) {
            case OFF, NO_FUEL -> state = wantsPower() ? hot ? ReactorState.RUNNING : ReactorState.WARMING : ReactorState.STANDBY;
            case WARMING -> state = hot ? ReactorState.RUNNING : ReactorState.WARMING;
            case RUNNING -> {
                if (temperature < ReactorRules.DROPOUT) {
                    state = ReactorState.WARMING;
                } else if (fullTicks > ReactorRules.STANDBY_AFTER) {
                    state = ReactorState.STANDBY;
                }
            }
            case STANDBY -> {
                if (buffer < ReactorRules.STANDBY_UNTIL * bufferCapacity()) {
                    state = hot ? ReactorState.RUNNING : ReactorState.WARMING;
                }
            }
            default -> {
            }
        }
        if (state == ReactorState.RUNNING && healthyTicks < ReactorRules.HEALTHY_TICKS && ++healthyTicks == ReactorRules.HEALTHY_TICKS) {
            trips = 0;
        }
    }

    private boolean wantsPower() {
        return buffer < ReactorRules.BUFFER_TARGET * bufferCapacity();
    }

    private double react(Inputs in, Supply supply) {
        if (grade == null) {
            level = 0;
            return lag(0, 0);
        }
        long full = grade.output(stages);
        long capacity = bufferCapacity();
        double target = 0;
        if (state.reacting()) {
            double want = (Math.min(Math.max(0, in.demand()), full) + (ReactorRules.BUFFER_TARGET * capacity - buffer) / 200.0) / full;
            double top = Math.min(ReactorRules.clamp(in.limit(), grade.minLevel, 1.0), ReactorRules.levelCap(temperature, fouling));
            target = Math.min(top, ReactorRules.clamp(want, grade.minLevel, 1.0));
        }
        level += ReactorRules.clamp(target - level, -grade.fallPerSecond / 20.0, grade.risePerSecond / 20.0);
        level = ReactorRules.clamp(level, 0.0, 1.0);
        FuelGrade burning = grade;
        double heat = lag(level * burning.heat(stages), burning.decayShare);
        long asked = (long) Math.floor(level * full);
        made = burn(asked, supply);
        long over = Math.max(0, buffer + made - Math.max(capacity, buffer));
        buffer += made - over;
        fullTicks = over > 0 ? fullTicks + 1 : 0;
        heat += (double) over / full * burning.heat(stages) * 0.5;
        if (state == ReactorState.WARMING && grade != null) {
            heat += ReactorRules.mass(stages) * (grade.warmPerSecond + Math.max(0, in.burner())) / 20.0;
            warmDebt += grade.itemEnergy() / (grade.warmItemSeconds * 20.0);
            long pay = (long) Math.floor(warmDebt);
            warmDebt -= pay;
            burn(pay, supply);
        }
        return heat;
    }

    private double lag(double heat, double share) {
        double now = (1.0 - share) * heat + decayHeat;
        decayHeat += (share * heat - decayHeat) / 1200.0;
        if (decayHeat < 1.0e-6) {
            decayHeat = 0;
        }
        return now;
    }

    private long burn(long amount, Supply supply) {
        long got = 0;
        FuelGrade burning = grade;
        while (got < amount && charge > 0) {
            long part = Math.min(amount - got, charge);
            charge -= part;
            got += part;
            if (charge == 0) {
                spend(supply);
                if (!load(supply) || grade != burning) {
                    break;
                }
            }
        }
        return got;
    }

    private void spend(Supply supply) {
        fouling = Math.min(1.0, fouling + grade.foulingPerItem);
        if (!supply.eject(grade)) {
            spent = grade;
        }
    }

    private boolean load(Supply supply) {
        if (spent != null) {
            return false;
        }
        FuelGrade next = supply.take(grade);
        if (next == null) {
            return false;
        }
        if (grade != null && next != grade) {
            level = ReactorRules.clamp(level * grade.output(stages) / next.output(stages), 0.0, 1.0);
        }
        grade = next;
        charge = next.itemEnergy();
        return true;
    }

    private void cool(Inputs in, double heat) {
        double coolant = Math.max(0, in.coolant());
        double water = coolant * ReactorRules.valve(temperature);
        if (fouling > 0 && !state.reacting() && temperature < ReactorRules.FLUSH_BELOW && state != ReactorState.WARMING
                && coolant >= ReactorRules.FLUSH_MB) {
            flushing = true;
            water = ReactorRules.FLUSH_MB;
            fouling = Math.max(0, fouling - ReactorRules.FLUSH_PER_SECOND / 20.0);
        }
        coolantUsed = water;
        double loss = ReactorRules.dryCooling(stages, in.fins(), temperature, fouling)
                + (flushing ? 0 : water * ReactorRules.HU_PER_MB);
        temperature += (heat - loss) / ReactorRules.mass(stages);
        if (venting()) {
            temperature -= ReactorRules.VENT_PER_SECOND / 20.0;
        }
        temperature = Math.max(ReactorRules.AMBIENT, temperature);
    }

    private void trip(Supply supply) {
        state = ReactorState.TRIPPED;
        level = 0;
        decayHeat *= 0.2;
        tripTicks = 0;
        trips++;
        healthyTicks = 0;
        if (charge > 0) {
            charge = 0;
            spend(supply);
        }
    }

    public void open() {
        if (state != ReactorState.TRIPPED && state != ReactorState.LOCKED) {
            state = ReactorState.OFF;
        }
        level = 0;
        buffer = 0;
        made = 0;
        coolantUsed = 0;
        flushing = false;
        fullTicks = 0;
    }

    public void coolOpen() {
        lag(0, 0);
        temperature = Math.max(ReactorRules.AMBIENT, temperature - 0.5);
    }

    public boolean reset() {
        trips = 0;
        healthyTicks = 0;
        if (state != ReactorState.LOCKED) {
            return false;
        }
        state = ReactorState.OFF;
        return true;
    }

    public long drain(long amount) {
        long got = Math.max(0, Math.min(amount, buffer));
        buffer -= got;
        return got;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("State", state.ordinal());
        if (grade != null) {
            tag.putString("Fuel", grade.id());
        }
        if (spent != null) {
            tag.putString("Spent", spent.id());
        }
        tag.putLong("Charge", charge);
        tag.putLong("Buffer", buffer);
        tag.putDouble("Level", level);
        tag.putDouble("Temperature", temperature);
        tag.putDouble("DecayHeat", decayHeat);
        tag.putDouble("Fouling", fouling);
        tag.putDouble("WarmDebt", warmDebt);
        tag.putInt("Trips", trips);
        tag.putInt("Healthy", healthyTicks);
        tag.putInt("TripTicks", tripTicks);
        tag.putInt("FullTicks", fullTicks);
        return tag;
    }

    public void load(CompoundTag tag) {
        state = ReactorState.byOrdinal(tag.getInt("State"));
        grade = FuelGrade.byId(tag.getString("Fuel"));
        spent = FuelGrade.byId(tag.getString("Spent"));
        charge = grade == null ? 0 : Math.max(0, Math.min(grade.itemEnergy(), tag.getLong("Charge")));
        buffer = grade == null ? 0 : Math.max(0, tag.getLong("Buffer"));
        level = ReactorRules.clamp(tag.getDouble("Level"), 0.0, 1.0);
        temperature = ReactorRules.clamp(tag.getDouble("Temperature"), ReactorRules.AMBIENT, 2.0 * ReactorRules.TRIP);
        decayHeat = Math.max(0.0, finite(tag.getDouble("DecayHeat")));
        fouling = ReactorRules.clamp(tag.getDouble("Fouling"), 0.0, 1.0);
        warmDebt = ReactorRules.clamp(tag.getDouble("WarmDebt"), 0.0, 1.0);
        trips = Math.max(0, tag.getInt("Trips"));
        healthyTicks = Math.max(0, tag.getInt("Healthy"));
        tripTicks = Math.max(0, tag.getInt("TripTicks"));
        fullTicks = Math.max(0, tag.getInt("FullTicks"));
    }

    private static double finite(double v) {
        return Double.isFinite(v) ? v : 0.0;
    }

    public ReactorState state() {
        return state;
    }

    public FuelGrade grade() {
        return grade;
    }

    public long charge() {
        return charge;
    }

    public double chargeShare() {
        return grade == null ? 0 : (double) charge / grade.itemEnergy();
    }

    public long buffer() {
        return buffer;
    }

    public long bufferCapacity() {
        return grade == null ? 0 : grade.output(stages) * ReactorRules.BUFFER_TICKS;
    }

    public double level() {
        return level;
    }

    public double temperature() {
        return temperature;
    }

    public double fouling() {
        return fouling;
    }

    public int trips() {
        return trips;
    }

    public long made() {
        return made;
    }

    public long fullOutput() {
        return grade == null ? 0 : grade.output(stages);
    }

    public double coolantUsed() {
        return coolantUsed;
    }

    public boolean flushing() {
        return flushing;
    }

    public boolean venting() {
        return state == ReactorState.TRIPPED && temperature > ReactorRules.RESTART;
    }

    public boolean spentBlocked() {
        return spent != null;
    }
}
