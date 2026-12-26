package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public record ShotCaughtPayload(int entityId, double x, double y, double z) implements CustomPacketPayload {
    private static final double RANGE = 512;

    public static final Type<ShotCaughtPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "shot_caught"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShotCaughtPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.entityId);
                b.writeDouble(p.x);
                b.writeDouble(p.y);
                b.writeDouble(p.z);
            },
            b -> new ShotCaughtPayload(b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble()));

    public static void announce(ServerLevel level, Entity projectile, Vec3 at) {
        ShotCaughtPayload payload = new ShotCaughtPayload(projectile.getId(), at.x, at.y, at.z);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(projectile) <= RANGE * RANGE && player.connection.hasChannel(TYPE)) {
                PacketDistributor.sendToPlayer(player, payload);
                player.connection.getConnection().flushChannel();
            }
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
