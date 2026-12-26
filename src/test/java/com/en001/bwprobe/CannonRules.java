package com.en001.bwprobe;

import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.util.WorldPos;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.AssemblyException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class CannonRules {
    private static final int UP = 130;

    @GameTest(template = "hall", timeoutTicks = 400)
    public static void aCannonShootsOut(GameTestHelper test) {
        fire(test, Rig.at(test, new BlockPos(20, 2, 20)));
    }

    @GameTest(template = "hall", timeoutTicks = 400)
    public static void aCannonShootsOutOfAShip(GameTestHelper test) {
        Rig r = Rig.ship(test, new BlockPos(20, 12, 20), "bubble", "elastic_shell");
        r.hold(new Vec3(3.3, 4.7, -2.1), 40, 20);
        fire(test, r);
    }

    private static BlockState block(String id, Direction facing) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("createbigcannons", id)).defaultBlockState()
                .setValue(BlockStateProperties.FACING, facing);
    }

    private static void fire(GameTestHelper test, Rig r) {
        if (!ModList.get().isLoaded("createbigcannons")) {
            r.say("skipped: Create: Big Cannons is not installed");
            test.succeed();
            return;
        }
        r.core.writeShapeSize(3);
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(1);
        });
        BlockPos mount = r.pos.offset(0, 0, 2), cannon = mount.above(2);
        List<Entity> shells = new ArrayList<>();
        List<Vec3> born = new ArrayList<>();
        java.util.function.Consumer<EntityJoinLevelEvent> listener = e -> {
            if (e.getEntity() instanceof Projectile p && BuiltInRegistries.ENTITY_TYPE.getKey(p.getType()).getNamespace().equals("createbigcannons")
                    && WorldPos.of(r.level, p.position()).distanceTo(core(r)) < 12) {
                shells.add(p);
                born.add(WorldPos.of(r.level, p.position()));
            }
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, listener);
        double[] hits = new double[1];
        test.runAtTickTime(UP, () -> {
            r.check(r.online(), "the field is up");
            PassageStore.setOwner(r.be, UUID.nameUUIDFromBytes("gunnery".getBytes()));
            r.level.setBlockAndUpdate(mount, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("createbigcannons", "cannon_mount")).defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
            r.level.setBlockAndUpdate(cannon, block("cast_iron_autocannon_breech", Direction.WEST));
            r.level.setBlockAndUpdate(cannon.west(), block("cast_iron_autocannon_recoil_spring", Direction.WEST));
            r.level.setBlockAndUpdate(cannon.west(2), block("cast_iron_autocannon_barrel", Direction.WEST));
            for (int i = 0; i < 3; i++) {
                join(r.level, cannon.west(i));
            }
            load(r.level.getBlockEntity(cannon));
        });
        test.runAtTickTime(UP + 5, () -> {
            redstone(r.level.getBlockEntity(mount), true, false, false, false);
            AbstractContraptionEntity gun = (AbstractContraptionEntity) call(r.level.getBlockEntity(mount), "getContraption");
            r.check(gun != null, "the cannon is assembled: %s, %s", gun, call(r.level.getBlockEntity(mount), "getLastAssemblyException") instanceof AssemblyException e ? e.component.getString() : "");
        });
        test.runAtTickTime(UP + 10, () -> {
            hits[0] = r.number("hits");
            redstone(r.level.getBlockEntity(mount), true, true, true, false);
        });
        test.runAtTickTime(UP + 40, () -> {
            NeoForge.EVENT_BUS.unregister(listener);
            r.check(!shells.isEmpty() && ((Projectile) shells.get(0)).getOwner() == null, "%d shells without an owner", shells.size());
            Vec3 at = shells.get(0).position(), from = born.get(0);
            boolean inside = com.en001.bulwark.field.Fields.at(r.level, r.pos).contains(from);
            r.check(inside, "born at %s from the generator, inside the field", from.subtract(core(r)));
            r.check(at.distanceTo(from) > 12 && r.number("hits") == hits[0], "%d shells, the first flew %.1f blocks, the field took %.0f hits",
                    shells.size(), at.distanceTo(from), r.number("hits") - hits[0]);
            test.succeed();
        });
    }

    private static Vec3 core(Rig r) {
        return WorldPos.of(r.level, Vec3.atCenterOf(r.pos));
    }

    @SuppressWarnings("unchecked")
    private static void load(BlockEntity breech) {
        Deque<ItemStack> rounds = (Deque<ItemStack>) call(breech, "getInputBuffer");
        for (int i = 0; i < 4; i++) {
            rounds.add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("createbigcannons", "machine_gun_round"))));
        }
    }

    private static void join(ServerLevel level, BlockPos part) {
        try {
            Class.forName("rbasamoyai.createbigcannons.cannons.autocannon.AutocannonBlock").getMethod("onPlace", net.minecraft.world.level.Level.class, BlockPos.class)
                    .invoke(null, level, part);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void redstone(BlockEntity mount, boolean assembled, boolean wasAssembled, boolean fire, boolean wasFire) {
        try {
            mount.getClass().getMethod("onRedstoneUpdate", boolean.class, boolean.class, boolean.class, boolean.class, int.class)
                    .invoke(mount, assembled, wasAssembled, fire, wasFire, fire ? 15 : 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object call(Object on, String method) {
        try {
            return on.getClass().getMethod(method).invoke(on);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private CannonRules() {
    }
}
