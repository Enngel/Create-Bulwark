package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.content.anchor.FieldAnchorBlockEntity;
import com.en001.bulwark.core.FieldAccessService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public record AnchorRadiusPayload(BlockPos pos, float radius) implements CustomPacketPayload {
    public static final Type<AnchorRadiusPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "anchor_radius"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AnchorRadiusPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, AnchorRadiusPayload::pos, ByteBufCodecs.FLOAT, AnchorRadiusPayload::radius, AnchorRadiusPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(PayloadRegistrar r) {
        r.playToServer(TYPE, STREAM_CODEC, AnchorRadiusPayload::handle);
    }

    private static void handle(AnchorRadiusPayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player && FieldAccessService.inReach(player, p.pos(), 8)
                    && FieldAccessService.loaded(player.serverLevel(), p.pos()) instanceof FieldAnchorBlockEntity be
                    && FieldAccessService.mayEdit(be, player)) {
                be.bulwark$setBaseSize(false, p.radius());
            }
        });
    }
}
