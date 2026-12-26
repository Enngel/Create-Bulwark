package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.core.StatusDelivery;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CoreStatusRequestPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<CoreStatusRequestPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "core_status_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CoreStatusRequestPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> b.writeBlockPos(p.pos), b -> new CoreStatusRequestPayload(b.readBlockPos()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CoreStatusRequestPayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                StatusDelivery.answer(sp, p.pos);
            }
        });
    }
}
