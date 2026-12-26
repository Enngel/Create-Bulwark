package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public record FieldPresencePayload(ResourceKey<Level> dimension, BlockPos pos, CoreStatusPayload status, boolean onMap, boolean gone)
        implements CustomPacketPayload {
    public static final Type<FieldPresencePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "field_presence"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FieldPresencePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeResourceKey(p.dimension);
                buf.writeBlockPos(p.pos);
                buf.writeBoolean(p.status != null);
                if (p.status != null) {
                    CoreStatusPayload.STREAM_CODEC.encode(buf, p.status);
                }
                buf.writeBoolean(p.onMap);
                buf.writeBoolean(p.gone);
            },
            buf -> new FieldPresencePayload(buf.readResourceKey(Registries.DIMENSION), buf.readBlockPos(),
                    buf.readBoolean() ? CoreStatusPayload.STREAM_CODEC.decode(buf) : null, buf.readBoolean(), buf.readBoolean()));

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.en001.bulwark.client.visual.DistantFields.accept(payload)));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
