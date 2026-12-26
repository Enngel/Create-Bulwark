package com.en001.bwprobe;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.content.shape.PerkCardItem;
import com.en001.bulwark.content.shape.ShapeCardItem;
import com.en001.bulwark.content.shape.ShapeLensBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class ShipRules {
    private static Map<String, Integer> dropped(GameTestHelper test) {
        Map<String, Integer> out = new TreeMap<>();
        for (ItemEntity e : test.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(test.absolutePos(BlockPos.ZERO)).inflate(60, 60, 60),
                e -> e.isAlive() && test.getBounds().inflate(4).contains(e.position()))) {
            out.merge(BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).getPath(), e.getItem().getCount(), Integer::sum);
        }
        return out;
    }

    private static Map<String, Integer> blocks(ServerLevel level, Iterable<BlockPos> where) {
        Map<String, Integer> out = new TreeMap<>();
        for (BlockPos p : where) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("create_bulwark")) {
                out.merge(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(), 1, Integer::sum);
            }
        }
        return out;
    }

    private static void assemble(GameTestHelper test, String generator, boolean backwards) {
        ServerLevel level = test.getLevel();
        BlockPos core = test.absolutePos(new BlockPos(20, 6, 20));
        for (BlockPos p : BlockPos.betweenClosed(core.offset(-4, -1, -4), core.offset(4, -1, 4))) {
            level.setBlockAndUpdate(p, Blocks.SPRUCE_PLANKS.defaultBlockState());
        }
        level.setBlock(core, Rig.block(generator), Block.UPDATE_ALL);
        BulwarkGeneratorBlockEntity be = (BulwarkGeneratorBlockEntity) level.getBlockEntity(core);
        be.fuelSlot().setStackInSlot(0, new ItemStack(Items.COAL, 40));
        BlockPos lensAt = core.offset(-4, 0, -4), frequencyAt = core.offset(4, 0, 4);
        level.setBlockAndUpdate(lensAt, Rig.block("shape_lens"));
        ShapeLensBlockEntity lens = (ShapeLensBlockEntity) level.getBlockEntity(lensAt);
        lens.swapCard(ShapeCardItem.of("create_bulwark:bubble"));
        lens.swapPerkCard(PerkCardItem.of("create_bulwark:elastic_shell"));
        level.setBlockAndUpdate(frequencyAt, Rig.block("frequency_modulator"));
        List<BlockPos> hull = new ArrayList<>();
        BlockPos.betweenClosed(core.offset(-6, -1, -6), core.offset(6, 8, 6)).forEach(p -> {
            if (!level.getBlockState(p).isAir()) {
                hull.add(p.immutable());
            }
        });
        Map<String, Integer> before = blocks(level, hull);
        if (backwards) {
            Collections.reverse(hull);
        }
        Map<String, Integer> lay = dropped(test);
        ServerSubLevel sub = SubLevelAssemblyHelper.assembleBlocks(level, core, hull, BoundingBox3i.from(hull));
        test.runAfterDelay(3, () -> {
            var b = sub.getPlot().getBoundingBox();
            Map<String, Integer> after = blocks(level, BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()));
            int[] coal = new int[1];
            BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).forEach(p -> {
                if (level.getBlockEntity(p) instanceof BulwarkGeneratorBlockEntity g) {
                    coal[0] += g.fuelSlot().getStackInSlot(0).getCount();
                }
            });
            Map<String, Integer> ground = dropped(test);
            String text = generator + (backwards ? ", parts first" : "") + ": ship " + after + " (built " + before + "), " + coal[0] + " coal inside, on the ground " + ground;
            System.out.println("PROBE " + test.testInfo.getTestName() + " " + text);
            test.assertTrue(after.equals(before) && coal[0] >= 38 && coal[0] <= 40 && ground.equals(lay), text);
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 60)
    public static void smallGeneratorBoards(GameTestHelper test) {
        assemble(test, "small_shield_generator", false);
    }

    @GameTest(template = "hall", timeoutTicks = 60)
    public static void mediumGeneratorBoards(GameTestHelper test) {
        assemble(test, "medium_shield_generator", false);
    }

    @GameTest(template = "hall", timeoutTicks = 60)
    public static void bigGeneratorBoards(GameTestHelper test) {
        assemble(test, "big_shield_generator", false);
    }

    @GameTest(template = "hall", timeoutTicks = 60)
    public static void bigGeneratorBoardsPartsFirst(GameTestHelper test) {
        assemble(test, "big_shield_generator", true);
    }

    @GameTest(template = "hall", timeoutTicks = 60)
    public static void hullGeneratorBoards(GameTestHelper test) {
        assemble(test, "hull_shield_generator", true);
    }

    @GameTest(template = "hall", timeoutTicks = 60)
    public static void theNextBlockIsJudgedByItself(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        Rig home = Rig.at(test, new BlockPos(6, 4, 6));
        com.en001.bulwark.core.PassageStore.setOwner(home.be, home.person("NextOwner").getUUID());
        var stranger = home.person("NextStranger");
        stranger.setShiftKeyDown(true);
        List<String> seen = new ArrayList<>();
        for (boolean claimed : new boolean[]{false, true}) {
            BlockPos core = test.absolutePos(new BlockPos(claimed ? 14 : 28, 6, 28));
            List<BlockPos> hull = new ArrayList<>();
            BlockPos.betweenClosed(core.offset(-4, -1, -4), core.offset(4, -1, 4)).forEach(p -> level.setBlockAndUpdate(p, Blocks.SPRUCE_PLANKS.defaultBlockState()));
            level.setBlock(core, Rig.block("big_shield_generator"), Block.UPDATE_ALL);
            BlockPos.betweenClosed(core.offset(-4, -1, -4), core.offset(4, 8, 4)).forEach(p -> {
                if (!level.getBlockState(p).isAir()) {
                    hull.add(p.immutable());
                }
            });
            SubLevelAssemblyHelper.assembleBlocks(level, core, hull, BoundingBox3i.from(hull));
            home.check(!level.capturedBlockSnapshots.isEmpty(), "Sable left %d notes about %d blocks", level.capturedBlockSnapshots.size(), hull.size());
            BlockPos at = claimed ? test.absolutePos(new BlockPos(6, 1, 14)) : home.pos;
            java.util.function.Consumer<net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent> claims = e -> e.setCanceled(true);
            if (claimed) {
                level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.NORMAL, net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent.class, claims);
            }
            home.click(stranger, new ItemStack(Rig.item("radiator_fins")), at, net.minecraft.core.Direction.EAST);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(claims);
            long back = hull.stream().filter(p -> !level.getBlockState(p).isAir()).count();
            seen.add("%s: a stranger's fins stand: %s, %d blocks of the ship are back at its old place".formatted(claimed ? "refused by another mod" : "on an owned generator",
                    !level.getBlockState(at.east()).isAir(), back));
        }
        home.check(seen.stream().allMatch(s -> s.contains("stand: false, 0 blocks")), "%s", seen);
        test.succeed();
    }

    @GameTest(template = "hall", timeoutTicks = 80)
    public static void aBearingCarriesMachines(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos base = test.absolutePos(new BlockPos(20, 3, 20)), low = base.offset(-7, 1, -7), high = base.offset(7, 10, 7);
        level.setBlockAndUpdate(base, BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:mechanical_bearing"))
                .defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, net.minecraft.core.Direction.UP));
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-6, 1, -6), base.offset(6, 1, 6))) {
            level.setBlockAndUpdate(p, Blocks.SPRUCE_PLANKS.defaultBlockState());
        }
        BlockPos small = base.offset(-5, 2, -5), medium = base.offset(2, 2, 2), rack = base.offset(-5, 2, 4);
        for (BlockPos p : List.of(small, medium)) {
            level.setBlock(p, Rig.block(p == small ? "small_shield_generator" : "medium_shield_generator"), Block.UPDATE_ALL);
            ((BulwarkGeneratorBlockEntity) level.getBlockEntity(p)).fuelSlot().setStackInSlot(0, new ItemStack(Items.COAL, 40));
        }
        level.setBlockAndUpdate(rack, Rig.block("emergency_rack"));
        for (int i = 0; i < 3; i++) {
            ((com.en001.bulwark.content.energy.EmergencyRackBlockEntity) level.getBlockEntity(rack)).items()
                    .insertItem(i, new ItemStack(Rig.item(i < 2 ? "emergency_cell" : "spent_emergency_cell")), false);
        }
        level.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(level, new AABB(low.getCenter(), high.getCenter()).inflate(0.5)));
        Map<String, Integer> before = blocks(level, BlockPos.betweenClosed(low, high));
        String heldBefore = held(level, low, high);
        Map<String, Integer> lay = dropped(test);
        var bearing = (com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity) level.getBlockEntity(base);
        test.runAfterDelay(5, () -> {
            bearing.assemble();
            Map<String, Integer> left = blocks(level, BlockPos.betweenClosed(low, high)), ground = dropped(test);
            System.out.println("PROBE " + test.testInfo.getTestName() + " in the air: left " + left + ", on the ground " + ground);
            test.assertTrue(bearing.getMovedContraption() != null && left.isEmpty() && ground.equals(lay), "taken away: left " + left + ", on the ground " + ground
                    + (bearing.getLastAssemblyException() == null ? "" : ", " + bearing.getLastAssemblyException().component.getString()));
            bearing.disassemble();
        });
        test.runAfterDelay(30, () -> {
            Map<String, Integer> after = blocks(level, BlockPos.betweenClosed(low, high)), ground = dropped(test);
            String held = held(level, low, high), text = "built " + before + " with " + heldBefore + ", after " + after + " with " + held + ", on the ground " + ground;
            System.out.println("PROBE " + test.testInfo.getTestName() + " " + text);
            test.assertTrue(after.equals(before) && held.equals(heldBefore) && ground.equals(lay), text);
            test.succeed();
        });
    }

    private static String held(ServerLevel level, BlockPos low, BlockPos high) {
        int coal = 0, full = 0, cells = 0;
        for (BlockPos p : BlockPos.betweenClosed(low, high)) {
            if (level.getBlockEntity(p) instanceof BulwarkGeneratorBlockEntity g) {
                coal += (g.fuelSlot().getStackInSlot(0).getCount() + 3) / 4 * 4;
            } else if (level.getBlockEntity(p) instanceof com.en001.bulwark.content.energy.EmergencyRackBlockEntity e) {
                for (int i = 0; i < e.items().getSlots(); i++) {
                    cells += e.has(i) ? 1 : 0;
                    full += e.items().getStackInSlot(i).is(Rig.item("emergency_cell")) ? 1 : 0;
                }
            }
        }
        return coal + " coal, " + cells + " cells, " + full + " full";
    }
}
