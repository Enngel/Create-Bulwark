package com.en001.bulwark.core;

import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public final class StaticState {
    private StaticState() {
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        clearAll();
    }

    public static void clearAll() {
        FieldMetrics.reset();
        com.en001.bulwark.network.ArchitectApplyPayload.clear();
        com.en001.bulwark.field.ImpactHooks.clearRecentBounces();
        com.en001.bulwark.field.BeamShields.clear();
        com.en001.bulwark.visibility.FieldPresence.clear();
        com.en001.bulwark.field.BulwarkFieldEngine.clear();
        com.en001.bulwark.field.ShotSweep.clear();
        com.en001.bulwark.field.PerkAuras.clear();
        com.en001.bulwark.content.energy.EmergencyRacks.clear();
        com.en001.bulwark.content.energy.MooringCouplers.clear();
    }
}
