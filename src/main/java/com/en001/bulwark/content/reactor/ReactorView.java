package com.en001.bulwark.content.reactor;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

import java.util.List;

public final class ReactorView {
    private ReactorState state = ReactorState.OFF;
    private FuelGrade grade;
    private double level, temperature = ReactorRules.AMBIENT, buffer, charge, fouling, used, flow, fins;
    private long sent, asked, full;
    private int secondsLeft, trips, waiting, injectors, couplings, missing;
    private boolean blocked, flushing;
    private ReactorStructure.Problem problem = ReactorStructure.Problem.NEEDS_CHANNEL;
    private BlockPos wrong;

    private float rods, rodsBefore, heat, heatBefore, load, loadBefore, vents, ventsBefore, handle, handleBefore;
    private boolean eased;

    boolean fill(ReactorConsoleBlockEntity be) {
        ReactorCore c = be.core();
        CompoundTag before = new CompoundTag();
        write(before);
        state = c.state();
        grade = c.grade();
        level = round(c.level(), 500);
        temperature = Math.round(c.temperature());
        buffer = c.bufferCapacity() > 0 ? round(Math.min(1.0, (double) c.buffer() / c.bufferCapacity()), 100) : 0;
        charge = round(c.chargeShare(), 100);
        long made = Math.max(c.made(), 1);
        secondsLeft = c.made() > 0 ? (int) Math.min(359_999, c.charge() / made / 20) : -1;
        fouling = round(c.fouling(), 100);
        used = round(be.coolantUsedAverage(), 10);
        flow = round(be.coolantFlowAverage(), 10);
        fins = round(be.fins(), 10);
        sent = be.sentAverage();
        asked = be.askedAverage();
        full = c.fullOutput();
        trips = c.trips();
        waiting = be.fuelWaiting();
        injectors = be.injectorCount();
        couplings = be.couplingCount();
        blocked = c.spentBlocked();
        flushing = c.flushing();
        problem = be.problem();
        wrong = be.wrong();
        missing = be.missing();
        CompoundTag after = new CompoundTag();
        write(after);
        return !after.equals(before);
    }

    private static double round(double v, double steps) {
        return Math.round(v * steps) / steps;
    }

    void write(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putByte("S", (byte) state.ordinal());
        if (grade != null) {
            t.putByte("G", (byte) grade.ordinal());
        }
        t.putFloat("L", (float) level);
        t.putFloat("T", (float) temperature);
        t.putFloat("B", (float) buffer);
        t.putFloat("C", (float) charge);
        t.putInt("Left", secondsLeft);
        t.putFloat("F", (float) fouling);
        t.putFloat("U", (float) used);
        t.putFloat("W", (float) flow);
        t.putFloat("Fins", (float) fins);
        t.putLong("Sent", sent);
        t.putLong("Asked", asked);
        t.putLong("Full", full);
        t.putInt("Trips", trips);
        t.putInt("Wait", waiting);
        t.putInt("In", injectors);
        t.putInt("Out", couplings);
        t.putBoolean("Blocked", blocked);
        t.putBoolean("Flush", flushing);
        t.putByte("P", (byte) problem.ordinal());
        t.putInt("Missing", missing);
        if (wrong != null) {
            t.putLong("At", wrong.asLong());
        }
        tag.put("View", t);
    }

    void read(CompoundTag tag) {
        CompoundTag t = tag.getCompound("View");
        state = ReactorState.byOrdinal(t.getByte("S"));
        grade = t.contains("G") ? FuelGrade.values()[Math.floorMod(t.getByte("G"), FuelGrade.values().length)] : null;
        level = t.getFloat("L");
        temperature = t.getFloat("T");
        buffer = t.getFloat("B");
        charge = t.getFloat("C");
        secondsLeft = t.getInt("Left");
        fouling = t.getFloat("F");
        used = t.getFloat("U");
        flow = t.getFloat("W");
        fins = t.getFloat("Fins");
        sent = t.getLong("Sent");
        asked = t.getLong("Asked");
        full = t.getLong("Full");
        trips = t.getInt("Trips");
        waiting = t.getInt("Wait");
        injectors = t.getInt("In");
        couplings = t.getInt("Out");
        blocked = t.getBoolean("Blocked");
        flushing = t.getBoolean("Flush");
        problem = ReactorStructure.Problem.values()[Math.floorMod(t.getByte("P"), ReactorStructure.Problem.values().length)];
        missing = t.getInt("Missing");
        wrong = t.contains("At") ? BlockPos.of(t.getLong("At")) : null;
    }

