package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public record FieldMotionPayload(FieldEventPayload event) implements CustomPacketPayload {
    private static final double RANGE_SQUARED = 96 * 96;
    public static final Type<FieldMotionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "field_motion"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FieldMotionPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> FieldEventPayload.STREAM_CODEC.encode(buffer, payload.event()),
            buffer -> new FieldMotionPayload(FieldEventPayload.STREAM_CODEC.decode(buffer)));

    public void sendNear(ServerLevel level, Vec3 point) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(point) <= RANGE_SQUARED && player.connection.hasChannel(TYPE)) {
                PacketDistributor.sendToPlayer(player, this);
            }
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
