package com.en001.bulwark;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class BulwarkConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.DoubleValue DYNAMO_STRESS_PER_RPM;
    public static final ModConfigSpec.DoubleValue DYNAMO_FC_PER_RPM;
    public static final ModConfigSpec.IntValue DYNAMO_MIN_RPM;
    public static final ModConfigSpec.DoubleValue CORE_BUFFER_FC;
    public static final ModConfigSpec.DoubleValue CAPACITOR_FC;
    public static final ModConfigSpec.DoubleValue CREATIVE_CELL_FC;
    public static final ModConfigSpec.DoubleValue CAPACITOR_DISCHARGE_SHARE;
    public static final ModConfigSpec.BooleanValue SOFT_COLLAPSE;
    public static final ModConfigSpec.DoubleValue SOFT_COLLAPSE_SHARE;
    public static final ModConfigSpec.DoubleValue SOFT_COLLAPSE_MAX_HIT;
    public static final ModConfigSpec.DoubleValue SOFT_COLLAPSE_RECOVER;
    public static final ModConfigSpec.DoubleValue LAYER_OVERFLOW_SHARE;
    public static final ModConfigSpec.DoubleValue ADAPTIVE_HARMONICS;
    public static final ModConfigSpec.IntValue HARMONICS_WINDOW;
    public static final ModConfigSpec.DoubleValue OVERCHARGE_PER_COIL;
    public static final ModConfigSpec.DoubleValue OVERCHARGE_MAX;
    public static final ModConfigSpec.DoubleValue OVERCHARGE_DECAY;
    public static final ModConfigSpec.DoubleValue EMERGENCY_CELL_FC;
    public static final ModConfigSpec.DoubleValue EMERGENCY_RESTORE_SHARE, EMERGENCY_RECHARGE_RATE, EMERGENCY_RECHARGE_COST,
            EMERGENCY_FE_PER_PULSE, EMERGENCY_LINK_RANGE, EMERGENCY_LINK_LOSS;
    public static final ModConfigSpec.DoubleValue MOORING_RATE, MOORING_LOSS, MOORING_RESERVE, MOORING_REACH,
            WARD_RADIUS, WARD_SHARE, WARD_STORE, WARD_RATE;
    public static final ModConfigSpec.IntValue WARD_TICKS;
    public static final ModConfigSpec.IntValue EMERGENCY_COOLDOWN, PROTOCOL_CHANGEOVER;
    public static final ModConfigSpec.BooleanValue GYRO_TORQUE;
    public static final ModConfigSpec.DoubleValue GYRO_MOMENTUM;
    public static final ModConfigSpec.DoubleValue GYRO_MAX_IMPULSE;
    public static final ModConfigSpec.DoubleValue LIGHTNING_FC;
    public static final ModConfigSpec.DoubleValue LIGHTNING_OVERFLOW_DAMAGE;
    public static final ModConfigSpec.DoubleValue BUS_LOSS_PER_SEGMENT;
    public static final ModConfigSpec.DoubleValue BUS_MAX_LOSS;

    public static final ModConfigSpec.DoubleValue INTEGRITY_PER_MATRIX;
    public static final ModConfigSpec.DoubleValue REGEN_BASE_PCT;
    public static final ModConfigSpec.DoubleValue REGEN_PER_COIL_PCT;
    public static final ModConfigSpec.IntValue REGEN_MAX_COILS;
    public static final ModConfigSpec.DoubleValue REGEN_FC_PER_POINT;
    public static final ModConfigSpec.IntValue REGEN_DELAY_TICKS;
    public static final ModConfigSpec.DoubleValue REGEN_FLOOR;

    public static final ModConfigSpec.DoubleValue RESONANT_INTEGRITY;
    public static final ModConfigSpec.DoubleValue RESONANT_REGEN;
    public static final ModConfigSpec.DoubleValue FUEL_ONLY_REGEN;
    public static final ModConfigSpec.IntValue RESONANCE_RAMP_TICKS;
    public static final ModConfigSpec.DoubleValue RESONANCE_HEAT_GAIN;

    public static final ModConfigSpec.IntValue LOCKOUT_TICKS;
    public static final ModConfigSpec.IntValue LOCKOUT_PER_COLLAPSE_TICKS;
    public static final ModConfigSpec.IntValue LOCKOUT_MAX_TICKS;
    public static final ModConfigSpec.IntValue FATIGUE_WINDOW_TICKS;
    public static final ModConfigSpec.IntValue COLD_START_TICKS;
    public static final ModConfigSpec.DoubleValue COLD_START_FRACTION;

    public static final ModConfigSpec.DoubleValue AMBIENT_C;
    public static final ModConfigSpec.DoubleValue PULSE_HEAT_PER_CAPACITY;
    public static final ModConfigSpec.DoubleValue FIN_COOLING_PER_FACE;
    public static final ModConfigSpec.DoubleValue PASSIVE_COOLING;
    public static final ModConfigSpec.DoubleValue BAND_WARM;
    public static final ModConfigSpec.DoubleValue BAND_HOT;
    public static final ModConfigSpec.DoubleValue BAND_OVERHEAT;
    public static final ModConfigSpec.DoubleValue BAND_MELTDOWN;
    public static final ModConfigSpec.IntValue OVERHEAT_GRACE_TICKS;
    public static final ModConfigSpec.DoubleValue OVERHEAT_DRAIN, MELTDOWN_DRAIN;
    public static final ModConfigSpec.DoubleValue HOT_INTEGRITY_PENALTY;
    public static final ModConfigSpec.DoubleValue WARM_REGEN;

    public static final ModConfigSpec.DoubleValue ANGLE_MIN;
    public static final ModConfigSpec.DoubleValue DEFAULT_K;
    public static final ModConfigSpec.DoubleValue DEFAULT_MIN_DAMAGE;
    public static final ModConfigSpec.DoubleValue DEFAULT_MAX_DAMAGE;
    public static final ModConfigSpec.DoubleValue EXPLOSION_PER_RADIUS2;
    public static final ModConfigSpec.BooleanValue PANEL_STRESS;
    public static final ModConfigSpec.DoubleValue PANEL_CAPACITY;
    public static final ModConfigSpec.DoubleValue PANEL_DECAY;
    public static final ModConfigSpec.DoubleValue PANEL_RESEAL;
    public static final ModConfigSpec.DoubleValue BREACH_SPREAD;
    public static final ModConfigSpec.DoubleValue CBC_EXPLOSION_RADIUS_SCALE;
    public static final ModConfigSpec.DoubleValue EXPLOSION_MAX_RADIUS;
    public static final ModConfigSpec.BooleanValue INTERCEPT_NTGL;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> SHIELD_STOPS_CLASSES;
    public static final ModConfigSpec.BooleanValue SHELLS_DETONATE_AT_FIELDS;
    public static final ModConfigSpec.BooleanValue CANNON_BLASTS_DROP_NOTHING;
    public static final ModConfigSpec.DoubleValue PROJECTILE_BOUNCE_STRENGTH, SHELL_BOUNCE_CHANCE, OUTWARD_SHOT_PULSE_FRACTION, OUTWARD_SHOT_MIN_FRACTION,
            MIRROR_BASE_PULSE_FRACTION, MIRROR_REF_DAMAGE, MIRROR_GROWTH, MIRROR_MIN_PULSE_FRACTION;
    public static final ModConfigSpec.DoubleValue STRENGTH_REF_MATRICES, STRENGTH_EXPONENT, STRENGTH_MIN;
    public static final ModConfigSpec.IntValue FUEL_FE_PER_BURN_TICK, FUEL_BURN_TICKS_PER_TICK;
    public static final ModConfigSpec.IntValue MAX_FIN_FACES;
    public static final ModConfigSpec.DoubleValue FIN_FACE_FALLOFF;
    public static final ModConfigSpec.BooleanValue HULL_SKIN_GLUED;
    public static final double DEFAULT_HULL_SKIN_GAP = 0.004;
    public static final ModConfigSpec.DoubleValue HULL_SKIN_RENDER_OFFSET;
    public static final ModConfigSpec.BooleanValue HULL_SKIN_PARTIAL_BLOCKS;
    public static final ModConfigSpec.IntValue HULL_SKIN_MAX_TRIANGLES, HULL_SKIN_MAX_COLLISION_TRIANGLES;
    public static final ModConfigSpec.IntValue HULL_SKIN_SEAL_OPENINGS;
    public static final ModConfigSpec.BooleanValue HULL_SKIN_SKIP_APPENDAGES;


    public static final ModConfigSpec.BooleanValue ACCESS_OP_BYPASS, ACCESS_CREATIVE_BYPASS,
            ACCESS_GUARD_PLACEMENT, ACCESS_COMPUTER_APPROVAL;
    public static final ModConfigSpec.IntValue MAX_FIELDS_PER_OWNER;
    public static final ModConfigSpec.IntValue POWER_RAMP_TICKS;
    public static final ModConfigSpec.IntValue PROJECTILE_MAX_BOUNCES, MIRROR_MAX_REFLECTIONS, MIRROR_MAX_PER_TICK;
    public static final ModConfigSpec.BooleanValue INTERCEPT_CEC_LASER;
    public static final ModConfigSpec.BooleanValue INTERCEPT_OPTICAL_BEAMS;
    public static final ModConfigSpec.DoubleValue CEC_LASER_DAMAGE;
    public static final ModConfigSpec.DoubleValue CEC_LASER_HEAT;
    public static final ModConfigSpec.DoubleValue CEC_LASER_PANEL;
    public static final ModConfigSpec.BooleanValue INTERCEPT_MOWZIE_BEAM;
    public static final ModConfigSpec.DoubleValue MOWZIE_BEAM_DAMAGE;
    public static final ModConfigSpec.BooleanValue INTERCEPT_MOWZIE_SUNSTRIKE;
    public static final ModConfigSpec.DoubleValue MOWZIE_SUNSTRIKE_DAMAGE;
    public static final ModConfigSpec.BooleanValue SECTOR_MODE;
    public static final ModConfigSpec.BooleanValue ENERGY_RULE;
    public static final ModConfigSpec.BooleanValue COLD_START_NEEDS_POWER;
    public static final ModConfigSpec.DoubleValue ENERGY_FE_BASE;
    public static final ModConfigSpec.DoubleValue ENERGY_AREA_EXPONENT;
    public static final ModConfigSpec.DoubleValue ENERGY_POWER_EXPONENT;
    public static final ModConfigSpec.IntValue ENERGY_MAX_INPUT;
    public static final ModConfigSpec.DoubleValue ENERGY_BUFFER_SECONDS, ENERGY_STANDBY_FRACTION, ENERGY_STARTUP_SECONDS;
    public static final ModConfigSpec.IntValue ENERGY_PORT_MAX_RATE;
    public static final ModConfigSpec.DoubleValue REACTOR_OUTPUT_SCALE, REACTOR_FUEL_SCALE, REACTOR_HEAT_SCALE, REACTOR_CIRCULATOR_STRESS;
    public static final ModConfigSpec.IntValue REACTOR_MAX_FINS;
    public static final ModConfigSpec.DoubleValue ENERGY_STARVE_DRAIN;
    public static final ModConfigSpec.IntValue ENERGY_STARVE_GRACE_TICKS;
    public static final ModConfigSpec.DoubleValue ENERGY_UPKEEP_SCALE, ENERGY_LINKED_UPKEEP_SCALE;
    public static final ModConfigSpec.ConfigValue<String> BROWNOUT_DEFAULT;
    public static final ModConfigSpec.DoubleValue BROWNOUT_TARGET_FILL;
    public static final ModConfigSpec.DoubleValue BROWNOUT_GAIN;
    public static final ModConfigSpec.DoubleValue PULSE_RESERVE_SHARE;
    public static final ModConfigSpec.DoubleValue ENERGY_ALERT_SECONDS;
    public static final ModConfigSpec.DoubleValue SECTOR_SPILL;
    public static final ModConfigSpec.DoubleValue SECTOR_BALANCE;
    public static final ModConfigSpec.DoubleValue SECTOR_REOPEN;
    public static final ModConfigSpec.DoubleValue THREAT_FOCUS_SHARE;
    public static final ModConfigSpec.BooleanValue DEBUG_MIRROR_TRACE, DEBUG_FIELD_STATE_TRACE;

    public static final ModConfigSpec.DoubleValue THREAT_RANGE;
    public static final ModConfigSpec.IntValue THREAT_QUIET_TICKS;

    public static final ModConfigSpec.DoubleValue RIFT_SHOCK_C;
    public static final ModConfigSpec.IntValue RIFT_TRANSIT_TICKS;

    public static final ModConfigSpec.IntValue MAX_MODULES;
    public static final ModConfigSpec.IntValue MAX_BUS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("Kinetic power and Pulse (FC)").push("power");
        DYNAMO_STRESS_PER_RPM = b.comment("Stress impact of a Field Dynamo per RPM").defineInRange("dynamoStressPerRpm", 8.0, 0.0, 1024.0);
        DYNAMO_FC_PER_RPM = b.comment("FC per tick produced per RPM").defineInRange("dynamoFcPerRpm", 0.5, 0.0, 100.0);
        DYNAMO_MIN_RPM = b.comment("Below this speed a dynamo produces nothing").defineInRange("dynamoMinRpm", 32, 0, 256);
        CORE_BUFFER_FC = b.comment("FC the core itself can buffer without capacitors").defineInRange("coreBufferFc", 2000.0, 0.0, 1.0e9);
        CAPACITOR_FC = b.comment("FC stored per Flywheel Capacitor").defineInRange("capacitorFc", 20000.0, 0.0, 1.0e9);
        CREATIVE_CELL_FC = b.comment("FC per tick from a Creative Field Cell").defineInRange("creativeCellFc", 100000.0, 0.0, 1.0e9);
        CAPACITOR_DISCHARGE_SHARE = b.comment("The share of its capacity a Flywheel Capacitor can give in one tick (the core's own",
                        "buffer is not capped). Capacitors add up; a burst of actions in one tick needs more flywheels")
                .defineInRange("capacitorDischargeShare", 0.5, 0.01, 1.0);
        EMERGENCY_CELL_FC = b.comment("Pulse an Emergency Cell puts into a field's store at once (up to its capacity)")
                .defineInRange("emergencyCellFc", 40000.0, 0.0, 1.0e9);
        EMERGENCY_RESTORE_SHARE = b.comment("Emergency Rack: the largest part of a field's maximum integrity one cell restores when it stops a collapse (2 Pulse per point)")
                .defineInRange("emergencyRestoreShare", 0.35, 0.01, 1.0);
        EMERGENCY_COOLDOWN = b.comment("Ticks before a field can be saved by a cell again")
                .defineInRange("emergencyCooldownTicks", 600, 0, 72000);
        PROTOCOL_CHANGEOVER = b.comment("Ticks a field takes to change from one operating protocol to another; meanwhile it has the worse side of both")
                .defineInRange("protocolChangeoverTicks", 100, 0, 12000);
        EMERGENCY_RECHARGE_RATE = b.comment("Pulse per tick an Emergency Rack takes from a healthy, quiet field to charge spent cells")
                .defineInRange("emergencyRechargeRate", 20.0, 0.0, 1.0e6);
        EMERGENCY_RECHARGE_COST = b.comment("Pulse paid for each Pulse a cell stores")
                .defineInRange("emergencyRechargeCost", 1.25, 1.0, 100.0);
        EMERGENCY_FE_PER_PULSE = b.comment("FE a cell gives for each of its Pulse while it replaces a field's failed supply (Emergency Rack, Field Anchor); 0 = never")
                .defineInRange("emergencyFePerPulse", 2.0, 0.0, 1000.0);
        EMERGENCY_LINK_RANGE = b.comment("Blocks within which linked racks of one owner send each other a cell; 0 = never")
                .defineInRange("emergencyLinkRange", 128.0, 0.0, 4096.0);
        EMERGENCY_LINK_LOSS = b.comment("Part of a sent charge that is lost at the edge of that range (none right next to it)")
                .defineInRange("emergencyLinkLoss", 0.5, 0.0, 1.0);
        MOORING_RATE = b.comment("Mooring Coupler: the most FE per tick one hose takes from the field that gives")
                .defineInRange("mooringRate", 2000.0, 0.0, 1.0e6);
        MOORING_LOSS = b.comment("Part of that FE lost in the hose")
                .defineInRange("mooringLoss", 0.10, 0.0, 0.95);
        MOORING_RESERVE = b.comment("Part of its FE store the field that gives always keeps")
                .defineInRange("mooringReserve", 0.25, 0.0, 1.0);
        MOORING_REACH = b.comment("Blocks between the mouths of two couplers within which they join")
                .defineInRange("mooringReach", 8.0, 1.0, 32.0);
        com.en001.bulwark.content.service.ServiceConfig.define(b);
        WARD_RADIUS = b.comment("Ward Plate: blocks around the plate that it protects")
                .defineInRange("wardRadius", 6.0, 1.0, 32.0);
        WARD_SHARE = b.comment("Part of a hit next to the plate that Pulse pays for (2 Pulse per point)")
                .defineInRange("wardShare", 0.4, 0.0, 0.9);
        WARD_STORE = b.comment("Size of the store for the last stand, as a part of the field's maximum integrity; 0 = no last stand")
                .defineInRange("wardStore", 0.10, 0.0, 0.5);
        WARD_RATE = b.comment("Points a tick a healthy field puts into that store (2 Pulse per point)")
                .defineInRange("wardRate", 1.0, 0.0, 1000.0);
        WARD_TICKS = b.comment("Ticks a full store lasts when nothing hits it")
                .defineInRange("wardTicks", 200, 1, 12000);
        GYRO_TORQUE = b.comment("Flywheel Capacitors on a Sable ship resist its turning (gyroscopic reaction torque -W x L;",
                        "a reversed capacitor, wrenched, spins the other way so pairs cancel)").define("gyroscopicTorque", true);
        GYRO_MOMENTUM = b.comment("Angular momentum of one full capacitor (Sable physics units)")
                .defineInRange("gyroMomentum", 40.0, 0.0, 1.0e6);
        GYRO_MAX_IMPULSE = b.comment("The largest torque impulse the flywheels apply in one tick (safety clamp)")
                .defineInRange("gyroMaxImpulse", 20.0, 0.0, 1.0e6);
        LIGHTNING_FC = b.comment("Pulse a lightning bolt gives a field (through its shell or a Lightning Rod Collector)")
                .defineInRange("lightningFc", 30000.0, 0.0, 1.0e9);
        LIGHTNING_OVERFLOW_DAMAGE = b.comment("Energy damage per Pulse of a bolt that does not fit in the store")
                .defineInRange("lightningOverflowDamage", 0.02, 0.0, 100.0);
        BUS_LOSS_PER_SEGMENT = b.comment("Share of a Field Dynamo's Pulse lost per Field Bus block between it and the core",
                        "(compact builds lose less)").defineInRange("busLossPerSegment", 0.005, 0.0, 0.5);
        BUS_MAX_LOSS = b.comment("The most a long Field Bus can lose").defineInRange("busMaxLoss", 0.5, 0.0, 1.0);
        b.pop();

        b.comment("Integrity pool and regeneration").push("integrity");
        INTEGRITY_PER_MATRIX = b.defineInRange("integrityPerMatrix", 1000.0, 1.0, 1.0e9);
        REGEN_BASE_PCT = b.comment("Peak regen (% of max per second) with no Regenerator Coil").defineInRange("regenBasePct", 0.5, 0.0, 100.0);
        REGEN_PER_COIL_PCT = b.comment("Extra peak regen per Regenerator Coil (% of max per second)").defineInRange("regenPerCoilPct", 0.75, 0.0, 100.0);
        REGEN_MAX_COILS = b.defineInRange("regenMaxCoils", 4, 0, 64);
        REGEN_FC_PER_POINT = b.defineInRange("regenFcPerPoint", 2.0, 0.0, 1000.0);
        REGEN_DELAY_TICKS = b.comment("Regen pauses this long after the last hit (damage types can override)").defineInRange("regenDelayTicks", 60, 0, 72000);
        REGEN_FLOOR = b.comment("Minimum regen shape factor so an empty pool still recovers").defineInRange("regenFloor", 0.15, 0.0, 1.0);
        b.pop();

        b.comment("Dual-feed resonance: Pulse + generator fuel (crystals or FE) together").push("resonance");
        RESONANT_INTEGRITY = b.defineInRange("resonantIntegrityMultiplier", 1.75, 1.0, 10.0);
        RESONANT_REGEN = b.defineInRange("resonantRegenMultiplier", 1.5, 0.0, 10.0);
        FUEL_ONLY_REGEN = b.comment("Regen multiplier when only crystals/FE feed a linked core").defineInRange("fuelOnlyRegenMultiplier", 0.5, 0.0, 10.0);
        RESONANCE_RAMP_TICKS = b.defineInRange("resonanceRampTicks", 60, 1, 1200);
        RESONANCE_HEAT_GAIN = b.comment("Damage heat multiplier while resonant").defineInRange("resonanceHeatGain", 1.1, 0.0, 10.0);
        b.pop();

        b.comment("Collapse, lockout and cold start").push("collapse");
        LOCKOUT_TICKS = b.defineInRange("lockoutTicks", 200, 0, 72000);
        LOCKOUT_PER_COLLAPSE_TICKS = b.defineInRange("lockoutPerRecentCollapseTicks", 100, 0, 72000);
        LOCKOUT_MAX_TICKS = b.defineInRange("lockoutMaxTicks", 1200, 0, 72000);
        FATIGUE_WINDOW_TICKS = b.defineInRange("fatigueWindowTicks", 2400, 0, 720000);
        COLD_START_TICKS = b.comment("After collapse lockout expires, ticks spent leaky while integrity ramps up; scaled by shield type spool.")
                .defineInRange("coldStartTicks", 120, 0, 72000);
        COLD_START_FRACTION = b.comment("After cold start, initial integrity as a fraction of maximum (ramped from zero during cold start).")
                .defineInRange("coldStartFraction", 0.10, 0.0, 1.0);
        SOFT_COLLAPSE = b.comment("Soft collapse. A field emptied by damage does not fall: a faint 'fizzle' field stays",
                        "(softCollapseShare of its maximum) that stops only small hits (arrows, debris); anything bigger, blasts and",
                        "beams go through it at no cost. Emptied again while fizzling, it collapses for real. It recovers at",
                        "softCollapseRecover").define("softCollapse", false);
        SOFT_COLLAPSE_SHARE = b.comment("The fizzle field's integrity, as a share of the maximum")
                .defineInRange("softCollapseShare", 0.05, 0.01, 0.5);
        SOFT_COLLAPSE_MAX_HIT = b.comment("The biggest hit (damage, after multipliers) a fizzle field still stops")
                .defineInRange("softCollapseMaxHit", 8.0, 0.0, 1.0e6);
        SOFT_COLLAPSE_RECOVER = b.comment("A fizzling field is a normal field again once regenerated to this share of its maximum")
                .defineInRange("softCollapseRecover", 0.25, 0.05, 1.0);
        LAYER_OVERFLOW_SHARE = b.comment("When a Layered Shell's outer shell breaks, this share of the damage it could not",
                        "hold goes on into the inner shell").defineInRange("layerOverflowShare", 0.25, 0.0, 1.0);
        ADAPTIVE_HARMONICS = b.comment("A hit of the same damage type as the last one, within harmonicsWindowTicks,",
                        "costs this much less (0.10 = 10 %); a different type resets it. 0 = off").defineInRange("adaptiveHarmonics", 0.10, 0.0, 0.9);
        HARMONICS_WINDOW = b.comment("Ticks within which a repeated damage type counts as the same attack")
                .defineInRange("harmonicsWindowTicks", 200, 1, 72000);
        OVERCHARGE_PER_COIL = b.comment("Each Overcharge Coil builds this share of max integrity per second above the maximum, while",
                        "the field is full and has Pulse (it costs twice the Pulse of regeneration)").defineInRange("overchargePerCoil", 0.02, 0.0, 1.0);
        OVERCHARGE_MAX = b.comment("The most overcharge, as a share of max integrity (all coils together)")
                .defineInRange("overchargeMax", 0.30, 0.0, 2.0);
        OVERCHARGE_DECAY = b.comment("Overcharge fades by this share of max integrity per second (always)")
                .defineInRange("overchargeDecay", 0.01, 0.0, 1.0);
        b.pop();

        b.comment("Coil temperature (degrees C)").push("heat");
        AMBIENT_C = b.defineInRange("ambient", 20.0, -100.0, 500.0);
        PULSE_HEAT_PER_CAPACITY = b.comment("Degrees added when one action spends a full pulse capacity; shots and Mirror reflections scale by their cost")
                .defineInRange("pulseHeatPerCapacity", 50.0, 0.0, 10000.0);
        FIN_COOLING_PER_FACE = b.comment("Cooling coefficient per EFFECTIVE Radiator Fin face").defineInRange("finCoolingPerFace", 0.15, 0.0, 100.0);
        MAX_FIN_FACES = b.comment("Most exposed fin faces that count (more faces are reported as surplus)")
                .defineInRange("maxFinFaces", 48, 0, 1024);
        FIN_FACE_FALLOFF = b.comment("Each further counted face cools this share of the one before (1 = no falloff)")
                .defineInRange("finFaceFalloff", 0.95, 0.0, 1.0);
        PASSIVE_COOLING = b.defineInRange("passiveCooling", 0.25, 0.0, 100.0);
        BAND_WARM = b.defineInRange("bandWarm", 90.0, 0.0, 10000.0);
        BAND_HOT = b.defineInRange("bandHot", 140.0, 0.0, 10000.0);
        BAND_OVERHEAT = b.defineInRange("bandOverheat", 190.0, 0.0, 10000.0);
        BAND_MELTDOWN = b.defineInRange("bandMeltdown", 240.0, 0.0, 10000.0);
        OVERHEAT_GRACE_TICKS = b.comment("Ticks in the OVERHEAT band before integrity starts to drain (MELTDOWN has no grace)")
                .defineInRange("overheatGraceTicks", 100, 0, 72000);
        OVERHEAT_DRAIN = b.comment("Redesign 1.4: past the grace period, OVERHEAT drains this % of max integrity per second. Overheating no",
                        "longer collapses the field directly: it falls when the integrity reaches zero. 0 = heat never drains")
                .defineInRange("overheatDrainPctPerSecond", 10.0, 0.0, 100.0);
        MELTDOWN_DRAIN = b.comment("Redesign 1.4: the same drain in the MELTDOWN band, which starts at once")
                .defineInRange("meltdownDrainPctPerSecond", 30.0, 0.0, 100.0);
        HOT_INTEGRITY_PENALTY = b.defineInRange("hotIntegrityPenalty", 0.2, 0.0, 1.0);
        WARM_REGEN = b.defineInRange("warmRegenMultiplier", 0.9, 0.0, 1.0);
        b.pop();

        b.comment("Damage model").push("damage");
        ANGLE_MIN = b.comment("Minimum angle-of-incidence factor").defineInRange("angleMin", 0.25, 0.0, 1.0);
        DEFAULT_K = b.comment("k in the fallback formula k * 1/2 * mass * speed^2").defineInRange("defaultK", 1.0, 0.0, 1000.0);
        DEFAULT_MIN_DAMAGE = b.defineInRange("defaultMinDamage", 1.0, 0.0, 1.0e6);
        DEFAULT_MAX_DAMAGE = b.defineInRange("defaultMaxDamage", 400.0, 0.0, 1.0e6);
        EXPLOSION_PER_RADIUS2 = b.comment("Explosive damage per radius squared").defineInRange("explosionPerRadius2", 20.0, 0.0, 1.0e6);
        PANEL_STRESS = b.comment("The shell is split into 32 panels; focused hits stress a panel and open a persistent breach",
                        "there (shots and beams go through it) until the stress fades").define("panelStress", true);
        PANEL_CAPACITY = b.comment("The damage one panel takes before it breaks, as a share of max integrity")
                .defineInRange("panelCapacity", 0.15, 0.01, 10.0);
        PANEL_DECAY = b.comment("Share of a panel's capacity its stress fades by per second")
                .defineInRange("panelStressDecay", 0.08, 0.0, 10.0);
        PANEL_RESEAL = b.comment("An open panel reseals when its stress fell to this share of its capacity")
                .defineInRange("panelReseal", 0.3, 0.0, 0.99);
        BREACH_SPREAD = b.comment("Extra stress a hit adds to a panel next to an open breach (0.5 = +50 %)")
                .defineInRange("breachSpread", 0.5, 0.0, 10.0);
        CBC_EXPLOSION_RADIUS_SCALE = b.comment("Create Big Cannons explosions report 3 x their power as radius (an HE shell: 36); a field",
                        "takes them at this share of it (1/3 = the shell's own power, 12 for HE: 2,880 raw)")
                .defineInRange("cbcExplosionRadiusScale", 1.0 / 3.0, 0.01, 1.0);
        EXPLOSION_MAX_RADIUS = b.comment("The largest blast radius a field takes damage for (20 x r^2 at the shell)")
                .defineInRange("explosionMaxRadius", 16.0, 1.0, 256.0);
        INTERCEPT_NTGL = b.comment("Let shields stop NukaTeam's Gun Lib (Create: Gunsmithing) bullets").define("interceptNtglBullets", true);
        SHIELD_STOPS_CLASSES = b.comment("Weapon entities of other mods that are not Projectiles (so they used to fly through shields), by exact",
                        "Java class name; subclasses are not included. Shields stop them like Scorched Guns bullets. Add your own; empty = none")
                .defineListAllowEmpty("shieldStopsClasses", com.en001.bulwark.field.ShieldStops.DEFAULTS, () -> "", o -> o instanceof String);
        SHELLS_DETONATE_AT_FIELDS = b.comment("Create Big Cannons shells (and those of its add-ons) detonate where they meet a field instead of",
                        "bouncing off; solid shot and autocannon rounds stop there. What is inside is not hurt; the field takes the blast")
                .define("shellsDetonateAtFields", true);
        CANNON_BLASTS_DROP_NOTHING = b.comment("Blocks broken by an explosion of Create Big Cannons or one of its add-ons (and of",
                        "Create: Energy Cannons) drop no items and no experience, wherever it happens, and their loot is never worked",
                        "out, so big shells stall the game less. Chests and loaded cannon parts still give back what they hold.",
                        "false = they drop as usual")
                .define("cannonExplosionsDropNoItems", true);
        b.comment("Projectiles a field blocks. Separate from the Repulsion slider, which only pushes entities").push("projectiles");
        PROJECTILE_BOUNCE_STRENGTH = b.comment("Speed kept by an ordinary projectile (arrow, trident...) that bounces off a field, as a share of",
                        "its speed (0 = it is stopped and removed at the shield, never left resting on it)")
                .defineInRange("bounceStrength", 0.35, 0.0, 1.0);
        SHELL_BOUNCE_CHANCE = b.comment("Chance that a cannon shell or missile bounces off instead of detonating (or stopping) at the shield.",
                        "One roll per shot and tick. 0 = always detonates")
                .defineInRange("shellBounceChance", 0.0, 0.0, 1.0);
        PROJECTILE_MAX_BOUNCES = b.comment("Most soft bounces of one projectile; after that it detonates, stops or is removed")
                .defineInRange("maxBounces", 3, 0, 64);
        b.pop();
        b.comment("Mirror Shell spends Pulse. Curve B scales with projectile damage and doubles for each reflection of the same shot.",
                "A reference HE hit (250 damage) costs 15% of pulse capacity; an AP hit (562 damage) costs about 34%.",
                "Without enough Pulse or past maxReflections, the shot detonates or stops at the shield.").push("mirror");
        MIRROR_BASE_PULSE_FRACTION = b.defineInRange("basePulseFraction", 0.15, 0.0, 1.0);
        MIRROR_REF_DAMAGE = b.defineInRange("refDamage", 250.0, 1.0, 1.0e6);
        MIRROR_GROWTH = b.defineInRange("growth", 2.0, 1.0, 10.0);
        MIRROR_MAX_REFLECTIONS = b.comment("Most times one shot can be thrown back (a projectile profile's max_reflections can lower it)")
                .defineInRange("maxReflections", 3, 0, 16);
        MIRROR_MIN_PULSE_FRACTION = b.defineInRange("minPulseFraction", 0.001875, 0.0, 1.0);
        MIRROR_MAX_PER_TICK = b.comment("Most reflections one field makes per tick (the rest fail closed)")
                .defineInRange("maxPerTick", 8, 0, 256);
        b.pop();
        OUTWARD_SHOT_PULSE_FRACTION = b.comment("Every projectile (each missile of a rack on its own) fired from inside pays Pulse",
                        "by its own damage: this fraction of the Pulse capacity for a shot of the reference damage (mirror.refDamage, 250 =",
                        "an HE shell), in proportion to its damage (profile data, or the size/speed estimate for an unknown mod). A shot",
                        "that cannot be paid does not leave: it detonates or stops inside the shell. 0 = shots are free")
                .defineInRange("outwardShotBaseFraction", 0.05, 0.0, 1.0);
        OUTWARD_SHOT_MIN_FRACTION = b.comment("The cheapest a shot leaving the field can be, as a share of the Pulse capacity")
                .defineInRange("outwardShotMinFraction", 0.001, 0.0, 1.0);
        INTERCEPT_CEC_LASER = b.comment("Let shields stop the Create: Energy Cannons laser (it no longer burns or hurts anything behind the field)")
                .define("interceptEnergyCannonsLaser", true);
        INTERCEPT_OPTICAL_BEAMS = b.comment("Create Optical light beams coming from outside end at a raised field, unless its passage rules",
                        "let shots in (beams from inside go out)")
                .define("interceptOpticalBeams", true);
        CEC_LASER_DAMAGE = b.comment("Energy damage the Energy Cannons laser does to a Bulwark field per tick of firing (20 ticks a second)")
                .defineInRange("energyCannonsLaserDamagePerTick", 25.0, 0.0, 1.0e6);
        CEC_LASER_HEAT = b.comment("Coil heat of the laser, as a multiple of the energy damage type's heat (0.25 with 25 damage a tick",
                        "heats about as fast as in earlier versions)").defineInRange("energyCannonsLaserHeatScale", 0.25, 0.0, 10.0);
        CEC_LASER_PANEL = b.comment("Panel stress of the laser (breaches), as a multiple of the energy damage type's. At 0.2 a",
                        "single laser drains a large field before it can open a breach; a small field breaches when it is nearly spent")
                .defineInRange("energyCannonsLaserPanelScale", 0.2, 0.0, 10.0);
        INTERCEPT_MOWZIE_BEAM = b.comment("Let shields stop Mowzie's Mobs solar beam (Umvuthi, Sol Visage): nothing behind the field is hurt.",
                "The beam is still drawn through the field on screen")
                .define("interceptMowzieSolarBeam", true);
        MOWZIE_BEAM_DAMAGE = b.comment("Thermal damage the solar beam does to a Bulwark field per tick (20 ticks a second)")
                .defineInRange("mowzieSolarBeamDamagePerTick", 4.0, 0.0, 1.0e6);
        INTERCEPT_MOWZIE_SUNSTRIKE = b.comment("A field with a top is a roof for Mowzie's Mobs sunstrikes: a strike that would land inside it fizzles",
                "and the field takes the hit once (open-topped types and an open top side let it through)")
                .define("interceptMowzieSunstrike", true);
        MOWZIE_SUNSTRIKE_DAMAGE = b.comment("Thermal damage one sunstrike does to the Bulwark field that stops it")
                .defineInRange("mowzieSunstrikeDamage", 40.0, 0.0, 1.0e6);
        b.pop();

        b.comment("Create Radar Threat Relay").push("threatRelay");
        THREAT_RANGE = b.comment("Hostile contacts within this many blocks raise the field").defineInRange("range", 128.0, 1.0, 10000.0);
        THREAT_QUIET_TICKS = b.comment("With no hostile for this long, a relay puts the field on standby").defineInRange("quietTicks", 600, 0, 72000);
        b.pop();

        b.comment("Diagnostic traces in the log; only for collecting a bug report").push("debug");
        DEBUG_MIRROR_TRACE = b.comment("Log Mirror impact decisions and confirmed projectile movement").define("mirrorTrace", false);
        DEBUG_FIELD_STATE_TRACE = b.comment("Log field state transitions with activation, FE, integrity, heat, and lockout context")
                .define("fieldStateTrace", false);
        b.pop();

        b.comment("Create Riftborne jumps").push("riftborne");
        RIFT_SHOCK_C = b.comment("Coil temperature added by a rift jump").defineInRange("riftShock", 30.0, 0.0, 1000.0);
        RIFT_TRANSIT_TICKS = b.comment("The field is down this long during a jump").defineInRange("transitTicks", 40, 0, 1200);
        b.pop();

        b.comment("FE pays maintenance and generator burn; Pulse (FC) pays actions").push("energy");
        ENERGY_RULE = b.comment("On: every field pays its FE upkeep each tick from its generator's store. Off: fields hold without FE",
                "(furnace fuel is then not burned either); Pulse action costs remain. For creative or test worlds.")
                .define("requireFe", true);
        ENERGY_FE_BASE = b.comment("FE per tick for a 64 square block shell at power x1 (a radius-8 dome is about 402 square blocks)")
                .defineInRange("fePerTickBase", 20.0, 0.0, 1.0e6);
        ENERGY_AREA_EXPONENT = b.comment("Upkeep grows with (area / 64) to this power: above 1, big shields cost more than their size")
                .defineInRange("areaExponent", 1.25, 0.5, 3.0);
        POWER_RAMP_TICKS = b.comment("Ticks the field needs to raise its running power by x1 (an overdrive from x1 to x3 takes",
                        "twice this). Lowering the power is immediate. 0 = no ramp.")
                .defineInRange("powerRampTicks", 60, 0, 1200);
        ENERGY_POWER_EXPONENT = b.comment("Upkeep grows with the power level to this power: 2 = power x2 costs x4")
                .defineInRange("powerExponent", 2.0, 0.5, 4.0);
        ENERGY_MAX_INPUT = b.comment("Unused by the six generator classes: their body intake is part of the class and Field Energy",
                        "Ports add their own rate. Kept so older config files load unchanged")
                .defineInRange("maxInputPerTick", 100000, 0, Integer.MAX_VALUE);
        COLD_START_NEEDS_POWER = b.comment("After a lockout, a field only starts its cold start when its FE intake covers its upkeep and",
                        "generator burn, or its store holds enough for the whole cold start. Otherwise it waits in lockout (\"awaiting power\")",
                        "instead of starting, collapsing \"unpowered\" and locking out again every few seconds")
                .define("coldStartNeedsPower", true);
        ENERGY_BUFFER_SECONDS = b.comment("Maximum FE reserve as seconds of calculated field maintenance. Energy Ports add transfer rate, not storage.")
                .defineInRange("bufferSeconds", 30.0, 1.0, 600.0);
        ENERGY_STANDBY_FRACTION = b.comment("Fraction of normal field maintenance charged while the field is in standby")
                .defineInRange("standbyFraction", 0.05, 0.0, 1.0);
        ENERGY_STARTUP_SECONDS = b.comment("Maintenance-equivalent FE charged once when reactivating from standby")
                .defineInRange("startupSeconds", 10.0, 0.0, 600.0);
        ENERGY_PORT_MAX_RATE = b.comment("The highest intake a Field Energy Port can be set to, in FE per tick (the generator body takes",
                        "its class's own intake; every port adds its rate on top and takes no module slot)")
                .defineInRange("portMaxRatePerTick", 100000000, 1000, Integer.MAX_VALUE);
        ENERGY_STARVE_DRAIN = b.comment("Without its full upkeep a field loses this % of max integrity per second (scaled by the unpaid share).",
                        "Values below 1 are raised to 1: a field without power always falls")
                .defineInRange("starveDrainPctPerSecond", 10.0, 0.0, 100.0);
        ENERGY_STARVE_GRACE_TICKS = b.comment("Number of short FE ticks before integrity drains. Repairs pause immediately.",
                        "Grace recharges when the store holds enough FE for the configured number of upkeep and burn ticks.")
                .defineInRange("starveGraceTicks", 20, 0, 1200);
        ENERGY_UPKEEP_SCALE = b.comment("Multiplies every generator's FE upkeep. 1 = the balance in docs/maintainer/energy-model.md")
                .defineInRange("upkeepScale", 1.0, 0.0, 100.0);
        ENERGY_LINKED_UPKEEP_SCALE = b.comment("Upkeep multiplier of the pre-0.10 area formula. The six generator classes do not use it (their",
                        "upkeep follows upkeepScale); kept so older config files load unchanged")
                .defineInRange("linkedUpkeepScale", 0.75, 0.0, 4.0);
        STRENGTH_REF_MATRICES = b.comment("The upkeep also follows the field's strength. A field with this many Integrity",
                        "Matrices pays the area-based upkeep as it is; fewer pay less, more pay more (see strengthExponent / strengthMin).").defineInRange("strengthRefMatrices", 8.0, 1.0, 1024.0);
        STRENGTH_EXPONENT = b.comment("Upkeep x (matrices / strengthRefMatrices)^this (1 = in proportion to the matrices)")
                .defineInRange("strengthExponent", 1.0, 0.0, 4.0);
        STRENGTH_MIN = b.comment("The smallest strength factor (a field with 0-2 matrices still pays this share)")
                .defineInRange("strengthMin", 0.25, 0.0, 1.0);
        FUEL_FE_PER_BURN_TICK = b.comment("A generator burns furnace fuel from its fuel slot into its FE store: this much FE per burn tick",
                        "(coal = 1600 burn ticks). Fuel burns only while the store has room. 0 = fuel does nothing")
                .defineInRange("fuelFePerBurnTick", 30, 0, 10000);
        FUEL_BURN_TICKS_PER_TICK = b.comment("The most burn ticks a generator uses per game tick (its fuel power cap is this x fuelFePerBurnTick)")
                .defineInRange("fuelBurnTicksPerTick", 8, 1, 1000);
        BROWNOUT_DEFAULT = b.comment("What a field gives up when its FE intake cannot hold its draw, until its owner picks one:",
                        "weaken = lower the running power (down to x0.5), shrink = lower the size (down to x0.5; ships and the Hull Skin weaken),",
                        "sectors = drop sides (ventral, aft, dorsal, port, starboard; never fore), hold = full strength until the FE store is",
                        "empty, then it starves and collapses (the rule before 0.8)")
                .define("defaultBrownout", "weaken", o -> o instanceof String str
                        && com.en001.bulwark.core.EnergyBudget.Brownout.parse(str, null) != null);
        BROWNOUT_TARGET_FILL = b.comment("The share of its FE store a governed field steers toward (the rest covers short dips)")
                .defineInRange("brownoutTargetFill", 0.5, 0.0, 1.0);
        BROWNOUT_GAIN = b.comment("How hard the governor steers: the field may draw intake x (1 + gain x (fill - target))")
                .defineInRange("brownoutGain", 1.0, 0.0, 10.0);
        PULSE_RESERVE_SHARE = b.comment("With the Pulse priority 'regeneration', actions leave this share of the Pulse store",
                        "to regeneration; with 'defense', regeneration leaves it to shots, reflections and pushes")
                .defineInRange("pulseReserveShare", 0.3, 0.0, 1.0);
        ENERGY_ALERT_SECONDS = b.comment("Warn the owner and nearby players when the FE store will be empty within this many seconds",
                        "(also when the brownout starts holding the field back). 0 = no warnings")
                .defineInRange("alertSeconds", 15.0, 0.0, 600.0);
        b.pop();

        b.comment("Field sectors: six sides, each with its own share of the integrity pool").push("sectors");
        SECTOR_MODE = b.comment("Split every field into 6 sectors (fore, aft, port, starboard, dorsal, ventral). A sector that runs out",
                "opens on its side while the others hold; the field collapses when all six are down. Off = one shared pool (as before)")
                .define("sectorMode", false);
        SECTOR_SPILL = b.comment("Share of the damage beyond a broken sector that spills to its 4 neighbours (the rest goes through)")
                .defineInRange("spill", 0.5, 0.0, 1.0);
        SECTOR_BALANCE = b.comment("How fast integrity flows from full sectors to drained ones (fraction of the gap per second)")
                .defineInRange("balancePerSecond", 0.2, 0.0, 5.0);
        SECTOR_REOPEN = b.comment("A broken sector closes again once regeneration refills it to this fraction of its share")
                .defineInRange("reopenAt", 0.25, 0.01, 1.0);
        THREAT_FOCUS_SHARE = b.comment("With a Threat Relay, the sector facing the nearest hostile gets at least this share of regeneration")
                .defineInRange("threatFocusShare", 0.5, 0.0, 1.0);
        b.pop();

        b.comment("Caps").push("caps");
        MAX_MODULES = b.defineInRange("maxModulesPerCore", 24, 1, 4096);
        ACCESS_OP_BYPASS = b.comment("Operators may edit any field (and manage its trust list)")
                .define("accessOperatorBypass", true);
        ACCESS_CREATIVE_BYPASS = b.comment("Players in creative may edit any field").define("accessCreativeBypass", true);
        ACCESS_GUARD_PLACEMENT = b.comment("Players who may not edit a field cannot attach machines or Field Buses to its generator or bus")
                .define("accessGuardPlacement", true);
        ACCESS_COMPUTER_APPROVAL = b.comment("A ComputerCraft computer controls a field only after its owner, or a player they trust, approves it.",
                "Off = any computer connected to a field controls it").define("accessComputerApproval", true);
        HULL_SKIN_GLUED = b.comment("On ships the Hull Skin follows and merges the exposed outer block faces.",
                        "Off = a rounded box fitted around the ship").define("hullSkinGlued", true);
        HULL_SKIN_RENDER_OFFSET = b.comment("Visual-only gap between the block surface and the Hull Skin, in blocks. Collision stays on the exact",
                        "outer block faces. This does not scale with Size. Old default 0.01 uses the new 0.004 gap.")
                .defineInRange("hullSkinRenderOffset", DEFAULT_HULL_SKIN_GAP, 0.0, 0.1);
        HULL_SKIN_PARTIAL_BLOCKS = b.comment("Fit the drawn Hull Skin to slab and stair profiles (more work to build the mesh).",
                        "Collision is unchanged. The usual block mesh is used if the detailed mesh exceeds its budget.")
                .define("hullSkinPartialBlocks", false);
        HULL_SKIN_SEAL_OPENINGS = b.comment("Drawn Hull Skin only: bridge openings up to 2 x this many blocks wide (doors, windows, hatches),",
                        "so the rooms behind them count as inside the ship and their walls are not coated. 0 = coat every surface",
                        "the outside air reaches. Collision is unchanged: it stays on the exact outer block faces")
                .defineInRange("hullSkinSealOpenings", 1, 0, 2);
        HULL_SKIN_SKIP_APPENDAGES = b.comment("The Hull Skin wraps the hull, not its thin parts. A block is wrapped when it lies in a solid",
                        "2 x 2 square of the ship; antennas, masts, cannon barrels and lone blocks (a wheel mount) stick out.",
                        "The generator is always wrapped. Off = wrap every block")
                .define("hullSkinSkipAppendages", true);
        HULL_SKIN_MAX_TRIANGLES = b.comment("Most triangles of the drawn skin. The server sends at most 8192 to the players (HullMeshPayload),",
                        "so this cannot go higher")
                .defineInRange("hullSkinMaxTriangles", 8000, 1000, 8192);
        HULL_SKIN_MAX_COLLISION_TRIANGLES = b.comment("Most triangles of the collision skin. Every entity and projectile near the ship is tested",
                        "against the ones near it (caps.collisionIndex; without the index, against all of them). Past it a coarser 2x2x2 skin is used (up to 1 block of clearance)")
                .defineInRange("hullSkinMaxCollisionTriangles", 4000, 200, 8192);

        MAX_FIELDS_PER_OWNER = b.comment("Most Bulwark fields (generators with modules) one player may own across the server.",
                        "A field over the limit stays down and its modules stay unclaimed. 0 = no limit")
                .defineInRange("maxFieldsPerOwner", 0, 0, 4096);
        MAX_BUS = b.defineInRange("maxBusBlocksPerCore", 128, 1, 65536);
        b.pop();

        b.comment("Field Reactor (0.12). The numbers behind it: tools/reactor_model.py").push("reactor");
        REACTOR_OUTPUT_SCALE = b.comment("Multiplies every reactor's output; fuel lasts as long as before")
                .defineInRange("outputScale", 1.0, 0.01, 20.0);
        REACTOR_FUEL_SCALE = b.comment("Multiplies the energy of every fuel item").defineInRange("fuelScale", 1.0, 0.01, 100.0);
        REACTOR_HEAT_SCALE = b.comment("Multiplies the heat every fuel makes").defineInRange("heatScale", 1.0, 0.0, 10.0);
        REACTOR_MAX_FINS = b.comment("Radiator Fins on the shell that cool one reactor").defineInRange("maxFins", 16, 0, 60);
        REACTOR_CIRCULATOR_STRESS = b.comment("Stress of a Reactor Circulator, SU per RPM")
                .defineInRange("circulatorStressPerRpm", 4.0, 0.0, 1024.0);
        b.pop();


        com.en001.bulwark.core.PassageConfig.define(b);
        com.en001.bulwark.visibility.VisibilityConfig.define(b);
        com.en001.bulwark.content.anchor.AnchorConfig.define(b);
        com.en001.bulwark.content.personal.PersonalConfig.define(b);

        SPEC = b.build();
    }

    public static double hullSkinRenderOffset() {
        double value = get(HULL_SKIN_RENDER_OFFSET);
        return value == 0.01 ? DEFAULT_HULL_SKIN_GAP : value;
    }

    private BulwarkConfig() {
    }

    public static double get(ModConfigSpec.DoubleValue v) {
        try {
            return v.getAsDouble();
        } catch (IllegalStateException e) {
            return v.getDefault();
        }
    }

    public static int get(ModConfigSpec.IntValue v) {
        try {
            return v.getAsInt();
        } catch (IllegalStateException e) {
            return v.getDefault();
        }
    }

    public static String get(ModConfigSpec.ConfigValue<String> v) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return v.getDefault();
        }
    }

    public static boolean get(ModConfigSpec.BooleanValue v) {
        try {
            return v.getAsBoolean();
        } catch (IllegalStateException e) {
            return v.getDefault();
        }
    }
}
