package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.client.ClientFieldInfo;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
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

import java.util.ArrayList;
import java.util.List;

public final class FieldInfoPayloads {
    public static final int MAX_HITS = 10;

    private FieldInfoPayloads() {
    }

    public static void register(PayloadRegistrar r) {
        r.playToServer(Request.TYPE, Request.STREAM_CODEC, Request::handle);
        r.playToServer(SetGates.TYPE, SetGates.STREAM_CODEC, SetGates::handle);
        r.playToClient(Info.TYPE, Info.STREAM_CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientFieldInfo.put(p)));
    }

    public record HitLine(int ageTicks, String type, float damage, boolean leaked) {
    }

    public record Request(BlockPos table) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "field_info_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> STREAM_CODEC = StreamCodec.of(
                (b, p) -> b.writeBlockPos(p.table), b -> new Request(b.readBlockPos()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        static void handle(Request p, IPayloadContext ctx) {
            ctx.enqueueWork(() -> {
                BlockEntity core = ArchitectApplyPayload.coreFor(ctx, p.table, false);
                if (core != null && !RequestLimit.tooSoon((ServerPlayer) ctx.player(), RequestLimit.Kind.INFO)) {
                    send((ServerPlayer) ctx.player(), core);
                }
            });
        }
    }

    public record SetGates(BlockPos table, byte mask) implements CustomPacketPayload {
        public static final Type<SetGates> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "field_set_gates"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SetGates> STREAM_CODEC = StreamCodec.of(
                (b, p) -> {
                    b.writeBlockPos(p.table);
                    b.writeByte(p.mask);
                },
                b -> new SetGates(b.readBlockPos(), b.readByte()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        static void handle(SetGates p, IPayloadContext ctx) {
            ctx.enqueueWork(() -> {
                BlockEntity core = ArchitectApplyPayload.coreFor(ctx, p.table, true);
                if (core == null) {
                    return;
                }
                CoreAssembly a = ((BulwarkCoreHolder) core).bulwark$assembly();
                PassageStore.claimOwner(core, ctx.player().getUUID());
                a.setSavedGates(p.mask & 0x3F);
                core.setChanged();
                a.forceSync();
                send((ServerPlayer) ctx.player(), core);
            });
        }
    }

    public record Info(BlockPos core, byte savedGates, byte linkGates, List<HitLine> hits) implements CustomPacketPayload {
        public static final Type<Info> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "field_info"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Info> STREAM_CODEC = StreamCodec.of(
                (b, p) -> {
                    b.writeBlockPos(p.core);
                    b.writeByte(p.savedGates);
                    b.writeByte(p.linkGates);
                    int n = Math.min(MAX_HITS, p.hits.size());
                    b.writeVarInt(n);
                    for (int i = 0; i < n; i++) {
                        HitLine h = p.hits.get(i);
                        b.writeVarInt(Math.max(0, h.ageTicks()));
                        WireText.write(b, h.type(), 128);
                        b.writeFloat(h.damage());
                        b.writeBoolean(h.leaked());
                    }
                },
                b -> {
                    BlockPos core = b.readBlockPos();
                    byte saved = b.readByte();
                    byte link = b.readByte();
                    int n = Math.min(MAX_HITS, b.readVarInt());
                    List<HitLine> hits = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        hits.add(new HitLine(b.readVarInt(), b.readUtf(128), b.readFloat(), b.readBoolean()));
                    }
                    return new Info(core, saved, link, hits);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static List<HitLine> lines(List<CoreAssembly.LogEntry> log, long now) {
        List<HitLine> out = new ArrayList<>();
        for (CoreAssembly.LogEntry e : log) {
            if (out.size() >= MAX_HITS) {
                break;
            }
            long age = Math.max(0, now - e.tick());
            out.add(new HitLine((int) Math.min(Integer.MAX_VALUE, age), e.type() == null ? "" : e.type(), e.damage(), e.leaked()));
        }
        return out;
    }

    private static void send(ServerPlayer sp, BlockEntity core) {
        CoreAssembly a = ((BulwarkCoreHolder) core).bulwark$assembly();
        long now = core.getLevel() == null ? 0 : core.getLevel().getGameTime();
        PacketDistributor.sendToPlayer(sp, new Info(core.getBlockPos(), (byte) a.savedGateMask(), (byte) a.linkGateMask(),
                lines(a.log(), now)));
    }
}
