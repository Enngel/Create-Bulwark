package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ShieldTypesPayload(String json) implements CustomPacketPayload {
    public static final Type<ShieldTypesPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "shield_types"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShieldTypesPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> buf.writeUtf(p.json, 262144),
            buf -> new ShieldTypesPayload(buf.readUtf(262144)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
