package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.client.ClientPassageCache;
import com.en001.bulwark.core.PassageRules;
import com.en001.bulwark.core.PassageStore;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class PassagePayloads {
    private static final int MAX_TEXT = 1024;

    private PassagePayloads() {
    }

    public static void register(PayloadRegistrar r) {
        r.playToServer(Request.TYPE, Request.STREAM_CODEC, Request::handle);
        r.playToServer(Apply.TYPE, Apply.STREAM_CODEC, Apply::handle);
        r.playToServer(Filter.TYPE, Filter.STREAM_CODEC, Filter::handle);
        r.playToClient(Sync.TYPE, Sync.STREAM_CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> ClientPassageCache.put(p.core(), p.rules(), p.base(), p.filter())));
    }

    public record Request(BlockPos table) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "passage_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> STREAM_CODEC = StreamCodec.of(
                (b, p) -> b.writeBlockPos(p.table), b -> new Request(b.readBlockPos()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        static void handle(Request p, IPayloadContext ctx) {
            ctx.enqueueWork(() -> {
                BlockEntity core = ArchitectApplyPayload.coreFor(ctx, p.table, false);
                if (core != null && !RequestLimit.tooSoon((ServerPlayer) ctx.player(), RequestLimit.Kind.PASSAGE)) {
                    sync((ServerPlayer) ctx.player(), core);
                }
            });
        }
    }

    public record Apply(BlockPos table, String rules) implements CustomPacketPayload {
        public static final Type<Apply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "passage_apply"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Apply> STREAM_CODEC = StreamCodec.of(
                (b, p) -> {
                    b.writeBlockPos(p.table);
                    b.writeUtf(p.rules, MAX_TEXT);
                },
                b -> new Apply(b.readBlockPos(), b.readUtf(MAX_TEXT)));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        static void handle(Apply p, IPayloadContext ctx) {
            ctx.enqueueWork(() -> {
                BlockEntity core = ArchitectApplyPayload.coreFor(ctx, p.table, true);
                if (core == null) {
                    return;
                }
                PassageRules rules = p.rules == null || p.rules.isBlank() ? null
                        : PassageRules.decode(p.rules);
                PassageStore.claimOwner(core, ctx.player().getUUID());
                PassageStore.set(core, rules);
                sync((ServerPlayer) ctx.player(), core);
            });
        }
    }

    public record Filter(BlockPos table, boolean clear) implements CustomPacketPayload {
        public static final Type<Filter> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "passage_filter"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Filter> STREAM_CODEC = StreamCodec.of(
                (b, p) -> {
                    b.writeBlockPos(p.table);
                    b.writeBoolean(p.clear);
                },
                b -> new Filter(b.readBlockPos(), b.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        static void handle(Filter p, IPayloadContext ctx) {
            ctx.enqueueWork(() -> {
                BlockEntity core = ArchitectApplyPayload.coreFor(ctx, p.table, true);
                if (core == null) {
                    return;
                }
                net.minecraft.world.item.ItemStack held = ctx.player().getMainHandItem();
                PassageStore.setFilter(core, p.clear ? net.minecraft.world.item.ItemStack.EMPTY : held);
                sync((ServerPlayer) ctx.player(), core);
            });
        }
    }

    public record Sync(BlockPos core, String rules, String base, net.minecraft.world.item.ItemStack filter) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "passage_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC = StreamCodec.of(
                (b, p) -> {
                    b.writeBlockPos(p.core);
                    b.writeUtf(p.rules, MAX_TEXT);
                    b.writeUtf(p.base, MAX_TEXT);
                    net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.encode(b, p.filter);
                },
                b -> new Sync(b.readBlockPos(), b.readUtf(MAX_TEXT), b.readUtf(MAX_TEXT),
                        net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.decode(b)));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static void sync(ServerPlayer sp, BlockEntity core) {
        PassageRules own = PassageStore.get(core);
        PacketDistributor.sendToPlayer(sp, new Sync(core.getBlockPos(), own == null ? "" : own.encode(), PassageStore.baseRules().encode(),
                PassageStore.filter(core)));
    }
}
