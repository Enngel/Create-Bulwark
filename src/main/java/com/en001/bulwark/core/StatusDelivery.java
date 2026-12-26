package com.en001.bulwark.core;

import com.en001.bulwark.content.module.BulwarkModule;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;

import java.util.Map;
import java.util.WeakHashMap;

public final class StatusDelivery {
    private static final Map<ServerPlayer, Requests> REQUESTS = new WeakHashMap<>();

    static final class Requests {
        private final BlockPos[] recent = new BlockPos[4];
        private long tick;
        private int size;

        boolean admit(long now, BlockPos pos) {
            if (tick != now) {
                tick = now;
                size = 0;
            }
            if (size == recent.length) {
                return false;
            }
            for (int i = 0; i < size; i++) {
                if (pos.equals(recent[i])) {
                    return false;
                }
            }
            recent[size++] = pos.immutable();
            return true;
        }
    }

    private StatusDelivery() {
    }

    public static void onChunkSent(ChunkWatchEvent.Sent event) {
        try {
            ServerLevel level = event.getLevel();
            ServerPlayer player = event.getPlayer();
            for (Map.Entry<BlockPos, BlockEntity> e : event.getChunk().getBlockEntities().entrySet()) {
                if (e.getValue() instanceof BulwarkCoreHolder holder) {
                    holder.bulwark$assembly().sendStatusTo(player, level, e.getKey());
                }
            }
        } catch (Throwable t) {
            com.en001.bulwark.field.ImpactHooks.warnOnce(t);
        }
    }

    public static void answer(ServerPlayer player, BlockPos pos) {
        if (!(player.level() instanceof ServerLevel level) || !FieldAccessService.inReach(player, pos, 64)
                || !REQUESTS.computeIfAbsent(player, ignored -> new Requests()).admit(level.getGameTime(), pos)) {
            return;
        }
        BlockEntity be = FieldAccessService.loaded(level, pos);
        BlockPos core = pos;
        if (be instanceof BulwarkModule m) {
            core = m.bulwark$core();
            var link = be.getUpdatePacket();
            if (link != null) {
                player.connection.send(link);
            }
            be = FieldAccessService.loaded(level, core);
        }
        if (be instanceof BulwarkCoreHolder holder) {
            holder.bulwark$assembly().sendStatusTo(player, level, core);
        }
    }
}
