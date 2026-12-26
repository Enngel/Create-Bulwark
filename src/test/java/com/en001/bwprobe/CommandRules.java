package com.en001.bwprobe;

import com.en001.bulwark.content.service.ServiceMeterBlockEntity;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.PassageStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class CommandRules {
    private static final int UP = 60;

    private static FakePlayer person(Rig r, String name) {
        return r.person(name);
    }

    private static InteractionResult click(Rig r, FakePlayer p, ItemStack stack, BlockPos at, Direction side) {
        return r.click(p, stack, at, side);
    }

    private static Set<BlockPos> filled(Rig r, BlockPos around) {
        Set<BlockPos> out = new TreeSet<>();
        for (BlockPos p : BlockPos.betweenClosed(around.offset(-2, -1, -2), around.offset(2, 4, 2))) {
            if (!r.level.getBlockState(p).isAir()) {
                out.add(p.immutable());
            }
        }
        return out;
    }

    @GameTest(template = "hall", timeoutTicks = 200)
    public static void strangersAttachNothing(GameTestHelper test) {
        Rig r = Rig.at(test, new BlockPos(20, 2, 20));
        BlockPos bus = r.pos.east(3);
        for (int i = 1; i <= 3; i++) {
            r.put(r.pos.east(i), "field_bus");
        }
        test.runAtTickTime(UP, () -> {
            PassageStore.setOwner(r.be, person(r, "BusOwner").getUUID());
            FakePlayer stranger = person(r, "BusStranger");
            Set<BlockPos> before = filled(r, bus);
            List<String> attached = new ArrayList<>(), tried = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                String id = BuiltInRegistries.ITEM.getKey(item).toString();
                if (!(item instanceof BlockItem) || !id.startsWith("create_bulwark:") && !id.equals("create:display_link")) {
                    continue;
                }
                tried.add(id);
                click(r, stranger, new ItemStack(item), bus, Direction.UP);
                Set<BlockPos> after = filled(r, bus);
                after.removeAll(before);
                if (!after.isEmpty()) {
                    attached.add(id);
                    after.forEach(p -> r.level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
                }
            }
            r.say(tried.size() + " blocks tried, these stay: " + attached);
            attached.removeIf(id -> !(((BlockItem) BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id))).getBlock()
                    instanceof com.en001.bulwark.content.module.BulwarkModuleBlockProvider) && !id.contains("bus") && !id.contains("generator") && !id.contains("display"));
            r.check(tried.size() > 20 && attached.isEmpty(), "a stranger attached %s", attached);
            FakePlayer owner = person(r, "BusOwner");
            click(r, owner, new ItemStack(Rig.item("signal_interface")), bus, Direction.UP);
            r.check(r.level.getBlockState(bus.above()).is(Rig.block("signal_interface").getBlock()), "the owner attaches one");
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void strangersGiveNoOrders(GameTestHelper test) {
        Rig r = Rig.at(test, new BlockPos(20, 2, 20));
        r.put(r.pos.east(1), "field_bus");
        BlockPos plain = r.pos.east(4), forged = r.pos.east(2).south(2);
        test.onEachTick(r::fill);
        test.runAtTickTime(UP, () -> {
            r.check(r.online(), "up");
            FakePlayer owner = person(r, "OrderOwner"), stranger = person(r, "OrderStranger");
            PassageStore.setOwner(r.be, owner.getUUID());
            for (BlockPos p : new BlockPos[]{plain, forged}) {
                r.level.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
            }
            click(r, stranger, new ItemStack(Rig.item("signal_interface")), plain.below(), Direction.UP);
            ItemStack fake = new ItemStack(Rig.item("signal_interface"));
            CompoundTag data = new CompoundTag();
            data.putString("id", "create_bulwark:signal_interface");
            data.putString("Author", owner.getUUID().toString());
            data.putBoolean("Denied", false);
            fake.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(data));
            click(r, stranger, fake, forged.below(), Direction.UP);
            r.check(r.level.getBlockEntity(plain) != null && r.level.getBlockEntity(forged) != null, "both stand, a block away from the bus");
            r.put(r.pos.east(2), "field_bus");
            r.put(r.pos.east(3), "field_bus");
            r.put(r.pos.east(2).south(), "field_bus");
            r.core.forceRescan();
            for (BlockPos p : new BlockPos[]{plain, forged}) {
                r.level.setBlockAndUpdate(p.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            }
        });
        test.runAtTickTime(UP + 60, () -> {
            r.check(r.core.state().projecting(), "two strangers' interfaces with a signal: %s", r.core.state());
            PassageStore.setTrusted(r.be, Set.of(person(r, "OrderStranger").getUUID()));
        });
        test.runAtTickTime(UP + 120, () -> {
            r.check(!r.core.state().projecting(), "their player is trusted now: %s", r.core.state());
            PassageStore.setTrusted(r.be, Set.of());
        });
        test.runAtTickTime(UP + 240, () -> {
            r.check(r.core.state().projecting(), "no longer trusted: %s", r.core.state());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void customersReadTheMeter(GameTestHelper test) {
        Rig r = Rig.small(test);
        ServiceMeterBlockEntity m = (ServiceMeterBlockEntity) r.put(r.pos.east(), "service_meter");
        r.core.forceRescan();
        test.runAtTickTime(30, () -> {
            FakePlayer owner = person(r, "ShopOwner"), customer = person(r, "ShopCustomer");
            PassageStore.setOwner(r.be, owner.getUUID());
            r.check(r.pos.equals(m.bulwark$core()), "the meter is on the field");
            InteractionResult read = click(r, customer, ItemStack.EMPTY, m.getBlockPos(), Direction.UP);
            r.check(read.consumesAction(), "a customer's click with an empty hand: %s", read);
            customer.setShiftKeyDown(true);
            click(r, customer, ItemStack.EMPTY, m.getBlockPos(), Direction.UP);
            customer.setShiftKeyDown(false);
            r.check(m.left() == 0, "a sneaking customer got %d ticks", m.left());
            owner.setShiftKeyDown(true);
            click(r, owner, ItemStack.EMPTY, m.getBlockPos(), Direction.UP);
            owner.setShiftKeyDown(false);
            r.check(m.left() > 0, "the owner gave %d ticks", m.left());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void nobodyPaysWithALever(GameTestHelper test) {
        Rig r = Rig.small(test);
        ServiceMeterBlockEntity m = (ServiceMeterBlockEntity) r.put(r.pos.east(), "service_meter");
        BlockPos top = m.getBlockPos().above(), side = top.east();
        FakePlayer owner = person(r, "LeverOwner"), stranger = person(r, "LeverStranger");
        PassageStore.setOwner(r.be, owner.getUUID());
        Runnable button = () -> {
            stranger.setShiftKeyDown(true);
            click(r, stranger, new ItemStack(net.minecraft.world.item.Items.STONE_BUTTON), m.getBlockPos(), Direction.UP);
            stranger.setShiftKeyDown(false);
            r.say("a stranger: " + FieldAccessService.check(r.be, stranger) + ", operator " + stranger.hasPermissions(2) + ", creative " + stranger.isCreative());
            r.check(r.level.getBlockState(top).isAir(), "a stranger's button on the meter, found by its generator: %s: %s", m.bulwark$core() != null,
                    r.level.getBlockState(top));
        };
        button.run();
        test.runAtTickTime(UP, () -> {
            button.run();
            r.level.setBlockAndUpdate(top, Blocks.GOLD_BLOCK.defaultBlockState());
            click(r, stranger, new ItemStack(net.minecraft.world.item.Items.LEVER), top, Direction.EAST);
            r.check(r.level.getBlockState(side).is(Blocks.LEVER), "a stranger's lever hangs on the block above it");
            click(r, stranger, ItemStack.EMPTY, side, Direction.EAST);
            r.check(r.level.getSignal(top, Direction.UP) > 0, "the lever powers the block");
            r.check(m.left() == 0, "a stranger's lever beside the meter bought %d ticks", m.left());
            r.level.setBlockAndUpdate(top, Blocks.REDSTONE_BLOCK.defaultBlockState());
            r.check(m.left() > 0, "a signal from the block on top bought %d ticks", m.left());
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void strangersChangeNothing(GameTestHelper test) {
        touchEverything(test, Rig.large(test, new BlockPos(10, 4, 20)), "large_shield_generator");
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void norWhereNoSlotIsLeft(GameTestHelper test) {
        touchEverything(test, Rig.at(test, new BlockPos(10, 4, 20)), "small_shield_generator");
    }

    private static void touchEverything(GameTestHelper test, Rig r, String generator) {
        List<Item> hands = new ArrayList<>(List.of(net.minecraft.world.item.Items.AIR));
        for (Item item : BuiltInRegistries.ITEM) {
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            if (id.startsWith("create_bulwark:") && !(item instanceof BlockItem) || List.of("create:wrench", "create:clipboard", "minecraft:iron_ingot",
                    "minecraft:coal", "minecraft:redstone", "minecraft:stick").contains(id)) {
                hands.add(item);
            }
        }
        Map<BlockPos, String> machines = new java.util.LinkedHashMap<>();
        int x = generator.startsWith("large") ? 2 : 1;
        for (Block b : BuiltInRegistries.BLOCK) {
            String id = BuiltInRegistries.BLOCK.getKey(b).getPath();
            if (b instanceof com.en001.bulwark.content.module.BulwarkModuleBlockProvider && !(b instanceof com.en001.bulwark.content.generator.BulwarkGeneratorBlock)) {
                r.put(r.pos.east(x), "field_bus");
                machines.put(r.pos.offset(x, 0, machines.size() % 2 == 0 ? 1 : -1), id);
                x += machines.size() % 2 == 0 ? 1 : 0;
            }
        }
        machines.forEach(r::put);
        machines.put(r.pos, generator);
        test.runAtTickTime(UP, () -> {
            PassageStore.setOwner(r.be, person(r, "TouchOwner").getUUID());
            FakePlayer stranger = person(r, "Touch" + generator);
            r.check(!FieldAccessService.check(r.be, stranger).allowed(), "a stranger: %s, operator %s, creative %s, owner %s", FieldAccessService.check(r.be, stranger),
                    stranger.hasPermissions(2), stranger.isCreative(), PassageStore.owner(r.be));
            boolean roomy = generator.startsWith("large");
            int left = 0;
            for (BlockPos at : machines.keySet()) {
                BlockPos core = r.level.getBlockEntity(at) instanceof com.en001.bulwark.content.module.BulwarkModule m ? m.bulwark$core() : r.pos;
                left += core == null ? 1 : 0;
                r.check(r.pos.equals(core) || core == null && !roomy, "%s is on the field", machines.get(at));
            }
            r.check(roomy ? left == 0 : left > 5 && left < machines.size() - 1, "%d of %d machines without a slot", left, machines.size());
            List<String> changed = new ArrayList<>();
            machines.forEach((at, id) -> {
                for (Item hand : hands) {
                    if (at.equals(r.pos) && (new ItemStack(hand).getBurnTime(null) > 0 || BuiltInRegistries.ITEM.getKey(hand).getPath().equals("emergency_cell"))) {
                        continue;
                    }
                    for (boolean sneaking : new boolean[]{false, true}) {
                        BlockEntity was = r.level.getBlockEntity(at);
                        String before = r.level.getBlockState(at) + (was == null ? "" : was.saveWithoutMetadata(r.level.registryAccess()).toString());
                        stranger.setShiftKeyDown(sneaking);
                        ItemStack stack = new ItemStack(hand, hand == net.minecraft.world.item.Items.AIR ? 0 : 2);
                        for (Direction side : new Direction[]{Direction.UP, Direction.NORTH}) {
                            click(r, stranger, stack.copy(), at, side);
                        }
                        BlockEntity is = r.level.getBlockEntity(at);
                        String after = r.level.getBlockState(at) + (is == null ? "" : is.saveWithoutMetadata(r.level.registryAccess()).toString());
                        if (!after.equals(before)) {
                            changed.add(id + " with " + hand + (sneaking ? " (sneaking)" : ""));
                            r.say(id + " with " + hand + ": " + before + " -> " + after);
                        }
                    }
                }
            });
            stranger.setShiftKeyDown(false);
            r.say(machines.size() + " machines, " + hands.size() + " items: " + changed);
            r.check(machines.size() > 15 && changed.isEmpty(), "%d machines, a stranger changed %d: %s", machines.size(), changed.size(), changed.stream().limit(8).toList());
            test.succeed();
        });
    }

    private CommandRules() {
    }
}
