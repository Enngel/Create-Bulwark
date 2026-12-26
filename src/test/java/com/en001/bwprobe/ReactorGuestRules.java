package com.en001.bwprobe;

import com.en001.bulwark.content.reactor.FuelGrade;
import com.en001.bulwark.content.reactor.ReactorCell;
import com.en001.bulwark.content.reactor.ReactorCasingBlock;
import com.en001.bulwark.content.reactor.ReactorControl;
import com.en001.bulwark.content.reactor.ReactorCouplingBlockEntity;
import com.en001.bulwark.content.reactor.ReactorInjectorBlockEntity;
import com.en001.bulwark.content.reactor.ReactorState;
import com.en001.bulwark.core.PassageStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.Map;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class ReactorGuestRules {
    @GameTest(template = "hall", timeoutTicks = 140)
    public static void strangersBringNoMachines(GameTestHelper test) {
        ReactorVesselRules.Vessel v = ReactorVesselRules.Vessel.build(test, new BlockPos(20, 4, 20), 1);
        v.machine(v.axis().offset(2, 0, 0), "reactor_field_coupling", Direction.EAST);
        v.injector(4, "clad_fuel_rod");
        Rig home = Rig.at(test, new BlockPos(23, 4, 20)), theirs = Rig.at(test, new BlockPos(17, 4, 20));
        FakePlayer owner = home.person("VesselOwner"), stranger = theirs.person("VesselStranger");
        PassageStore.setOwner(home.be, owner.getUUID());
        PassageStore.setOwner(theirs.be, stranger.getUUID());
        BlockPos wall = v.axis().west(), at = wall.west(), floor = at.below();
        test.runAfterDelay(50, () -> {
            v.check(v.console().formed() && v.console().mayOperate(owner) && !v.console().mayOperate(stranger), "the reactor is the owner's");
            v.core(FuelGrade.CLAD, ReactorState.RUNNING, 700, 0.5, 50_000_000);
            home.click(stranger, new ItemStack(Rig.item("reactor_field_coupling")), wall, Direction.WEST);
        });
        test.runAfterDelay(100, () -> {
            boolean stands = !v.level().getBlockState(at).isAir();
            v.check(!stands && v.console().mayOperate(owner), "a stranger's coupling stands: %s; the stranger's field holds %.0f FE; the owner may still work the console: %s",
                    stands, theirs.core.feStored(), v.console().mayOperate(owner));
            v.level().setBlockAndUpdate(floor, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            home.click(stranger, new ItemStack(Rig.item("reactor_field_coupling")), floor, Direction.UP);
            v.check(v.level().getBlockState(at).isAir(), "nor turned another way, to be put right with a wrench");
            home.click(stranger, new ItemStack(Rig.item("reactor_circulator")), v.axis().south().west(), Direction.WEST);
            v.check(v.level().getBlockState(v.axis().south().west().west()).isAir(), "nor any other machine");
            home.click(owner, new ItemStack(Rig.item("reactor_circulator")), v.axis().south().west(), Direction.WEST);
            v.check(!v.level().getBlockState(v.axis().south().west().west()).isAir(), "the owner's stands");
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 100)
    public static void strangersTakeNoFuel(GameTestHelper test) {
        ReactorVesselRules.Vessel v = ReactorVesselRules.Vessel.build(test, new BlockPos(3, 2, 4), 1);
        v.machine(v.axis().offset(2, 0, 0), "reactor_field_coupling", Direction.EAST);
        ReactorInjectorBlockEntity in = v.injector(5, "resonant_fuel_rod");
        Rig r = Rig.at(test, new BlockPos(6, 2, 4));
        FakePlayer owner = r.person("RodOwner"), stranger = r.person("RodStranger");
        PassageStore.setOwner(r.be, owner.getUUID());
        test.runAfterDelay(50, () -> {
            v.console().setHandStop(true);
            in.putSpent(FuelGrade.RESONANT);
            int rods = in.fuelStack().getCount();
            BlockPos at = in.getBlockPos();
            for (boolean sneaking : new boolean[]{false, true}) {
                stranger.setShiftKeyDown(sneaking);
                r.click(stranger, ItemStack.EMPTY, at, Direction.SOUTH);
                r.click(stranger, com.simibubi.create.AllItems.WRENCH.asStack(), at, Direction.SOUTH);
            }
            stranger.setShiftKeyDown(false);
            v.check(v.level().getBlockEntity(at) == in && in.fuelStack().getCount() == rods && in.access().getStackInSlot(1).getCount() == 1,
                    "the magazine still holds %d of %d rods and %d spent", in.fuelStack().getCount(), rods, in.access().getStackInSlot(1).getCount());
            r.click(stranger, new ItemStack(Rig.item("resonant_fuel_rod"), 2), at, Direction.SOUTH);
            v.check(in.fuelStack().getCount() == rods + 2, "a gift is welcome: %d", in.fuelStack().getCount());
            r.click(owner, ItemStack.EMPTY, at, Direction.SOUTH);
            owner.setShiftKeyDown(true);
            r.click(owner, ItemStack.EMPTY, at, Direction.SOUTH);
            owner.setShiftKeyDown(false);
            v.check(in.fuelStack().isEmpty() && in.access().getStackInSlot(1).isEmpty(), "the owner takes both");
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 80)
    public static void aStrangeModeInASaveIsHarmless(GameTestHelper test) {
        ReactorVesselRules.Vessel v = ReactorVesselRules.Vessel.build(test, new BlockPos(3, 2, 4), 1);
        ReactorCouplingBlockEntity c = (ReactorCouplingBlockEntity) v.machine(v.axis().offset(2, 0, 0), "reactor_field_coupling", Direction.EAST);
        test.runAfterDelay(30, () -> {
            String found = "";
            for (int value : new int[]{99, -3}) {
                for (BlockEntity be : new BlockEntity[]{v.console(), c}) {
                    CompoundTag good = be.saveWithoutMetadata(v.level().registryAccess()), bad = good.copy(), option = new CompoundTag();
                    option.putInt("ScrollValue", value);
                    bad.put("Option", option);
                    be.loadWithComponents(bad, v.level().registryAccess());
                    try {
                        found += be == c ? c.priority() + " " : v.console().control() + " ";
                    } catch (RuntimeException e) {
                        found += e + " ";
                    }
                    be.loadWithComponents(good, v.level().registryAccess());
                }
            }
            v.check(!found.contains("Exception") && v.console().control() == ReactorControl.SCRAM, "modes read: %s", found);
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 220)
    public static void aSharedWallKeepsStill(GameTestHelper test) {
        ReactorVesselRules.Vessel a = ReactorVesselRules.Vessel.build(test, new BlockPos(10, 4, 20), 1);
        ReactorVesselRules.Vessel[] second = new ReactorVesselRules.Vessel[1];
        test.runAfterDelay(9, () -> second[0] = ReactorVesselRules.Vessel.build(test, new BlockPos(12, 4, 20), 1));
        BlockPos middle = a.axis().east();
        Map<BlockPos, BlockState> seen = new HashMap<>();
        int[] changes = {0};
        test.onEachTick(() -> {
            if (test.getTick() < 50 || test.getTick() > 110) {
                return;
            }
            for (BlockPos p : BlockPos.betweenClosed(middle.offset(0, -1, -1), middle.offset(0, 1, 1))) {
                BlockState s = a.level().getBlockState(p), was = seen.put(p.immutable(), s);
                changes[0] += was != null && was != s ? 1 : 0;
            }
        });
        test.runAfterDelay(115, () -> {
            a.check(a.console().formed() && second[0].console().formed(), "both stand: %s %s", a.console().formed(), second[0].console().formed());
            a.check(changes[0] == 0, "the shared wall changed %d times in 3 s", changes[0]);
            a.level().destroyBlock(middle, false);
        });
        test.runAfterDelay(145, () -> {
            a.check(!a.console().formed() && !second[0].console().formed(), "without it neither does");
            a.level().setBlockAndUpdate(middle, Rig.block("reactor_casing"));
        });
        test.runAfterDelay(175, () -> {
            a.check(a.console().formed() && second[0].console().formed(), "with it both do again");
            a.level().destroyBlock(a.console().getBlockPos(), false);
        });
        test.runAfterDelay(205, () -> {
            int dressed = 0;
            for (BlockPos p : BlockPos.betweenClosed(middle.offset(0, -1, -1), middle.offset(0, 1, 1))) {
                dressed += a.level().getBlockState(p).getValue(ReactorCasingBlock.CELL) == ReactorCell.NONE ? 0 : 1;
            }
            a.check(second[0].console().formed() && dressed == 9, "the other keeps its wall: %d of 9", dressed);
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 120)
    public static void finsCoolOneReactor(GameTestHelper test) {
        ReactorVesselRules.Vessel a = ReactorVesselRules.Vessel.build(test, new BlockPos(10, 4, 20), 1);
        ReactorVesselRules.Vessel b = ReactorVesselRules.Vessel.build(test, new BlockPos(14, 4, 20), 1);
        ReactorVesselRules.Vessel bare = ReactorVesselRules.Vessel.build(test, new BlockPos(24, 4, 20), 1);
        for (int y = -1; y <= 1; y++) {
            a.level().setBlockAndUpdate(a.axis().offset(2, y, 0), Rig.block("radiator_fins"));
        }
        ReactorVesselRules.Vessel[] all = {a, b, bare};
        test.runAfterDelay(50, () -> {
            for (ReactorVesselRules.Vessel v : all) {
                v.console().setHandStop(true);
                v.core(FuelGrade.CRUDE, ReactorState.OFF, 800, 0, 0);
            }
        });
        test.runAfterDelay(90, () -> {
            double none = bare.console().core().temperature(), ta = a.console().core().temperature(), tb = b.console().core().temperature();
            a.check(Math.min(ta, tb) < none - 0.5, "the fins cool: %.2f and %.2f, %.2f without", ta, tb, none);
            a.check(Math.max(ta, tb) > none - 0.01, "but not both: %.2f and %.2f, %.2f without", ta, tb, none);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 120)
    public static void aConsoleTakenOutWhileRunning(GameTestHelper test) {
        ReactorVesselRules.Vessel v = ReactorVesselRules.Vessel.build(test, new BlockPos(3, 2, 4), 1);
        v.machine(v.axis().offset(2, 0, 0), "reactor_field_coupling", Direction.EAST);
        ReactorInjectorBlockEntity in = v.injector(5, "clad_fuel_rod");
        Rig r = Rig.at(test, new BlockPos(6, 2, 4));
        BlockPos at = v.console().getBlockPos();
        BlockState console = v.level().getBlockState(at);
        double[] fe = {0};
        int[] rods = {0};
        test.runAfterDelay(50, () -> {
            v.core(FuelGrade.CLAD, ReactorState.RUNNING, 900, 1.0, 100_000_000);
            v.level().destroyBlock(at, true);
            rods[0] = in.fuelStack().getCount();
            fe[0] = r.number("feInTotal");
            v.check(v.dressed() == 0, "%d casings still look formed", v.dressed());
        });
        test.runAfterDelay(80, () -> {
            v.check(r.number("feInTotal") == fe[0], "no FE arrives without a console");
            v.level().setBlockAndUpdate(at, console);
        });
        test.runAfterDelay(84, () -> {
            var next = ((com.en001.bulwark.content.reactor.ReactorConsoleBlockEntity) v.level().getBlockEntity(at)).core();
            v.check(next.buffer() < 1_000_000 && next.temperature() < 30 && in.fuelStack().getCount() + (next.charge() > 0 ? 1 : 0) <= rods[0],
                    "the new one: %d FE, %.0f degrees, %d rods wait", next.buffer(), next.temperature(), in.fuelStack().getCount());
            test.succeed();
        });
    }

    private ReactorGuestRules() {
    }
}
