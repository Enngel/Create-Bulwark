package com.en001.bwprobe;

import com.en001.bulwark.content.module.BulwarkModule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class LinkRules {
    @GameTest(template = "room", timeoutTicks = 260, batch = "link1")
    public static void aCutBusReachesTheClients(GameTestHelper test) {
        cut(test, "shape_lens", "field_impact_sensor", "field_dynamo", "emergency_rack");
    }

    @GameTest(template = "room", timeoutTicks = 260, batch = "link2")
    public static void aCutBusReachesTheClientsOfEnergyBlocks(GameTestHelper test) {
        cut(test, "field_energy_port", "mooring_coupler", "ward_plate", "integrity_matrix");
    }

    private static void cut(GameTestHelper test, String... ids) {
        Rig r = Rig.small(test);
        for (int x = 1; x <= 3; x++) {
            r.put(r.pos.east(x), "field_bus");
        }
        BlockPos end = r.pos.east(3);
        BlockPos[] at = {end.above(), end.north(), end.south(), end.east()};
        BlockEntity[] modules = new BlockEntity[ids.length];
        for (int i = 0; i < ids.length; i++) {
            modules[i] = r.put(at[i], ids[i]);
        }
        test.runAtTickTime(40, () -> {
            for (BlockEntity m : modules) {
                r.check(r.pos.equals(((BulwarkModule) m).bulwark$core()), "%s was never claimed", name(m));
                r.check(r.pos.equals(seen(r, m)), "%s: the client sees %s", name(m), seen(r, m));
            }
            r.level.setBlockAndUpdate(r.pos.east(), Blocks.AIR.defaultBlockState());
        });
        test.runAtTickTime(80, () -> {
            for (BlockEntity m : modules) {
                r.check(r.pos.equals(seen(r, m)), "%s went dark too early", name(m));
            }
        });
        test.runAtTickTime(130, () -> {
            for (BlockEntity m : modules) {
                BulwarkModule module = (BulwarkModule) m;
                r.check(seen(r, m) == null, "%s still shows the field at %s", name(m), seen(r, m));
                r.check(!module.bulwark$connected(r.level.getGameTime()), "%s is still connected", name(m));
                r.check(r.pos.equals(module.bulwark$core()), "%s forgot its generator", name(m));
                CompoundTag saved = m.saveWithFullMetadata(r.level.registryAccess());
                BlockEntity again = BlockEntity.loadStatic(m.getBlockPos(), m.getBlockState(), saved, r.level.registryAccess());
                r.check(((BulwarkModule) again).bulwark$field() == null, "%s looks connected after loading", name(m));
            }
            r.put(r.pos.east(), "field_bus");
        });
        test.runAtTickTime(170, () -> {
            for (BlockEntity m : modules) {
                r.check(r.pos.equals(seen(r, m)), "%s did not come back: %s", name(m), seen(r, m));
            }
            test.succeed();
        });
    }

    private static BlockPos seen(Rig r, BlockEntity m) {
        BlockEntity client = m.getType().create(m.getBlockPos(), m.getBlockState());
        client.handleUpdateTag(m.getUpdateTag(r.level.registryAccess()), r.level.registryAccess());
        return ((BulwarkModule) client).bulwark$field();
    }

    private static String name(BlockEntity m) {
        return m.getBlockState().getBlock().getDescriptionId();
    }
}
