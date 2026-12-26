package com.en001.bulwark.content.module;

import java.util.Locale;

public enum ModuleType {
    FIELD_DYNAMO,
    INTEGRITY_MATRIX,
    REGENERATOR_COIL,
    RADIATOR_FINS,
    FLYWHEEL_CAPACITOR,
    SIGNAL_INTERFACE,
    CREATIVE_FIELD_CELL,
    THREAT_RELAY,
    FREQUENCY_MODULATOR,
    PATTERN_PROJECTOR,
    SHAPE_LENS,
    ARCHITECT_TABLE,
    IMPACT_SENSOR,
    FIELD_LINK,
    SECTOR_DISTRIBUTOR,
    ENERGY_PORT,
    LIGHTNING_COLLECTOR,
    OVERCHARGE_COIL,
    FIELD_ANALYZER,
    EMERGENCY_RACK,
    MOORING_COUPLER,
    WARD_PLATE,
    SERVICE_METER,
    REACTOR_COUPLING;

    public String key() {
        return "create_bulwark.module." + name().toLowerCase(Locale.ROOT);
    }
}
