package com.en001.bwprobe;

import com.en001.bulwark.content.anchor.AnchorLink;
import com.en001.bulwark.content.energy.MooringCouplerBlock;
import com.en001.bulwark.content.energy.MooringCouplerBlockEntity;
import com.en001.bulwark.content.reactor.FuelGrade;
import com.en001.bulwark.content.reactor.ReactorCasingBlock;
import com.en001.bulwark.content.reactor.ReactorCell;
import com.en001.bulwark.content.reactor.ReactorCirculatorBlockEntity;
import com.en001.bulwark.content.reactor.ReactorConsoleBlockEntity;
import com.en001.bulwark.content.reactor.ReactorInjectorBlockEntity;
import com.en001.bulwark.content.reactor.ReactorState;
import com.en001.bulwark.content.reactor.ReactorStructure;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.core.io.ComputerAccess;
import com.en001.bulwark.registry.AnchorRegistry;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class ReactorVesselRules {
    record Vessel(GameTestHelper test, ServerLevel level, BlockPos axis, int stages, ReactorConsoleBlockEntity console) {
        static Vessel build(GameTestHelper test, BlockPos local, int stages) {
            ServerLevel level = test.getLevel();
            BlockPos axis = test.absolutePos(local), console = axis.north();
            for (BlockPos p : BlockPos.betweenClosed(axis.offset(-1, -1, -1), axis.offset(1, stages, 1))) {
                level.setBlockAndUpdate(p, switch (ReactorStructure.wanted(console, axis, stages, p)) {
                    case CONSOLE -> facing("field_reactor_console", Direction.NORTH);
                    case CHANNEL -> Rig.block("reactor_fuel_channel");
                    case DRIVE -> Rig.block("reactor_rod_drive");
                    default -> Rig.block("reactor_casing");
                });
            }
            return new Vessel(test, level, axis, stages, (ReactorConsoleBlockEntity) level.getBlockEntity(console));
        }

        void core(FuelGrade grade, ReactorState state, double temperature, double at, long buffer) {
            CompoundTag t = new CompoundTag();
            t.putInt("State", state.ordinal());
            t.putString("Fuel", grade.id());
            t.putLong("Charge", grade.itemEnergy());
            t.putLong("Buffer", buffer);
            t.putDouble("Level", at);
            t.putDouble("Temperature", temperature);
            console.core().load(t);
        }

        BlockEntity machine(BlockPos at, String id, Direction out) {
            level.setBlockAndUpdate(at, facing(id, out));
            return level.getBlockEntity(at);
        }

        ReactorInjectorBlockEntity injector(int rods, String fuel) {
            ReactorInjectorBlockEntity in = (ReactorInjectorBlockEntity) machine(axis.offset(0, 0, 2), "reactor_fuel_injector", Direction.SOUTH);
            if (rods > 0) {
                in.access().insertItem(0, new ItemStack(Rig.item(fuel), rods), false);
            }
            return in;
        }

        int dressed() {
            int n = 0;
            for (BlockPos p : BlockPos.betweenClosed(axis.offset(-1, -1, -1), axis.offset(1, stages, 1))) {
                BlockState s = level.getBlockState(p);
                n += s.getBlock() instanceof ReactorCasingBlock && s.getValue(ReactorCasingBlock.CELL) != ReactorCell.NONE ? 1 : 0;
            }
            return n;
        }

        int casings() {
            return 9 * (stages + 2) - stages - 2;
        }

        void check(boolean ok, String text, Object... args) {
            String s = String.format(java.util.Locale.ROOT, text, args);
            System.out.println("PROBE " + test.testInfo.getTestName() + " t=" + test.getTick() + " " + (ok ? "ok   " : "FAIL ") + s);
            test.assertTrue(ok, s);
        }
    }

    private static BlockState facing(String id, Direction out) {
        return Rig.block(id).setValue(BlockStateProperties.HORIZONTAL_FACING, out);
    }

    private static Map<String, Integer> blocks(ServerLevel level, Iterable<BlockPos> where) {
        Map<String, Integer> out = new TreeMap<>();
        for (BlockPos p : where) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir()) {
                out.merge(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(), 1, Integer::sum);
            }
        }
        return out;
    }

    private static int onTheGround(GameTestHelper test) {
        return test.getLevel().getEntitiesOfClass(ItemEntity.class, test.getBounds().inflate(4), ItemEntity::isAlive).stream()
                .filter(e -> BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).getNamespace().equals("create_bulwark"))
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static int onTheGround(GameTestHelper test, String item) {
        return test.getLevel().getEntitiesOfClass(ItemEntity.class, test.getBounds().inflate(4), ItemEntity::isAlive).stream()
                .filter(e -> e.getItem().is(Rig.item(item))).mapToInt(e -> e.getItem().getCount()).sum();
    }

    @GameTest(template = "room", timeoutTicks = 100)
    public static void aVesselFormsAndComesApart(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(4, 2, 4), 2);
        BlockPos taken = v.axis.offset(1, 1, 1);
        test.runAfterDelay(25, () -> {
            v.check(v.console.formed() && v.console.stages() == 2, "it formed with %d stages", v.console.stages());
            v.check(v.dressed() == v.casings(), "%d of %d casings show the vessel", v.dressed(), v.casings());
            v.core(FuelGrade.CLAD, ReactorState.RUNNING, 600, 0.5, 1_000_000);
            v.level.setBlockAndUpdate(taken, Blocks.AIR.defaultBlockState());
        });
        test.runAfterDelay(28, () -> {
            v.check(!v.console.formed() && v.dressed() == 0, "one casing gone: formed %s, %d dressed", v.console.formed(), v.dressed());
            v.check(v.console.core().buffer() == 0 && v.console.core().made() == 0, "an open vessel holds no FE");
            v.check(v.console.core().charge() == FuelGrade.CLAD.itemEnergy(), "the fuel in the core stays");
            v.check(v.console.core().temperature() < 600, "and it cools: %.1f", v.console.core().temperature());
            v.level.setBlockAndUpdate(taken, Rig.block("reactor_casing"));
        });
        test.runAfterDelay(60, () -> {
            v.check(v.console.formed() && v.dressed() == v.casings(), "whole again");
            v.level.setBlockAndUpdate(v.console.getBlockPos(), Blocks.AIR.defaultBlockState());
            v.check(v.dressed() == 0, "without a console every casing is loose");
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 60)
    public static void aPistonTearsNoVesselApart(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(4, 2, 4), 1);
        BlockPos piston = v.axis.offset(-2, 0, 1);
        test.runAfterDelay(25, () -> v.level.setBlockAndUpdate(piston, Blocks.PISTON.defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.EAST)));
        test.runAfterDelay(26, () -> v.level.setBlockAndUpdate(piston.above(), Blocks.REDSTONE_BLOCK.defaultBlockState()));
        test.runAfterDelay(40, () -> {
            v.check(v.console.formed() && !v.level.getBlockState(piston).getValue(BlockStateProperties.EXTENDED), "the piston stays in");
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void everyFeComesFromTheFuel(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(3, 2, 4), 1);
        v.machine(v.axis.offset(2, 0, 0), "reactor_field_coupling", Direction.EAST);
        ReactorInjectorBlockEntity in = v.injector(3, "ember_briquette");
        Rig r = Rig.at(test, new BlockPos(6, 2, 4));
        long[] start = new long[2];
        test.runAfterDelay(45, () -> {
            r.core.forceRescan();
            v.core(FuelGrade.CRUDE, ReactorState.RUNNING, 500, 1, 0);
            start[0] = energy(v, in);
            start[1] = (long) r.number("feInTotal");
        });
        test.runAfterDelay(130, () -> {
            long gone = start[0] - energy(v, in), got = (long) r.number("feInTotal") - start[1];
            v.check(v.console.formed() && v.console.core().state() == ReactorState.RUNNING, "it runs: %s", v.console.core().state());
            v.check(got > 1000 && gone == got, "%d FE left the reactor, %d FE reached the field (store %.0f of %.0f)", gone, got, r.core.feStored(), r.core.feCapacity());
            v.check(r.core.feStored() > 0.9 * r.core.feCapacity(), "the field is full");
            test.succeed();
        });
    }

    private static long energy(Vessel v, ReactorInjectorBlockEntity in) {
        return v.console.core().charge() + v.console.core().buffer() + in.fuelStack().getCount() * FuelGrade.CRUDE.itemEnergy();
    }

    @GameTest(template = "room", timeoutTicks = 60)
    public static void nothingButAFieldCanDraw(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(4, 2, 4), 1);
        v.machine(v.axis.offset(2, 0, 0), "reactor_field_coupling", Direction.EAST);
        v.machine(v.axis.offset(-2, 0, 0), "reactor_circulator", Direction.WEST);
        v.injector(0, "");
        test.runAfterDelay(25, () -> {
            v.core(FuelGrade.CLAD, ReactorState.STANDBY, 500, 0, 5_000_000);
            int asked = 0, open = 0;
            for (BlockPos p : BlockPos.betweenClosed(v.axis.offset(-2, -1, -2), v.axis.offset(2, 1, 2))) {
                for (int side = -1; side < 6; side++) {
                    open += v.level.getCapability(Capabilities.EnergyStorage.BLOCK, p, side < 0 ? null : Direction.from3DDataValue(side)) == null ? 0 : 1;
                    asked++;
                }
            }
            v.check(open == 0, "%d sides asked, %d speak FE", asked, open);
            v.check(v.console.core().buffer() >= 5_000_000, "and the buffer is untouched");
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 400)
    public static void reactorPowerStaysInFields(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        java.util.UUID me = java.util.UUID.nameUUIDFromBytes("reactor".getBytes());
        Vessel v = Vessel.build(test, new BlockPos(6, 2, 20), 1);
        v.machine(v.axis.offset(2, 0, 0), "reactor_field_coupling", Direction.EAST);
        v.machine(v.axis.offset(-2, 0, 0), "reactor_circulator", Direction.WEST);
        ReactorInjectorBlockEntity in = v.injector(20, "ember_briquette");
        Rig a = Rig.at(test, new BlockPos(9, 2, 20)), b = Rig.at(test, new BlockPos(26, 2, 20));
        for (int i = 1; i <= 5; i++) {
            a.put(a.pos.east(i), "field_bus");
            b.put(b.pos.west(i), "field_bus");
        }
        a.put(a.pos.east(2).north(), "field_energy_port");
        a.put(a.pos.east(3).north(), "flywheel_capacitor");
        a.put(a.pos.east(4).north(), "emergency_rack");
        a.put(a.pos.east(2).south(), "field_dynamo");
        PassageStore.setOwner(a.be, me);
        PassageStore.setOwner(b.be, me);
        level.setBlockAndUpdate(a.pos.east(6), Rig.block("mooring_coupler").setValue(MooringCouplerBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(b.pos.west(6), Rig.block("mooring_coupler").setValue(MooringCouplerBlock.FACING, Direction.WEST));
        BlockPos far = test.absolutePos(new BlockPos(9, 2, 32));
        level.setBlockAndUpdate(far, Rig.block("field_anchor"));
        ItemStack linked = new ItemStack(Rig.item("field_anchor"));
        linked.set(AnchorRegistry.LINK.get(), AnchorLink.to(level, a.be));
        PassageStore.setOwner((com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity) level.getBlockEntity(far), me);
        level.getBlockEntity(far).applyComponentsFromItemStack(linked);
        var anchor = ((com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity) level.getBlockEntity(far)).bulwark$assembly();
        long[] start = new long[2];
        test.runAfterDelay(60, () -> {
            BlockEntity give = level.getBlockEntity(a.pos.east(6));
            CompoundTag t = give.saveWithoutMetadata(level.registryAccess());
            t.putInt("ScrollValue", MooringCouplerBlockEntity.Mode.GIVE.ordinal());
            give.loadWithComponents(t, level.registryAccess());
            v.core(FuelGrade.CRUDE, ReactorState.RUNNING, 500, 0.1, 0);
            start[0] = energy(v, in);
            start[1] = (long) a.number("feInTotal");
        });
        test.runAfterDelay(300, () -> {
            long gone = start[0] - energy(v, in), got = (long) a.number("feInTotal") - start[1];
            v.check(gone > 1000 && gone == got, "%d FE left the reactor, %d FE reached its field", gone, got);
            v.check(b.core.feStored() > 0 && anchor.feStored() > 0, "the chain is alive: %.0f FE in the docked field, %.0f in the anchor", b.core.feStored(), anchor.feStored());
            double before = a.core.feStored() + b.core.feStored() + anchor.feStored() + v.console.core().buffer();
            int sides = 0, taken = 0;
            for (BlockPos p : BlockPos.betweenClosed(test.absolutePos(new BlockPos(1, 1, 10)), test.absolutePos(new BlockPos(38, 8, 38)))) {
                for (int side = -1; side < 6; side++) {
                    var fe = level.getCapability(Capabilities.EnergyStorage.BLOCK, p, side < 0 ? null : Direction.from3DDataValue(side));
                    if (fe != null) {
                        sides++;
                        taken += fe.canExtract() ? 1 : 0;
                        taken += fe.extractEnergy(Integer.MAX_VALUE, true) + fe.extractEnergy(Integer.MAX_VALUE, false);
                    }
                }
            }
            double after = a.core.feStored() + b.core.feStored() + anchor.feStored() + v.console.core().buffer();
            v.check(sides > 30 && taken == 0 && before == after, "%d sides take FE, asked for it they gave %d", sides, taken);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 120)
    public static void aReactorFeedsNoAnchor(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(3, 2, 4), 1);
        v.machine(v.axis.offset(2, 0, 0), "reactor_field_coupling", Direction.EAST);
        BlockPos at = test.absolutePos(new BlockPos(6, 2, 4));
        v.level.setBlockAndUpdate(at.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        v.level.setBlockAndUpdate(at, Rig.block("field_anchor"));
        var anchor = (com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity) v.level.getBlockEntity(at);
        test.runAfterDelay(30, () -> v.core(FuelGrade.CLAD, ReactorState.RUNNING, 500, 0.5, 5_000_000));
        test.runAfterDelay(100, () -> {
            v.check(v.console.formed(), "the reactor runs");
            v.check(anchor.bulwark$assembly().feStored() == 0, "the anchor got %.0f FE", anchor.bulwark$assembly().feStored());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 120)
    public static void redstoneDropsTheRods(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(4, 2, 4), 1);
        BlockPos onDrive = v.axis.above(2), atConsole = v.console.getBlockPos().north();
        test.runAfterDelay(25, () -> {
            v.core(FuelGrade.CLAD, ReactorState.RUNNING, 600, 0.8, 0);
            v.level.setBlockAndUpdate(onDrive, Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        test.runAfterDelay(27, () -> {
            v.check(v.console.core().state() == ReactorState.OFF && v.console.core().level() == 0, "a signal on the rod drive stops it: %s", v.console.core().state());
            v.level.setBlockAndUpdate(onDrive, Blocks.AIR.defaultBlockState());
        });
        test.runAfterDelay(32, () -> {
            v.check(v.console.core().state() == ReactorState.RUNNING && v.console.core().level() > 0, "without it the hot core starts again");
            v.level.setBlockAndUpdate(atConsole, Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        test.runAfterDelay(34, () -> {
            v.check(v.console.core().state() == ReactorState.OFF, "a signal on the console does the same");
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 160)
    public static void aTripHarmsNoBlock(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(4, 2, 4), 3);
        ReactorInjectorBlockEntity in = v.injector(4, "resonant_fuel_rod");
        for (BlockPos p : BlockPos.betweenClosed(v.axis.offset(-3, -1, -3), v.axis.offset(3, -1, 3))) {
            if (v.level.getBlockState(p).isAir()) {
                v.level.setBlockAndUpdate(p, Blocks.GLASS.defaultBlockState());
            }
        }
        List<BlockPos> round = new ArrayList<>();
        BlockPos.betweenClosed(v.axis.offset(-4, -1, -4), v.axis.offset(4, 5, 4)).forEach(p -> round.add(p.immutable()));
        Map<String, Integer> before = blocks(v.level, round);
        test.runAfterDelay(25, () -> {
            v.check(in.fuelStack().getCount() == 3, "the core holds one rod, the injector %d", in.fuelStack().getCount());
            v.core(FuelGrade.RESONANT, ReactorState.RUNNING, 990, 1, 0);
        });
        test.runAfterDelay(60, () -> {
            v.check(v.console.core().state() == ReactorState.TRIPPED && v.console.core().level() == 0, "it tripped: %s", v.console.core().state());
            v.check(v.console.core().charge() == 0, "the item in the core is gone");
            v.check(in.fuelStack().getCount() == 3, "the injector keeps its %d", in.fuelStack().getCount());
            v.check(in.access().getStackInSlot(1).getCount() == 1, "one spent rod came out");
            v.check(blocks(v.level, round).equals(before) && v.console.formed(), "every block still stands");
            v.check(onTheGround(test) == 0, "nothing on the ground");
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 100)
    public static void strangersKeepTheirHandsOff(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(3, 2, 4), 1);
        v.machine(v.axis.offset(2, 0, 0), "reactor_field_coupling", Direction.EAST);
        Rig r = Rig.at(test, new BlockPos(6, 2, 4));
        Vec3 near = Vec3.atCenterOf(v.console.getBlockPos().north());
        ServerPlayer owner = r.player("ReactorOwner", GameType.SURVIVAL, near), stranger = r.player("ReactorStranger", GameType.SURVIVAL, near);
        PassageStore.setOwner(r.be, owner.getUUID());
        test.runAfterDelay(50, () -> {
            pull(v, stranger);
            v.check(!v.console.handStop(), "a stranger cannot stop it");
            pull(v, owner);
            v.check(v.console.handStop(), "the owner can");
            pull(v, owner);
            v.check(v.console.handStop(), "two hands at once still stop it");
            v.check(v.console.refusing(77) == r.be, "a strange computer cannot command it");
            ComputerAccess.approve(r.be, 77);
            v.check(v.console.refusing(77) == null && v.console.refusing(78) == r.be, "an approved one can");
        });
        test.runAfterDelay(70, () -> {
            pull(v, owner);
            v.check(!v.console.handStop(), "later it lets go again");
            test.succeed();
        });
    }

    private static void pull(Vessel v, ServerPlayer p) {
        BlockPos at = v.console.getBlockPos();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        v.level.getBlockState(at).useWithoutItem(v.level, p, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
    }

    @GameTest(template = "room", timeoutTicks = 60)
    public static void noSideGivesFuelBack(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(4, 2, 4), 1);
        ReactorInjectorBlockEntity in = v.injector(5, "clad_fuel_rod");
        test.runAfterDelay(25, () -> {
            v.core(FuelGrade.CLAD, ReactorState.RUNNING, 600, 0.5, 1_000_000);
            v.check(in.fuelStack().getCount() == 4 && in.putSpent(FuelGrade.CLAD), "4 rods wait and one spent rod lies there");
            int out = 0, handlers = 0;
            for (BlockPos p : BlockPos.betweenClosed(v.axis.offset(-2, -1, -2), v.axis.offset(2, 1, 2))) {
                for (int side = -1; side < 6; side++) {
                    var items = v.level.getCapability(Capabilities.ItemHandler.BLOCK, p, side < 0 ? null : Direction.from3DDataValue(side));
                    if (items == null) {
                        continue;
                    }
                    handlers++;
                    for (int slot = 0; slot < items.getSlots(); slot++) {
                        ItemStack got = items.extractItem(slot, 64, false);
                        v.check(got.isEmpty() || got.is(Rig.item("spent_fuel_rod")), "side %d slot %d gives %s", side, slot, got);
                        out += got.getCount();
                    }
                }
            }
            v.check(handlers == 7 && out == 1, "%d openings, all on the injector, gave %d spent rod", handlers, out);
            v.check(in.fuelStack().getCount() == 4 && v.console.core().charge() == FuelGrade.CLAD.itemEnergy(), "the fuel is untouched");
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 60)
    public static void aWrenchTakesAnInjectorOnce(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(4, 2, 4), 1);
        v.injector(5, "clad_fuel_rod");
        ServerPlayer p = Rig.at(test, new BlockPos(1, 2, 1)).player("ReactorWrench", GameType.SURVIVAL, Vec3.atCenterOf(v.axis.offset(0, 0, 3)));
        test.runAfterDelay(25, () -> {
            BlockPos at = v.axis.offset(0, 0, 2);
            p.setShiftKeyDown(true);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:wrench"))));
            p.gameMode.useItemOn(p, v.level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
        });
        test.runAfterDelay(28, () -> {
            int rods = p.getInventory().countItem(Rig.item("clad_fuel_rod")) + onTheGround(test, "clad_fuel_rod");
            int machines = p.getInventory().countItem(Rig.item("reactor_fuel_injector")) + onTheGround(test, "reactor_fuel_injector");
            v.check(rods == 4 && machines == 1, "%d rods, %d injector", rods, machines);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 160)
    public static void aCirculatorBoilsOffWhatItMoves(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(5, 2, 4), 1);
        BlockPos at = v.axis.offset(-2, 0, 0);
        ReactorCirculatorBlockEntity c = (ReactorCirculatorBlockEntity) v.machine(at, "reactor_circulator", Direction.WEST);
        IFluidHandler tank = v.level.getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.UP);
        v.check(tank.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) == 0, "no lava");
        v.check(tank.fill(new FluidStack(Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE) == 8000, "8 buckets of water");
        v.check(tank.drain(1000, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "nothing comes back out");
        v.level.setBlockAndUpdate(at.south(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:creative_motor")).defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH));
        int[] from = new int[1];
        test.runAfterDelay(40, () -> {
            v.check(c.flow() == 4, "16 RPM move %.2f mB per tick", c.flow());
            v.core(FuelGrade.CLAD, ReactorState.RUNNING, 800, 1, 0);
            from[0] = tank.getFluidInTank(0).getAmount();
        });
        test.runAfterDelay(140, () -> {
            int used = from[0] - tank.getFluidInTank(0).getAmount();
            v.check(used >= 392 && used <= 404, "100 ticks boil off %d mB at %.0f degrees", used, v.console.core().temperature());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 40)
    public static void theInjectorTakesFuelAndGivesClinker(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(4, 2, 4), 1);
        ReactorInjectorBlockEntity in = v.injector(0, "");
        var items = v.level.getCapability(Capabilities.ItemHandler.BLOCK, in.getBlockPos(), Direction.UP);
        v.check(items.insertItem(0, new ItemStack(Items.COAL), false).getCount() == 1, "no coal");
        v.check(items.insertItem(1, new ItemStack(Rig.item("ember_briquette")), false).getCount() == 1, "no fuel among the spent");
        v.check(items.insertItem(0, new ItemStack(Rig.item("ember_briquette"), 64), false).isEmpty(), "fuel goes in");
        v.check(items.extractItem(0, 1, false).isEmpty(), "and not out again by machine");
        v.level.destroyBlock(in.getBlockPos(), true);
        test.runAfterDelay(2, () -> {
            v.check(onTheGround(test) == 64 + 1, "broken, it drops itself and its 64 briquettes: %d", onTheGround(test));
            v.check(items.insertItem(0, new ItemStack(Rig.item("ember_briquette")), false).getCount() == 1, "a machine that kept the old handler cannot use it");
            v.level.getEntitiesOfClass(ItemEntity.class, test.getBounds().inflate(4)).forEach(e -> e.discard());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 60)
    public static void aReloadChangesNothing(GameTestHelper test) {
        Vessel v = Vessel.build(test, new BlockPos(4, 2, 4), 3);
        test.runAfterDelay(25, () -> {
            v.core(FuelGrade.RESONANT, ReactorState.RUNNING, 612.25, 0.625, 123_456_789L);
            v.console.setLimit(0.55);
            v.console.setHandStop(true);
            CompoundTag saved = v.console.saveWithFullMetadata(v.level.registryAccess());
            BlockEntity loaded = BlockEntity.loadStatic(v.console.getBlockPos(), v.console.getBlockState(), saved, v.level.registryAccess());
            v.check(loaded instanceof ReactorConsoleBlockEntity, "it loads");
            ReactorConsoleBlockEntity c = (ReactorConsoleBlockEntity) loaded;
            v.check(c.core().save().equals(v.console.core().save()), "the core is the same: %s", c.core().save());
            v.check(c.formed() && c.stages() == 3 && c.handStop() && Math.abs(c.limit() - 0.55) < 1e-9, "and its controls");
            v.check(c.saveWithFullMetadata(v.level.registryAccess()).equals(saved), "saved again it reads the same");
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 120)
    public static void aBearingCarriesAReactor(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos base = test.absolutePos(new BlockPos(20, 3, 20)), low = base.offset(-3, 1, -3), high = base.offset(3, 7, 3);
        level.setBlockAndUpdate(base, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:mechanical_bearing")).defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        BlockPos.betweenClosed(base.offset(-3, 1, -3), base.offset(3, 1, 3)).forEach(p -> level.setBlockAndUpdate(p, Blocks.SPRUCE_PLANKS.defaultBlockState()));
        Vessel v = Vessel.build(test, new BlockPos(20, 6, 20), 2);
        v.injector(7, "clad_fuel_rod");
        level.addFreshEntity(new SuperGlueEntity(level, new AABB(low.getCenter(), high.getCenter()).inflate(0.5)));
        Map<String, Integer> before = blocks(level, BlockPos.betweenClosed(low, high));
        MechanicalBearingBlockEntity bearing = (MechanicalBearingBlockEntity) level.getBlockEntity(base);
        test.runAfterDelay(25, () -> {
            v.console.setHandStop(true);
            v.core(FuelGrade.CLAD, ReactorState.OFF, 700, 0, 0);
            v.check(v.console.formed(), "it formed");
            bearing.assemble();
            var why = bearing.getLastAssemblyException();
            v.check(bearing.getMovedContraption() != null, "the bearing takes it: %s", why == null ? "no complaint" : why.component.getString());
            v.check(blocks(level, BlockPos.betweenClosed(low, high)).isEmpty() && onTheGround(test) == 0, "carried away: %s stay, %d on the ground",
                    blocks(level, BlockPos.betweenClosed(low, high)), onTheGround(test));
            bearing.disassemble();
        });
        test.runAfterDelay(60, () -> {
            Map<String, Integer> after = blocks(level, BlockPos.betweenClosed(low, high));
            v.check(after.equals(before) && onTheGround(test) == 0, "back again: %s", after);
            ReactorConsoleBlockEntity c = (ReactorConsoleBlockEntity) level.getBlockEntity(v.console.getBlockPos());
            v.check(c.formed() && v.dressed() == v.casings(), "whole: formed %s, %d dressed", c.formed(), v.dressed());
            v.check(c.core().charge() == FuelGrade.CLAD.itemEnergy() && c.core().temperature() > 600, "fuel and heat came along: %.0f degrees", c.core().temperature());
            ReactorInjectorBlockEntity in = (ReactorInjectorBlockEntity) level.getBlockEntity(v.axis.offset(0, 0, 2));
            v.check(in.fuelStack().getCount() == 6, "one rod in the core, %d in the injector", in.fuelStack().getCount());
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 100)
    public static void aReactorBoardsAShip(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        Vessel v = Vessel.build(test, new BlockPos(20, 6, 20), 1);
        v.injector(7, "clad_fuel_rod");
        BlockPos.betweenClosed(v.axis.offset(-3, -2, -3), v.axis.offset(3, -2, 3)).forEach(p -> level.setBlockAndUpdate(p, Blocks.SPRUCE_PLANKS.defaultBlockState()));
        List<BlockPos> hull = new ArrayList<>();
        BlockPos.betweenClosed(v.axis.offset(-3, -2, -3), v.axis.offset(3, 2, 3)).forEach(p -> {
            if (!level.getBlockState(p).isAir()) {
                hull.add(p.immutable());
            }
        });
        Map<String, Integer> before = blocks(level, hull);
        ServerSubLevel[] sub = new ServerSubLevel[1];
        test.runAfterDelay(25, () -> {
            v.console.setHandStop(true);
            v.core(FuelGrade.CLAD, ReactorState.OFF, 700, 0, 0);
            v.check(v.console.formed(), "it formed");
            sub[0] = SubLevelAssemblyHelper.assembleBlocks(level, v.axis, hull, BoundingBox3i.from(hull));
        });
        test.runAfterDelay(60, () -> {
            var b = sub[0].getPlot().getBoundingBox();
            List<BlockPos> plot = new ArrayList<>();
            BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).forEach(p -> plot.add(p.immutable()));
            v.check(blocks(level, plot).equals(before) && onTheGround(test) == 0, "aboard: %s, %d on the ground", blocks(level, plot), onTheGround(test));
            v.check(blocks(level, hull).isEmpty(), "nothing stays ashore: %s", blocks(level, hull));
            int consoles = 0;
            for (BlockPos p : plot) {
                if (level.getBlockEntity(p) instanceof ReactorConsoleBlockEntity c) {
                    consoles++;
                    v.check(c.formed(), "whole on the ship");
                    v.check(c.core().charge() == FuelGrade.CLAD.itemEnergy() && c.core().temperature() > 600, "fuel and heat came along: %.0f degrees", c.core().temperature());
                } else if (level.getBlockEntity(p) instanceof ReactorInjectorBlockEntity in) {
                    v.check(in.fuelStack().getCount() == 6, "one rod in the core, %d in the injector", in.fuelStack().getCount());
                }
            }
            v.check(consoles == 1, "one console");
            test.succeed();
        });
    }
}
