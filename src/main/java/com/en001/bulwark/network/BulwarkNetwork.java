package com.en001.bulwark.network;

import com.en001.bulwark.client.ClientCoreCache;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class BulwarkNetwork {
    private BulwarkNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("2").optional();
        PayloadRegistrar sizing = r.versioned("3");
        sizing.playToClient(CoreStatusPayload.TYPE, CoreStatusPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    ClientCoreCache.put(payload);
                    com.en001.bulwark.client.screen.ClientScreens.onStatus();
                }));
        r.playToClient(HullMeshPayload.TYPE, HullMeshPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.en001.bulwark.client.ClientHullMeshes.put(payload)));
        FieldPresencePayload.register(r);
        r.playToServer(CoreStatusRequestPayload.TYPE, CoreStatusRequestPayload.STREAM_CODEC, CoreStatusRequestPayload::handle);
        r.playToClient(FieldEventPayload.TYPE, FieldEventPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.en001.bulwark.client.visual.ClientFieldEvents.on(payload)));
        r.playToClient(FieldMotionPayload.TYPE, FieldMotionPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.en001.bulwark.client.visual.ClientFieldEvents.onMotion(payload)));
        r.playToClient(ShotCaughtPayload.TYPE, ShotCaughtPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.en001.bulwark.client.ClientShots.caught(payload)));
        sizing.playToServer(ArchitectApplyPayload.TYPE, ArchitectApplyPayload.STREAM_CODEC, ArchitectApplyPayload::handle);
        r.playToClient(ShieldTypesPayload.TYPE, ShieldTypesPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.en001.bulwark.shape.ShieldTypes.acceptSync(payload.json())));
        PassagePayloads.register(r);
        SectorDistributorPayload.register(r);
        FieldInfoPayloads.register(r);
        AnalyzerPayloads.register(r);
        FieldTrustPayloads.register(r);
        AnchorRadiusPayload.register(r);
    }
}
