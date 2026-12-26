package com.en001.bulwark.core;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.module.FieldGuard;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

import java.util.Set;
import java.util.UUID;

public final class FieldAccessService {
    private FieldAccessService() {
    }

    private static FieldAccess.Decision decide(BlockEntity core, ServerPlayer player) {
        return FieldAccess.decide(PassageStore.owner(core), trusted(core), player.getUUID(), player.hasPermissions(2),
                player.isCreative(), BulwarkConfig.get(BulwarkConfig.ACCESS_OP_BYPASS), BulwarkConfig.get(BulwarkConfig.ACCESS_CREATIVE_BYPASS),
                canBuild(player, core.getBlockPos()));
    }

    public static FieldAccess.Decision check(BlockEntity core, ServerPlayer player) {
        return decide(core, player);
    }

    public static boolean canBuild(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        return player.mayBuild() && level.mayInteract(player, BlockPos.containing(WorldPos.of(level, Vec3.atCenterOf(pos))));
    }

    public static boolean inReach(ServerPlayer player, BlockPos pos, int blocks) {
        ServerLevel level = player.serverLevel();
        return pos != null && level.isLoaded(pos)
                && within(WorldPos.of(level, player.position()), WorldPos.of(level, Vec3.atCenterOf(pos)), blocks);
    }

    static boolean within(Vec3 player, Vec3 target, int blocks) {
        return blocks >= 0 && player.distanceToSqr(target) <= (double) blocks * blocks;
    }

    public static BlockEntity loaded(ServerLevel level, BlockPos pos) {
        if (pos == null) {
            return null;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        BlockEntity be = chunk == null ? null : chunk.getBlockEntities().get(pos);
        return be == null || be.isRemoved() ? null : be;
    }

    public static boolean mayEdit(ServerLevel level, BlockPos core, ServerPlayer player) {
        BlockEntity be = loaded(level, core);
        return be instanceof BulwarkCoreHolder && mayEdit(be, player);
    }

    public static boolean mayEdit(BlockEntity core, ServerPlayer player) {
        FieldAccess.Decision d = decide(core, player);
        if (d == FieldAccess.Decision.CLAIM) {
            PassageStore.claimOwner(core, player.getUUID());
        }
        if (!d.allowed()) {
            player.displayClientMessage(Component.translatable(d == FieldAccess.Decision.DENIED_NO_BUILD
                    ? "create_bulwark.access.no_build" : "create_bulwark.access.denied").withStyle(ChatFormatting.RED), true);
        }
        return d.allowed();
    }

    public static boolean mayEditModule(ServerLevel level, BlockPos module, ServerPlayer player) {
        if (!(loaded(level, module) instanceof BulwarkModule m) || !canBuild(player, module)) {
            return false;
        }
        BlockPos core = m.bulwark$core();
        if (core != null && !level.isLoaded(core)) {
            return false;
        }
        BlockEntity be = core == null ? null : loaded(level, core);
        if (!(be instanceof BulwarkCoreHolder)) {
            core = FieldGuard.coreBeside(level, module);
            be = core == null ? null : loaded(level, core);
        }
        return !(be instanceof BulwarkCoreHolder) || mayEdit(be, player);
    }

    public static Set<UUID> trusted(BlockEntity core) {
        return PassageStore.trusted(core);
    }

    public static boolean mayManageTrust(BlockEntity core, ServerPlayer player) {
        return canBuild(player, core.getBlockPos()) && FieldAccess.mayManageTrust(PassageStore.owner(core), player.getUUID(), player.hasPermissions(2),
                BulwarkConfig.get(BulwarkConfig.ACCESS_OP_BYPASS));
    }
}