    void pose(ReactorState shown, double share, double degrees) {
        state = shown;
        grade = FuelGrade.CRUDE;
        level = share;
        temperature = degrees;
        full = grade.output(1);
        sent = Math.round(share * full);
        problem = ReactorStructure.Problem.NONE;
    }

    public ReactorState state() {
        return state;
    }

    public FuelGrade grade() {
        return grade;
    }

    public double level() {
        return level;
    }

    public double temperature() {
        return temperature;
    }

    public double bufferShare() {
        return buffer;
    }

    public double chargeShare() {
        return charge;
    }

    public double fouling() {
        return fouling;
    }

    public double coolantUsed() {
        return used;
    }

    public double coolantFlow() {
        return flow;
    }

    public long sent() {
        return sent;
    }

    public long asked() {
        return asked;
    }

    public long full() {
        return full;
    }

    public double load() {
        return full > 0 ? ReactorRules.clamp((double) sent / full, 0, 1) : 0;
    }

    public int waiting() {
        return waiting;
    }

    public ReactorStructure.Problem problem() {
        return problem;
    }

    public static double heatShare(double temperature) {
        return ReactorRules.clamp((temperature - ReactorRules.AMBIENT) / (ReactorRules.TRIP - ReactorRules.AMBIENT), 0, 1);
    }

    public float rods(float partial) {
        return rodsBefore + (rods - rodsBefore) * partial;
    }

    public float heat(float partial) {
        return heatBefore + (heat - heatBefore) * partial;
    }

    public float load(float partial) {
        return loadBefore + (load - loadBefore) * partial;
    }

    public float vents(float partial) {
        return ventsBefore + (vents - ventsBefore) * partial;
    }

    public float handle(float partial) {
        return handleBefore + (handle - handleBefore) * partial;
    }

    public int lamp() {
        return switch (state) {
            case OFF -> 0x3A3F45;
            case NO_FUEL, WARMING -> 0xFFBF33;
            case RUNNING -> temperature >= ReactorRules.HOT ? 0xFF8A33 : 0x66E07A;
            case STANDBY -> 0x5ED9FF;
            case TRIPPED, LOCKED -> 0xFF5933;
        };
    }

    void tick(Level world, BlockPos axis, int stages, boolean formed, boolean handStop) {
        handleBefore = handle;
        rodsBefore = rods;
        heatBefore = heat;
        loadBefore = load;
        ventsBefore = vents;
        boolean dropped = state != ReactorState.RUNNING && state != ReactorState.STANDBY;
        float wantRods = formed ? (float) level : 0f;
        float wantVents = formed && state == ReactorState.TRIPPED && temperature > ReactorRules.RESTART ? 1f : 0f;
        float ease = eased ? 1f : 0f;
        rods += (wantRods - rods) * (ease == 0f ? 1f : dropped ? 0.6f : 0.15f);
        heat += ((float) heatShare(temperature) - heat) * (ease == 0f ? 1f : 0.2f);
        load += ((float) load() - load) * (ease == 0f ? 1f : 0.2f);
        vents += (wantVents - vents) * (ease == 0f ? 1f : wantVents > vents ? 0.5f : 0.08f);
        handle += ((handStop ? 1f : 0f) - handle) * (ease == 0f ? 1f : 0.4f);
        eased = true;
        if (formed) {
            steam(world, axis.above(stages), world.random);
        }
    }

