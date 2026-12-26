package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.content.analyzer.FieldAnalyzerBlockEntity;
import com.en001.bulwark.core.AnalyzerHistory;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.PanelStress;
import com.en001.bulwark.core.SectorModel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class AnalyzerPayloads {
    public static final int MAX_HITS = 12;
    private static final Map<ServerPlayer, Long> LAST_REQUEST = new WeakHashMap<>();

    private AnalyzerPayloads() {
    }

    public static void register(PayloadRegistrar r) {
        r.playToServer(Request.TYPE, Request.STREAM_CODEC, Request::handle);
        r.playToClient(Data.TYPE, Data.STREAM_CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.en001.bulwark.client.ClientAnalyzer.put(p)));
        r.playToClient(Outbound.TYPE, Outbound.STREAM_CODEC, (p, ctx) ->
                ctx.enqueueWork(() -> com.en001.bulwark.client.ClientAnalyzer.putOutbound(p)));
    }

    public record Hit(int ageTicks, String type, float damage, boolean leaked, int sector, String source) {
    }

    public record Request(BlockPos analyzer) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "analyzer_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> STREAM_CODEC = StreamCodec.of(
                (b, p) -> b.writeBlockPos(p.analyzer), b -> new Request(b.readBlockPos()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        static void handle(Request p, IPayloadContext ctx) {
            ctx.enqueueWork(() -> {
                if (!(ctx.player() instanceof ServerPlayer sp) || !(sp.level() instanceof ServerLevel level)) {
                    return;
                }
                BlockPos a = p.analyzer;
                long now = level.getGameTime();
                Long previous = LAST_REQUEST.get(sp);
                if ((previous != null && now >= previous && now - previous < 10)
                        || !FieldAccessService.inReach(sp, a, 8)
                        || !(FieldAccessService.loaded(level, a) instanceof FieldAnalyzerBlockEntity analyzer)) {
                    return;
                }
                LAST_REQUEST.put(sp, now);
                BlockPos core = analyzer.bulwark$field();
                BlockEntity be = FieldAccessService.loaded(level, core);
                if (be instanceof BulwarkCoreHolder h && h.bulwark$assembly().linked()) {
                    CoreAssembly assembly = h.bulwark$assembly();
                    com.en001.bulwark.core.FieldMetrics.inc("analyzer:data");
                    assembly.sendStatusTo(sp, level, core);
                    PacketDistributor.sendToPlayer(sp, build(a, core, assembly, now, FieldAccessService.check(be, sp).allowed()));
                    if (sp.connection.hasChannel(Outbound.TYPE)) {
                        CoreAssembly pool = assembly.fleetLeader() == null ? assembly
                                : FieldAccessService.loaded(level, assembly.fleetLeader()) instanceof BulwarkCoreHolder leader
                                ? leader.bulwark$assembly() : null;
                        if (pool != null) {
                            PacketDistributor.sendToPlayer(sp, new Outbound(a, core, pool.outboundPaid(), pool.outboundDenied(), pool.outboundSpent()));
                        }
                    }
                } else {
                    com.en001.bulwark.core.FieldMetrics.inc("analyzer:unlinked");
                    PacketDistributor.sendToPlayer(sp, Data.notConnected(a));
                }
            });
        }
    }

    public record Outbound(BlockPos analyzer, BlockPos core, long paid, long denied, double pulseSpent) implements CustomPacketPayload {
        public static final Type<Outbound> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "analyzer_outbound"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Outbound> STREAM_CODEC = StreamCodec.of((b, p) -> {
            b.writeBlockPos(p.analyzer);
            b.writeBlockPos(p.core);
            b.writeVarLong(p.paid);
            b.writeVarLong(p.denied);
            b.writeDouble(p.pulseSpent);
        }, b -> new Outbound(b.readBlockPos(), b.readBlockPos(), b.readVarLong(), b.readVarLong(), b.readDouble()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static Data build(BlockPos analyzer, BlockPos core, CoreAssembly a, long now, boolean own) {
        AnalyzerHistory h = a.analyzerHistory();
        List<Hit> hits = new ArrayList<>();
        for (CoreAssembly.LogEntry e : a.log()) {
            if (hits.size() >= MAX_HITS) {
                break;
            }
            hits.add(new Hit((int) Math.min(Integer.MAX_VALUE, Math.max(0, now - e.tick())), e.type() == null ? "" : e.type(),
                    e.damage(), e.leaked(), e.sector(), !own || e.source() == null ? "" : e.source()));
        }
        return new Data(analyzer, true, core, com.en001.bulwark.compat.SelfCheck.shortVerdict(),
                h.series(AnalyzerHistory.INTEGRITY), h.series(AnalyzerHistory.PULSE), h.series(AnalyzerHistory.FE),
                h.series(AnalyzerHistory.TEMPERATURE), hits, a.sectorFillMap(), a.panelStressMap(), a.panelOpenMask(),
                a.fizzling(), a.openBreaches());
    }

    public record Data(BlockPos analyzer, boolean connected, BlockPos core, String verdict, float[] integrity, float[] pulse,
                       float[] fe, float[] temperature, List<Hit> hits, float[] sectors, float[] panels, long openPanels,
                       boolean fizzle, int breaches) implements CustomPacketPayload {
        public static final Type<Data> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "analyzer_data"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> STREAM_CODEC = StreamCodec.of(Data::write, Data::read);

        static Data notConnected(BlockPos analyzer) {
            return new Data(analyzer, false, analyzer, com.en001.bulwark.compat.SelfCheck.shortVerdict(), new float[0], new float[0],
                    new float[0], new float[0], List.of(), new float[SectorModel.COUNT], new float[PanelStress.COUNT], 0L, false, 0);
        }

        private static void writeSeries(RegistryFriendlyByteBuf b, float[] s) {
            int n = Math.min(AnalyzerHistory.LENGTH, s.length);
            b.writeVarInt(n);
            for (int i = 0; i < n; i++) {
                b.writeFloat(s[i]);
            }
        }

        private static float[] readSeries(RegistryFriendlyByteBuf b) {
            int n = Math.min(AnalyzerHistory.LENGTH, Math.max(0, b.readVarInt()));
            float[] s = new float[n];
            for (int i = 0; i < n; i++) {
                s[i] = b.readFloat();
            }
            return s;
        }

        private static void write(RegistryFriendlyByteBuf b, Data p) {
            b.writeBlockPos(p.analyzer);
            b.writeBoolean(p.connected);
            b.writeBlockPos(p.core);
            WireText.write(b, p.verdict, 256);
            writeSeries(b, p.integrity);
            writeSeries(b, p.pulse);
            writeSeries(b, p.fe);
            writeSeries(b, p.temperature);
            int n = Math.min(MAX_HITS, p.hits.size());
            b.writeVarInt(n);
            for (int i = 0; i < n; i++) {
                Hit h = p.hits.get(i);
                b.writeVarInt(Math.max(0, h.ageTicks()));
                WireText.write(b, h.type(), 128);
                b.writeFloat(h.damage());
                b.writeBoolean(h.leaked());
                b.writeByte(h.sector());
                WireText.write(b, h.source(), 128);
            }
            for (int i = 0; i < SectorModel.COUNT; i++) {
                b.writeFloat(i < p.sectors.length ? p.sectors[i] : -1f);
            }
            for (int i = 0; i < PanelStress.COUNT; i++) {
                b.writeFloat(i < p.panels.length ? p.panels[i] : 0f);
            }
            b.writeLong(p.openPanels);
            b.writeBoolean(p.fizzle);
            b.writeVarInt(Math.max(0, p.breaches));
        }

        private static Data read(RegistryFriendlyByteBuf b) {
            BlockPos analyzer = b.readBlockPos();
            boolean connected = b.readBoolean();
            BlockPos core = b.readBlockPos();
            String verdict = b.readUtf(256);
            float[] integ = readSeries(b), pulse = readSeries(b), fe = readSeries(b), temp = readSeries(b);
            int n = Math.min(MAX_HITS, Math.max(0, b.readVarInt()));
            List<Hit> hits = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                hits.add(new Hit(b.readVarInt(), b.readUtf(128), b.readFloat(), b.readBoolean(), b.readByte(), b.readUtf(128)));
            }
            float[] sectors = new float[SectorModel.COUNT];
            for (int i = 0; i < sectors.length; i++) {
                sectors[i] = b.readFloat();
            }
            float[] panels = new float[PanelStress.COUNT];
            for (int i = 0; i < panels.length; i++) {
                panels[i] = b.readFloat();
            }
            return new Data(analyzer, connected, core, verdict, integ, pulse, fe, temp, hits, sectors, panels, b.readLong(),
                    b.readBoolean(), b.readVarInt());
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
