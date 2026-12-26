package com.en001.bwprobe;

import com.en001.bulwark.content.anchor.FieldAnchorBlockEntity;
import com.en001.bulwark.content.energy.EmergencyRackBlockEntity;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.content.module.PatternProjectorBlockEntity;
import com.en001.bulwark.content.module.StyleCardItem;
import com.en001.bulwark.content.reactor.FuelGrade;
import com.en001.bulwark.content.reactor.ReactorInjectorBlockEntity;
import com.en001.bulwark.content.shape.PerkCardItem;
import com.en001.bulwark.content.shape.ShapeCardItem;
import com.en001.bulwark.content.shape.ShapeLensBlockEntity;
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
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class CargoRules {
    private static final int HALF = 6;

    private record Cargo(GameTestHelper test, ServerLevel level, Map<String, Integer> lay) {
        void same(String when, Map<String, Integer> before, Iterable<BlockPos> where) {
            Map<String, Integer> now = content(level, where), ground = ground(test);
            System.out.println("PROBE " + test.testInfo.getTestName() + " " + when + ": " + now + ", on the ground " + ground);
            test.assertTrue(now.equals(before), when + ": " + difference(before, now) + ", on the ground " + ground);
            test.assertTrue(ground.equals(lay), when + ": on the ground " + ground + ", before " + lay);
        }
    }

    private static List<BlockPos> park(ServerLevel level, BlockPos c, boolean anchored) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-HALF, -1, -HALF), c.offset(HALF, -1, HALF))) {
            level.setBlockAndUpdate(p, Blocks.SPRUCE_PLANKS.defaultBlockState());
        }
        generator(level, c.offset(-5, 0, -5), "small_shield_generator", 40);
        generator(level, c.offset(-5, 0, 4), "medium_shield_generator", 41);
        generator(level, c.offset(4, 0, 4), "big_shield_generator", 42);
        for (int x = -4; x <= 1; x++) {
            level.setBlockAndUpdate(c.offset(x, 0, -5), Rig.block("field_bus"));
        }
        ShapeLensBlockEntity lens = (ShapeLensBlockEntity) put(level, c.offset(-4, 0, -4), "shape_lens");
        lens.swapCard(ShapeCardItem.of("create_bulwark:bubble"));
        lens.swapPerkCard(PerkCardItem.of("create_bulwark:elastic_shell"));
        ((PatternProjectorBlockEntity) put(level, c.offset(-3, 0, -4), "pattern_projector")).swapCard(StyleCardItem.of("create_bulwark:riveted_bulkhead"));
        EmergencyRackBlockEntity rack = (EmergencyRackBlockEntity) put(level, c.offset(-2, 0, -4), "emergency_rack");
        for (int i = 0; i < 3; i++) {
            rack.items().insertItem(i, new ItemStack(Rig.item(i < 2 ? "emergency_cell" : "spent_emergency_cell")), false);
        }
        put(level, c.offset(-1, 0, -4), "mooring_coupler");
        put(level, c.offset(0, 0, -4), "ward_plate");
        put(level, c.offset(1, 0, -4), "service_meter");
        put(level, c.offset(-4, 0, -6), "sector_distributor");
        put(level, c.offset(-3, 0, -6), "field_energy_port");
        put(level, c.offset(-2, 0, -6), "flywheel_capacitor");
        ReactorInjectorBlockEntity injector = (ReactorInjectorBlockEntity) put(level, c.offset(3, 0, -6), "reactor_fuel_injector");
        injector.access().insertItem(0, new ItemStack(Rig.item("ember_briquette"), 7), false);
        injector.putSpent(FuelGrade.CLAD);
        if (anchored) {
            FieldAnchorBlockEntity anchor = (FieldAnchorBlockEntity) put(level, c.offset(4, 0, -4), "field_anchor");
            anchor.cells().setStackInSlot(0, new ItemStack(Rig.item("emergency_cell"), 5));
            anchor.cells().setStackInSlot(FieldAnchorBlockEntity.SPENT_SLOT, new ItemStack(Rig.item("spent_emergency_cell"), 3));
        }
        List<BlockPos> all = new ArrayList<>();
        area(c).forEach(p -> {
            if (!level.getBlockState(p).isAir()) {
                all.add(p.immutable());
            }
        });
        return all;
    }

    private static void charge(ServerLevel level, Iterable<BlockPos> where) {
        for (BlockPos p : where) {
            BlockEntity be = level.getBlockEntity(p);
            CompoundTag tag = be == null ? new CompoundTag() : be.saveWithoutMetadata(level.registryAccess());
            if (tag.contains("create_bulwark", Tag.TAG_COMPOUND)) {
                CompoundTag core = tag.getCompound("create_bulwark");
                core.putDouble("FeStored", 12345);
                core.putDouble("Fc", 321);
                core.putDouble("WardStore", 40);
            }
            if (tag.contains("Left", Tag.TAG_LONG)) {
                tag.putLong("Left", 5000);
            }
            if (be != null) {
                be.loadWithComponents(tag, level.registryAccess());
            }
        }
    }

    private static void generator(ServerLevel level, BlockPos at, String id, int coal) {
        level.setBlock(at, Rig.block(id), Block.UPDATE_ALL);
        ((BulwarkGeneratorBlockEntity) level.getBlockEntity(at)).fuelSlot().setStackInSlot(0, new ItemStack(Items.COAL, coal));
    }

    private static BlockEntity put(ServerLevel level, BlockPos at, String id) {
        level.setBlockAndUpdate(at, Rig.block(id));
        return level.getBlockEntity(at);
    }

    private static Iterable<BlockPos> area(BlockPos c) {
        return BlockPos.betweenClosed(c.offset(-HALF, -1, -HALF), c.offset(HALF, 6, HALF));
    }

    private static Iterable<BlockPos> hold(ServerSubLevel ship) {
        var b = ship.getPlot().getBoundingBox();
        return BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
    }

    private static Map<String, Integer> content(ServerLevel level, Iterable<BlockPos> where) {
        Map<String, Integer> out = new TreeMap<>();
        for (BlockPos p : where) {
            BlockState state = level.getBlockState(p);
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if (!id.getNamespace().equals("create_bulwark")) {
                continue;
            }
            out.merge(id.getPath(), 1, Integer::sum);
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof EmergencyRackBlockEntity rack) {
                for (int i = 0; i < rack.items().getSlots(); i++) {
                    ItemStack cell = rack.items().getStackInSlot(i);
                    if (!cell.isEmpty()) {
                        out.merge("in the rack: " + cell.getItem() + cell.getComponentsPatch(), cell.getCount(), Integer::sum);
                    }
                }
            }
            if (be != null) {
                scan(id.getPath(), be.saveWithoutMetadata(level.registryAccess()), out);
            }
        }
        return out;
    }

    private static void scan(String block, Tag tag, Map<String, Integer> out) {
        if (tag instanceof ListTag list) {
            list.forEach(t -> scan(block, t, out));
        } else if (tag instanceof CompoundTag c) {
            if (c.contains("id", Tag.TAG_STRING) && c.contains("count", Tag.TAG_ANY_NUMERIC)) {
                out.merge("in " + block + ": " + c.getString("id") + c.getCompound("components"), c.getInt("count"), Integer::sum);
                return;
            }
            for (String key : c.getAllKeys()) {
                if (List.of("FeStored", "Fc", "WardStore", "Left").contains(key)) {
                    out.merge("in " + block + ": " + key, (int) Math.round(c.getDouble(key)), Integer::sum);
                } else {
                    scan(block, c.get(key), out);
                }
            }
        }
    }

    private static Map<String, Integer> ground(GameTestHelper test) {
        Map<String, Integer> out = new TreeMap<>();
        for (ItemEntity e : test.getLevel().getEntitiesOfClass(ItemEntity.class, test.getBounds().inflate(4), ItemEntity::isAlive)) {
            out.merge(BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).getPath(), e.getItem().getCount(), Integer::sum);
        }
        return out;
    }

    private static String difference(Map<String, Integer> before, Map<String, Integer> now) {
        Map<String, String> out = new TreeMap<>();
        before.forEach((k, v) -> {
            if (!v.equals(now.get(k))) {
                out.put(k, v + " -> " + now.getOrDefault(k, 0));
            }
        });
        now.forEach((k, v) -> {
            if (!before.containsKey(k)) {
                out.put(k, "0 -> " + v);
            }
        });
        return out.toString();
    }

    @GameTest(template = "hall", timeoutTicks = 120)
    public static void aShipTakesTheCargoOnce(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos c = test.absolutePos(new BlockPos(20, 6, 20));
        List<BlockPos> hull = park(level, c, true);
        ServerSubLevel[] ship = new ServerSubLevel[1];
        Cargo cargo = new Cargo(test, level, ground(test));
        test.runAfterDelay(30, () -> {
            charge(level, hull);
            Map<String, Integer> before = content(level, hull);
            System.out.println("PROBE " + test.testInfo.getTestName() + " built " + before);
            ship[0] = SubLevelAssemblyHelper.assembleBlocks(level, c, hull, BoundingBox3i.from(hull));
            test.assertTrue(content(level, area(c)).isEmpty(), "still ashore: " + content(level, area(c)));
            cargo.same("aboard", before, hold(ship[0]));
        });
        test.runAfterDelay(60, () -> {
            test.assertTrue(ground(test).equals(cargo.lay()), "after a second aboard, on the ground " + ground(test));
            List<BlockPos> plot = new ArrayList<>();
            hold(ship[0]).forEach(p -> {
                if (!level.getBlockState(p).isAir()) {
                    plot.add(p.immutable());
                }
            });
            charge(level, plot);
            Map<String, Integer> before = content(level, plot);
            var back = new SubLevelAssemblyHelper.AssemblyTransform(ship[0].getPlot().getCenterBlock(), c, 0, Rotation.NONE, level);
            SubLevelAssemblyHelper.moveBlocks(level, back, plot);
            test.assertTrue(content(level, plot).isEmpty(), "still aboard: " + content(level, plot));
            cargo.same("ashore again", before, area(c));
        });
        test.runAfterDelay(75, () -> {
            test.assertTrue(ground(test).equals(cargo.lay()), "at the end, on the ground " + ground(test));
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 120)
    public static void aContraptionTakesTheCargoOnce(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos base = test.absolutePos(new BlockPos(20, 3, 20)), c = base.above(2);
        level.setBlockAndUpdate(base, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:mechanical_bearing")).defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        List<BlockPos> hull = park(level, c, false);
        level.addFreshEntity(new SuperGlueEntity(level, new AABB(c.offset(-HALF, -1, -HALF).getCenter(), c.offset(HALF, 6, HALF).getCenter()).inflate(0.5)));
        MechanicalBearingBlockEntity bearing = (MechanicalBearingBlockEntity) level.getBlockEntity(base);
        Cargo cargo = new Cargo(test, level, ground(test));
        test.runAfterDelay(30, () -> {
            charge(level, hull);
            Map<String, Integer> before = content(level, hull);
            bearing.assemble();
            test.assertTrue(bearing.getMovedContraption() != null, "nothing moved" + (bearing.getLastAssemblyException() == null ? ""
                    : ": " + bearing.getLastAssemblyException().component.getString()));
            cargo.same("in the air", Map.of(), area(c));
            bearing.disassemble();
            cargo.same("set down", before, area(c));
        });
        test.runAfterDelay(45, () -> {
            test.assertTrue(ground(test).equals(cargo.lay()), "at the end, on the ground " + ground(test));
            test.succeed();
        });
    }

    private CargoRules() {
    }
}
