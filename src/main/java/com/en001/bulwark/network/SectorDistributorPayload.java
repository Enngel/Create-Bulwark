package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.content.module.SectorDistributorBlockEntity;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.SectorModel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;

public record SectorDistributorPayload(BlockPos pos, int[] shares, List<String> styles) implements CustomPacketPayload {
    public static final Type<SectorDistributorPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "sector_distributor"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SectorDistributorPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeBlockPos(p.pos);
                for (int i = 0; i < SectorModel.COUNT; i++) {
                    b.writeVarInt(i < p.shares.length ? p.shares[i] : 0);
                }
                for (int i = 0; i < SectorModel.COUNT; i++) {
                    WireText.write(b, i < p.styles.size() && p.styles.get(i) != null ? p.styles.get(i) : "", 96);
                }
            },
            b -> {
                BlockPos pos = b.readBlockPos();
                int[] s = new int[SectorModel.COUNT];
                for (int i = 0; i < SectorModel.COUNT; i++) {
                    s[i] = b.readVarInt();
                }
                List<String> st = new ArrayList<>();
                for (int i = 0; i < SectorModel.COUNT; i++) {
                    st.add(b.readUtf(96));
                }
                return new SectorDistributorPayload(pos, s, st);
            });

    public static void register(PayloadRegistrar r) {
        r.playToServer(TYPE, STREAM_CODEC, SectorDistributorPayload::handle);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(SectorDistributorPayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || !FieldAccessService.inReach(sp, p.pos, 8)
                    || !(FieldAccessService.loaded(sp.serverLevel(), p.pos) instanceof SectorDistributorBlockEntity be)
                    || !FieldAccessService.mayEditModule(sp.serverLevel(), p.pos, sp)) {
                return;
            }
            be.apply(p.shares, p.styles);
        });
    }
}