    private void steam(Level world, BlockPos head, RandomSource random) {
        double x = head.getX() + 0.5, y = head.getY(), z = head.getZ() + 0.5;
        if (state == ReactorState.TRIPPED && temperature > ReactorRules.RESTART) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                world.addParticle(ParticleTypes.CLOUD, x + d.getStepX() * 0.55, y + 0.75, z + d.getStepZ() * 0.55,
                        d.getStepX() * 0.28 + random.nextGaussian() * 0.02, 0.14, d.getStepZ() * 0.28 + random.nextGaussian() * 0.02);
            }
        } else if (used > 0.5 && !flushing && random.nextFloat() < Math.min(0.5, used / 160.0)) {
            int corner = random.nextInt(4);
            world.addParticle(ParticleTypes.CLOUD, x + (corner % 2 == 0 ? -1.3 : 1.3), y + 1.0, z + (corner < 2 ? -1.3 : 1.3),
                    0, 0.06, 0);
        }
        if (temperature > ReactorRules.HOT && random.nextInt(6) == 0) {
            world.addParticle(ParticleTypes.LARGE_SMOKE, x + random.nextGaussian() * 0.3, y + 1.0, z + random.nextGaussian() * 0.3, 0, 0.03, 0);
        }
    }

    Component problemText(Level world, BlockPos console) {
        if (problem == ReactorStructure.Problem.NONE) {
            return Component.translatable("create_bulwark.reactor.complete");
        }
        String at = wrong == null ? "" : wrong.getX() + " " + wrong.getY() + " " + wrong.getZ();
        return Component.translatable("create_bulwark.reactor.problem." + problem.name().toLowerCase(java.util.Locale.ROOT), at, missing);
    }

    private static void line(List<Component> out, MutableComponent text, ChatFormatting colour) {
        out.add(Component.literal("    ").append(text.withStyle(colour)));
    }

    boolean goggles(List<Component> out, Level world, BlockPos console, boolean formed, boolean handStop, boolean sneaking) {
        out.add(Component.literal("    ").append(Component.translatable("create_bulwark.reactor")));
        if (!formed) {
            line(out, problemText(world, console).copy(), ChatFormatting.RED);
            line(out, Component.translatable("create_bulwark.reactor.guide"), ChatFormatting.GRAY);
            if (world != null && world.isClientSide) {
                com.en001.bulwark.client.block.ReactorGuide.show(world, console);
            }
            return true;
        }
        line(out, Component.translatable(handStop && state == ReactorState.OFF ? "create_bulwark.reactor.state.hand_stop" : state.key()),
                state == ReactorState.RUNNING ? ChatFormatting.GREEN : state == ReactorState.TRIPPED || state == ReactorState.LOCKED
                        ? ChatFormatting.RED : ChatFormatting.GOLD);
        line(out, Component.translatable("create_bulwark.reactor.core", (int) temperature, (int) ReactorRules.TRIP),
                temperature >= ReactorRules.HOT ? ChatFormatting.RED : ChatFormatting.GRAY);
        if (grade != null) {
            line(out, Component.translatable("create_bulwark.reactor.output", ReactorText.fe(sent), ReactorText.fe(full),
                    ReactorText.percent(level)), ChatFormatting.AQUA);
            MutableComponent fuel = Component.translatable("create_bulwark.reactor.fuel", Component.translatable(grade.key()),
                    ReactorText.percent(charge), waiting);
            line(out, secondsLeft >= 0 ? fuel.append(" ").append(Component.translatable("create_bulwark.reactor.left",
                    ReactorText.time(secondsLeft))) : fuel, ChatFormatting.GRAY);
        }
        line(out, Component.translatable("create_bulwark.reactor.cooling", ReactorText.trim(used), ReactorText.trim(flow),
                ReactorText.trim(fins)), ChatFormatting.GRAY);
        if (fouling > 0 || flushing) {
            line(out, Component.translatable(flushing ? "create_bulwark.reactor.flushing" : "create_bulwark.reactor.fouling",
                    ReactorText.percent(fouling)), fouling > 0.5 ? ChatFormatting.GOLD : ChatFormatting.GRAY);
        }
        if (sneaking) {
            line(out, Component.translatable("create_bulwark.reactor.buffer", ReactorText.percent(buffer), trips), ChatFormatting.GRAY);
        }
        if (injectors == 0) {
            line(out, Component.translatable("create_bulwark.reactor.no_injector"), ChatFormatting.RED);
        } else if (blocked) {
            line(out, Component.translatable("create_bulwark.reactor.blocked"), ChatFormatting.RED);
        }
        if (couplings == 0) {
            line(out, Component.translatable("create_bulwark.reactor.no_coupling"), ChatFormatting.RED);
        }
        return true;
    }
}
