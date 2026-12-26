package com.en001.bwprobe;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.shape.PerkCardItem;
import com.en001.bulwark.content.shape.ShapeCardItem;
import com.en001.bulwark.content.shape.ShapeLensBlockEntity;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.FeLedger;
import com.en001.bulwark.damage.DamagePipeline;
import com.en001.bulwark.network.FieldTrustPayloads;
import com.mojang.authlib.GameProfile;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class Rig {
    final GameTestHelper test;
    final ServerLevel level;
    final BlockPos pos;
    final BulwarkGeneratorBlockEntity be;
    final CoreAssembly core;

    Rig(GameTestHelper test, BulwarkGeneratorBlockEntity be) {
        this.test = test;
        this.level = test.getLevel();
        this.be = be;
        this.pos = be.getBlockPos();
        this.core = be.bulwark$assembly();
    }

    static Rig small(GameTestHelper test) {
        return at(test, new BlockPos(4, 2, 4));
    }

    static Rig at(GameTestHelper test, BlockPos local) {
        BlockPos pos = test.absolutePos(local);
        test.getLevel().setBlockAndUpdate(pos, block("small_shield_generator"));
        Rig r = new Rig(test, (BulwarkGeneratorBlockEntity) test.getLevel().getBlockEntity(pos));
        r.core.setClassRadius(3);
        r.power(true);
        return r;
    }

    static Rig large(GameTestHelper test, BlockPos local) {
        BlockPos pos = test.absolutePos(local);
        test.getLevel().setBlockAndUpdate(pos, block("large_shield_generator"));
        return new Rig(test, (BulwarkGeneratorBlockEntity) test.getLevel().getBlockEntity(pos));
    }

    static Rig ship(GameTestHelper test, BlockPos local, String type, String perk, String... east) {
        ServerLevel level = test.getLevel();
        BlockPos core = test.absolutePos(local);
        List<BlockPos> hull = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(core.offset(-2, -1, -1), core.offset(2, -1, 1))) {
            level.setBlockAndUpdate(p, Blocks.SPRUCE_PLANKS.defaultBlockState());
            hull.add(p.immutable());
        }
        level.setBlockAndUpdate(core.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(core, block("small_shield_generator"));
        level.setBlockAndUpdate(core.west(), block("shape_lens"));
        ShapeLensBlockEntity lens = (ShapeLensBlockEntity) level.getBlockEntity(core.west());
        lens.swapCard(ShapeCardItem.of("create_bulwark:" + type));
        lens.swapPerkCard(PerkCardItem.of("create_bulwark:" + perk));
        hull.addAll(List.of(core, core.west()));
        for (int i = 0; i < east.length; i++) {
            level.setBlockAndUpdate(core.east(i + 1), block(east[i]));
            hull.add(core.east(i + 1));
        }
        ServerSubLevel sub = SubLevelAssemblyHelper.assembleBlocks(level, core, hull, BoundingBox3i.from(hull));
        for (PlotChunkHolder holder : sub.getPlot().getLoadedChunks()) {
            for (BlockEntity be : level.getChunkAt(holder.getPos().getWorldPosition()).getBlockEntities().values()) {
                if (be instanceof BulwarkGeneratorBlockEntity g) {
                    return new Rig(test, g);
                }
            }
        }
        throw new IllegalStateException("the generator is not on the ship");
    }

    void hold(Vec3 move, double yaw, double pitch) {
        fly(move, yaw, pitch, Vec3.ZERO, 0);
    }

    void fly(Vec3 move, double yaw, double pitch, Vec3 speed, double spin) {
        var here = ((ServerSubLevel) dev.ryanhcode.sable.Sable.HELPER.getContaining(be)).logicalPose().position();
        flyFrom(new Vec3(here.x(), here.y(), here.z()).add(move), yaw, pitch, speed, spin, 6);
    }

    void flyNearby(Vec3 start, double yaw, double pitch, Vec3 speed, double spin, int wait) {
        for (int x = 1; x <= 14; x++) {
            for (int z = 1; z <= 10; z++) {
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
        }
        flyFrom(start, yaw, pitch, speed, spin, wait);
    }

    void flyFrom(Vec3 start, double yaw, double pitch, Vec3 speed, double spin, int wait) {
        var sub = (ServerSubLevel) dev.ryanhcode.sable.Sable.HELPER.getContaining(be);
        var at = new org.joml.Vector3d(start.x, start.y, start.z);
        var turn = new org.joml.Quaterniond().rotateYXZ(Math.toRadians(yaw), Math.toRadians(pitch), 0);
        var goal = new org.joml.Vector3d();
        int[] ticks = new int[1];
        test.onEachTick(() -> {
            if (sub.isRemoved()) {
                check(test.testInfo.isDone(), "the ship is still there: it was at %s after %d ticks, meant to be at %s", sub.logicalPose().position(), ticks[0], goal);
                return;
            }
            var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(sub);
            var now = sub.logicalPose().position();
            if (ticks[0]++ == 0) {
                body.teleport(at, turn);
            } else if (ticks[0] < 6) {
                goal.set(now);
            } else if (ticks[0] >= wait) {
                goal.add(speed.x / 20, speed.y / 20, speed.z / 20);
            }
            var v = ticks[0] < 6 ? new org.joml.Vector3d() : new org.joml.Vector3d(goal).sub(now).mul(8);
            if (ticks[0] >= wait) {
                v.add(speed.x, speed.y, speed.z);
            }
            body.addLinearAndAngularVelocity(v.sub(body.getLinearVelocity(new org.joml.Vector3d())),
                    new org.joml.Vector3d(0, ticks[0] >= wait ? spin : 0, 0).sub(body.getAngularVelocity(new org.joml.Vector3d())));
        });
    }

    FakePlayer player(String name, GameType mode, Vec3 at) {
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(("bwprobe:" + name).getBytes(StandardCharsets.UTF_8)), name));
        p.setGameMode(mode);
        p.setPos(at);
        return p;
    }

    FakePlayer person(String name) {
        FakePlayer p = player(name, GameType.SURVIVAL, Vec3.atCenterOf(pos.offset(2, 1, 3)));
        p.setShiftKeyDown(false);
        return p;
    }

    InteractionResult click(FakePlayer p, ItemStack stack, BlockPos at, Direction side) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Vec3 where = Vec3.atCenterOf(at).add(Vec3.atLowerCornerOf(side.getNormal()).scale(0.5));
        InteractionResult result = p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(where, side, at, false));
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return result;
    }

    static void send(ServerPlayer from, CustomPacketPayload payload) {
        IPayloadContext ctx = (IPayloadContext) Proxy.newProxyInstance(Rig.class.getClassLoader(), new Class<?>[]{IPayloadContext.class},
                (self, m, args) -> switch (m.getName()) {
                    case "player" -> from;
                    case "enqueueWork" -> {
                        ((Runnable) args[0]).run();
                        yield CompletableFuture.completedFuture(null);
                    }
                    default -> throw new UnsupportedOperationException(m.getName());
                });
        Class<?> owner = payload instanceof FieldTrustPayloads.Request ? FieldTrustPayloads.class : payload.getClass();
        try {
            Method m = owner.getDeclaredMethod("handle", payload.getClass(), IPayloadContext.class);
            m.setAccessible(true);
            m.invoke(null, payload, ctx);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(payload + " crashed the server thread", e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create_bulwark", id));
    }

    static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create_bulwark", id)).defaultBlockState();
    }

    void power(boolean on) {
        level.setBlockAndUpdate(pos.below(), (on ? Blocks.REDSTONE_BLOCK : Blocks.STONE).defaultBlockState());
    }

    BlockEntity put(BlockPos at, String id) {
        level.setBlockAndUpdate(at, block(id));
        return level.getBlockEntity(at);
    }

    ShapeLensBlockEntity lens(String type, String perk) {
        ShapeLensBlockEntity lens = (ShapeLensBlockEntity) put(pos.west(), "shape_lens");
        ((BulwarkModule) lens).bulwark$claim(pos, level.getGameTime(), 0);
        lens.swapCard(ShapeCardItem.of("create_bulwark:" + type));
        lens.swapPerkCard(PerkCardItem.of("create_bulwark:" + perk));
        core.forceRescan();
        return lens;
    }

    void fill() {
        fill(core);
    }

    static void fill(CoreAssembly core) {
        try {
            Field f = CoreAssembly.class.getDeclaredField("feStored");
            f.setAccessible(true);
            f.set(core, core.feCapacity());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    double hit(String type, double damage) {
        return hit(type, damage, null);
    }

    double hit(String type, double damage, Vec3 local) {
        double before = core.integrity();
        set("hitLocal", local);
        set("hitNormal", null);
        set("hitSource", "probe");
        call("applyDamage", new Class<?>[]{ServerLevel.class, BlockEntity.class, BulwarkCoreHolder.class, DamagePipeline.Hit.class, Entity.class},
                level, be, be, new DamagePipeline.Hit("create_bulwark:" + type, damage, 0, 0), null);
        return before - core.integrity();
    }

    double number(String field) {
        Object v = get(field);
        return v instanceof Boolean b ? b ? 1 : 0 : ((Number) v).doubleValue();
    }

    double paidThisTick() {
        return paidThisTick(level, core);
    }

    static double paidThisTick(ServerLevel level, CoreAssembly core) {
        try {
            Field f = FeLedger.class.getDeclaredField("tick");
            f.setAccessible(true);
            double sum = 0;
            for (FeLedger.Concept c : FeLedger.Concept.values()) {
                sum += core.ledger().paidNow(c);
            }
            return f.getLong(core.ledger()) == level.getGameTime() ? sum : 0;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    double perk(String field) {
        Object state = get("perkState");
        try {
            Field f = state.getClass().getDeclaredField(field);
            f.setAccessible(true);
            return ((Number) f.get(state)).doubleValue();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    Object get(String field) {
        try {
            Field f = CoreAssembly.class.getDeclaredField(field);
            f.setAccessible(true);
            return f.get(core);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    void set(String field, Object value) {
        try {
            Field f = CoreAssembly.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(core, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    Object call(String method, Class<?>[] types, Object... args) {
        try {
            Method m = CoreAssembly.class.getDeclaredMethod(method, types);
            m.setAccessible(true);
            return m.invoke(core, args);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    boolean online() {
        return core.state().projecting() && be.bulwark$isActive() && core.coldStartRemaining() == 0;
    }

    void check(boolean ok, String text, Object... args) {
        String s = String.format(Locale.ROOT, text, args);
        say((ok ? "ok   " : "FAIL ") + s);
        test.assertTrue(ok, s);
    }

    void say(String text) {
        System.out.println("PROBE " + test.testInfo.getTestName() + " t=" + test.getTick() + " " + text);
    }
}
