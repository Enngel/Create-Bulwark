package com.en001.bwprobe;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.module.FrequencyModulatorBlockEntity;
import com.en001.bulwark.content.module.PatternProjectorBlockEntity;
import com.en001.bulwark.content.module.StyleCardItem;
import com.en001.bulwark.content.module.WrenchPickup;
import com.en001.bulwark.core.PassageStore;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Set;
import java.util.UUID;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class StandaloneInteractions {
    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create_bulwark", id)).defaultBlockState();
    }

    @GameTest(template = "hall")
    public static void cachedInputs(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos core = test.absolutePos(new BlockPos(4, 8, 4));
        BlockPos part = core.east();
        level.setBlockAndUpdate(core, block("big_shield_generator"));
        var old = level.getCapability(Capabilities.ItemHandler.BLOCK, core, Direction.UP);
        var pipe = level.getCapability(Capabilities.ItemHandler.BLOCK, part, Direction.UP);
        var cable = level.getCapability(Capabilities.EnergyStorage.BLOCK, part, Direction.UP);
        test.assertTrue(old != null && pipe != null && cable != null, "Missing generator input");
        ItemStack coal = new ItemStack(Items.COAL, 4);
        test.assertTrue(pipe.insertItem(0, coal, true).isEmpty() && old.getStackInSlot(0).isEmpty(), "Fuel simulation mutated the slot");
        test.assertTrue(pipe.insertItem(0, coal, false).isEmpty() && old.getStackInSlot(0).getCount() == 4, "Pipe did not reach Big");
        test.assertTrue(pipe.extractItem(0, 1, false).isEmpty(), "Automation removed unburnt fuel");
        test.assertTrue(cable.receiveEnergy(100, false) == 100, "Cable did not reach Big");

        level.setBlockAndUpdate(core, block("large_shield_generator"));
        var current = (BulwarkGeneratorBlockEntity) level.getBlockEntity(core);
        test.assertTrue(old.insertItem(0, coal, false).getCount() == 4, "Removed controller swallowed fuel");
        test.assertTrue(pipe.getStackInSlot(0).isEmpty(), "Stale fuel after replacement");
        test.assertTrue(pipe.insertItem(0, coal, false).isEmpty() && current.fuelSlot().getStackInSlot(0).getCount() == 4,
                "Cached pipe did not switch to Large");
        test.assertTrue(cable.receiveEnergy(250, true) == 250 && cable.getEnergyStored() == 0, "Stale or simulated FE");
        test.assertTrue(cable.receiveEnergy(250, false) == 250 && current.energyStorage().getEnergyStored() == 250,
                "Cached cable did not switch to Large");
        current.fuelSlot().setStackInSlot(0, new ItemStack(Items.BUCKET));
        test.assertTrue(pipe.extractItem(0, 1, false).is(Items.BUCKET) && pipe.extractItem(0, 1, false).isEmpty(),
                "Remainder must be returned exactly once");
        level.setBlockAndUpdate(core, Blocks.AIR.defaultBlockState());
        test.assertTrue(pipe.insertItem(0, coal, false).getCount() == 4 && cable.receiveEnergy(10, false) == 0,
                "Removed machine still taking inputs");
        test.succeed();
    }

    @GameTest(template = "hall")
    public static void moduleEdits(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos core = test.absolutePos(new BlockPos(4, 8, 4));
        BlockPos pos = core.east();
        level.setBlockAndUpdate(core, block("small_shield_generator"));
        var generator = level.getBlockEntity(core);
        var owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FixtureOwner"));
        var guest = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FixtureGuest"));
        PassageStore.setOwner(generator, owner.getUUID());
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var hand = InteractionHand.MAIN_HAND;
        var coal = new ItemStack(Items.COAL);
        for (String id : new String[]{"field_energy_port", "field_dynamo", "field_link", "field_impact_sensor",
                "frequency_modulator", "pattern_projector"}) {
            level.setBlockAndUpdate(pos, block(id));
            BlockState state = level.getBlockState(pos);
            BulwarkModule module = (BulwarkModule) level.getBlockEntity(pos);
            test.assertTrue(module.bulwark$claim(core, level.getGameTime(), 0), "Cannot bind " + id);
            var use = new UseOnContext(guest, hand, hit);
            test.assertTrue(WrenchPickup.pickUp(state, use) == InteractionResult.FAIL && level.getBlockState(pos) == state,
                    "Guest picked up " + id);
            if (id.equals("field_impact_sensor")) {
                test.assertTrue(state.useWithoutItem(level, guest, hit) == InteractionResult.FAIL && level.getBlockState(pos) == state,
                        "Guest changed the sensor");
                state.useWithoutItem(level, owner, hit);
                test.assertTrue(level.getBlockState(pos) != state, "Owner could not change the sensor");
            } else if (module instanceof FrequencyModulatorBlockEntity modulator) {
                state.useItemOn(coal, level, guest, hand, hit);
                test.assertTrue(modulator.frequencyKey().isEmpty(), "Guest set a frequency");
                PassageStore.setTrusted(generator, Set.of(guest.getUUID()));
                state.useItemOn(coal, level, guest, hand, hit);
                test.assertTrue(modulator.frequencyKey().equals("minecraft:coal+-"), "Trusted editor could not tune the first dial");
                PassageStore.setTrusted(generator, Set.of());
                guest.setShiftKeyDown(true);
                state.useItemOn(ItemStack.EMPTY, level, guest, hand, hit);
                test.assertFalse(modulator.frequencyKey().isEmpty(), "Revoked editor cleared the frequency");
                guest.setShiftKeyDown(false);
                owner.setShiftKeyDown(true);
                state.useItemOn(ItemStack.EMPTY, level, owner, hand, hit);
                test.assertTrue(modulator.frequencyKey().isEmpty(), "Owner could not clear the frequency");
                owner.setShiftKeyDown(false);
            } else if (module instanceof PatternProjectorBlockEntity projector) {
                var card = StyleCardItem.of("create_bulwark:glass_bubble");
                state.useItemOn(card, level, guest, hand, hit);
                test.assertTrue(!card.isEmpty() && projector.card().isEmpty(), "Denied insert consumed the card");
                state.useItemOn(card, level, owner, hand, hit);
                test.assertTrue(card.isEmpty() && !projector.card().isEmpty(), "Owner could not insert card");
                test.assertTrue(state.useItemOn(new ItemStack(Items.STONE), level, owner, hand, hit)
                        == ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION, "Projector blocked adjacent placement");
                owner.setShiftKeyDown(true);
                state.useWithoutItem(level, owner, hit);
                test.assertTrue(projector.card().isEmpty() && !projector.styleId().isEmpty(), "Ejection lost the mirrored look");
            }
        }
        test.succeed();
    }
}
