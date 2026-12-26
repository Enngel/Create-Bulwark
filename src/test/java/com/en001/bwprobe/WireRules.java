package com.en001.bwprobe;

import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.network.AnalyzerPayloads;
import com.en001.bulwark.network.CoreStatusRequestPayload;
import com.en001.bulwark.network.FieldInfoPayloads;
import com.en001.bulwark.network.FieldTrustPayloads;
import com.en001.bulwark.network.PassagePayloads;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.network.registration.PayloadRegistration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class WireRules {
    private static final int UP = 60;
    private static final String LONG = "Sir Reginald the Unreasonably Named ".repeat(150);

    @SuppressWarnings("unchecked")
    private static Set<String> toClients() {
        try {
            var field = NetworkRegistry.class.getDeclaredField("PAYLOAD_REGISTRATIONS");
            field.setAccessible(true);
            Set<String> out = new TreeSet<>();
            ((Map<ConnectionProtocol, Map<net.minecraft.resources.ResourceLocation, PayloadRegistration<?>>>) field.get(null)).get(ConnectionProtocol.PLAY)
                    .forEach((id, p) -> {
                        if (id.getNamespace().equals("create_bulwark") && p.matchesFlow(PacketFlow.CLIENTBOUND)) {
                            out.add(id.getPath());
                        }
                    });
            return out;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(template = "hall", timeoutTicks = 300, batch = "wide")
    public static void everythingSentCanBeWritten(GameTestHelper test) {
        Rig r = Rig.large(test, new BlockPos(20, 4, 20));
        r.level.setBlockAndUpdate(r.pos.below(2), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState());
        List<BlockPos> machines = new ArrayList<>();
        int x = 2;
        for (Block b : BuiltInRegistries.BLOCK) {
            if (b instanceof com.en001.bulwark.content.module.BulwarkModuleBlockProvider && !(b instanceof com.en001.bulwark.content.generator.BulwarkGeneratorBlock)) {
                r.put(r.pos.east(x), "field_bus");
                BlockPos at = r.pos.offset(x, 0, machines.size() % 2 == 0 ? 1 : -1);
                r.put(at, BuiltInRegistries.BLOCK.getKey(b).getPath());
                machines.add(at);
                x += machines.size() % 2 == 0 ? 1 : 0;
            }
        }
        machines.add(r.pos);
        Guest guest = Guest.join(r.level, "WireGuest");
        guest.player().moveTo(Vec3.atCenterOf(r.pos.offset(4, 1, 3)));
        PassageStore.setOwner(r.be, guest.player().getUUID());
        Set<String> names = new TreeSet<>();
        List<String> problems = new ArrayList<>();
        test.onEachTick(() -> {
            if (test.getTick() < UP + 120) {
                r.fill();
                guest.read(names, problems);
            }
        });
        test.runAtTickTime(UP, () -> {
            CompoundTag save = r.be.saveWithoutMetadata(r.level.registryAccess());
            CompoundTag field = save.getCompound("create_bulwark").getCompound("Field");
            field.putString("Style", LONG);
            field.putString("Type", LONG);
            r.be.loadWithComponents(save, r.level.registryAccess());
        });
        test.runAtTickTime(UP + 60, () -> {
            r.say("state " + r.get("state"));
            Skeleton mob = EntityType.SKELETON.create(r.level);
            mob.setNoGravity(true);
            mob.setNoAi(true);
            mob.setCustomName(Component.literal(LONG));
            mob.moveTo(Vec3.atCenterOf(r.pos.offset(0, 16, 14)));
            r.level.addFreshEntity(mob);
            Vec3 to = Vec3.atCenterOf(r.pos).subtract(mob.position()).normalize();
            Arrow arrow = new Arrow(r.level, mob, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            arrow.setPos(mob.getEyePosition().add(to));
            arrow.setDeltaMovement(to.scale(2.5));
            r.level.addFreshEntity(arrow);
            r.hit(LONG, 12);
        });
        test.runAtTickTime(UP + 90, () -> {
            for (BlockPos at : machines) {
                for (Direction side : new Direction[]{Direction.UP, Direction.NORTH}) {
                    guest.player().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    guest.player().gameMode.useItemOn(guest.player(), r.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(at), side, at, false));
                    guest.player().containerMenu.broadcastFullState();
                    guest.read(names, problems);
                    guest.player().closeContainer();
                }
                BlockEntity be = r.level.getBlockEntity(at);
                Rig.send(guest.player(), new AnalyzerPayloads.Request(at));
                Rig.send(guest.player(), new CoreStatusRequestPayload(at));
                Rig.send(guest.player(), new PassagePayloads.Request(at));
                Rig.send(guest.player(), new FieldInfoPayloads.Request(at));
                Rig.send(guest.player(), new FieldTrustPayloads.Request(at, FieldTrustPayloads.LIST, ""));
                guest.player().connection.send(be.getUpdatePacket());
                guest.read(names, problems);
            }
        });
        test.runAtTickTime(UP + 120, () -> {
            guest.read(names, problems);
            guest.leave();
            r.level.removeBlock(r.pos, false);
            Set<String> missing = new TreeSet<>(toClients());
            missing.removeAll(names);
            r.say("written: " + names + ", never sent: " + missing);
            r.check(problems.isEmpty(), "problems: %s", String.join("; ", new TreeSet<>(problems)));
            r.check(names.containsAll(List.of("analyzer_data", "analyzer_outbound", "core_status", "field_event", "field_info", "field_presence",
                    "field_trust_list", "passage_sync", "shield_types")), "written: %s", names);
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 300)
    public static void aShipsPacketsCanBeWritten(GameTestHelper test) {
        Rig r = Rig.ship(test, new BlockPos(20, 12, 20), "hull_skin", "elastic_shell");
        r.hold(new Vec3(3.3, 4.7, -2.1), 40, 20);
        Guest guest = Guest.join(r.level, "WireSailor");
        guest.player().moveTo(Vec3.atCenterOf(test.absolutePos(new BlockPos(20, 20, 20))));
        Set<String> names = new TreeSet<>();
        List<String> problems = new ArrayList<>();
        test.onEachTick(() -> {
            if (test.getTick() < 200) {
                r.fill();
                guest.read(names, problems);
                if (test.getTick() > 100 && test.getTick() % 10 == 0) {
                    r.hit("kinetic", 5);
                }
            }
        });
        test.runAtTickTime(200, () -> {
            guest.read(names, problems);
            guest.leave();
            r.check(names.containsAll(List.of("hull_mesh", "core_status", "field_event")), "written: %s", names);
            r.check(problems.isEmpty(), "problems: %s", String.join("; ", new TreeSet<>(problems)));
            test.succeed();
        });
    }

    private WireRules() {
    }
}
