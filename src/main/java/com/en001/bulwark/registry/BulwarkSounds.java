package com.en001.bulwark.registry;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.shape.PerkAbility;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class BulwarkSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Bulwark.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_ACTIVATE = reg("field.activate");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_DEACTIVATE = reg("field.deactivate");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_HIT_HEAVY = reg("field.hit_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_OVERFLOW = reg("field.overflow");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_COLLAPSE = reg("field.collapse");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_ONLINE = reg("field.online");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_LAYER_LOST = reg("field.layer_lost");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_REFLECT = reg("field.reflect");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_HUM = reg("field.hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> LENS_CLICK = reg("module.lens_click");

    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_IMPACT_LIGHT = reg("field.impact_light");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_IMPACT_KINETIC = reg("field.impact_kinetic");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_IMPACT_PIERCING = reg("field.impact_piercing");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_IMPACT_THERMAL = reg("field.impact_thermal");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_IMPACT_ENERGY = reg("field.impact_energy");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_IMPACT_SHRAPNEL = reg("field.impact_shrapnel");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_IMPACT_EXPLOSIVE = reg("field.impact_explosive");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_IMPACT_HEAVY = reg("field.impact_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_BOOM_FAR = regFixed("field.boom_far", 96f);
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_CRACKLE_NEAR = reg("field.crackle_near");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_RECHARGE_START = reg("field.recharge_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_RECHARGE_FULL = reg("field.recharge_full");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_OVERHEAT = reg("field.overheat");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_CRITICAL = reg("field.critical");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_TYPE_CHANGE = reg("field.type_change");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_LEAK = reg("field.leak");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_RAIN = reg("field.rain");

    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_LOW_ENERGY = reg("field.low_energy");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_REDISTRIBUTE = reg("field.redistribute");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_REPEL = reg("field.repel");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_BODY_DOME = reg("field.body_dome");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_BODY_BUBBLE = reg("field.body_bubble");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_BODY_HULL = reg("field.body_hull");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_HUM_BUBBLE = reg("field.hum_bubble");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_HUM_HULL = reg("field.hum_hull");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_HUM_STRAINED = reg("field.hum_strained");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_HUM_CRITICAL = reg("field.hum_critical");

    private static final Map<PerkAbility, DeferredHolder<SoundEvent, SoundEvent>> PERKS = new EnumMap<>(Map.ofEntries(
            Map.entry(PerkAbility.REBOUND, FIELD_REFLECT),
            Map.entry(PerkAbility.HIT_CAP, reg("perk.hit_cap")),
            Map.entry(PerkAbility.DEEP_SKIRT, reg("perk.deep_skirt")),
            Map.entry(PerkAbility.SENTRY, reg("perk.sentry")),
            Map.entry(PerkAbility.HEARTH, reg("perk.hearth")),
            Map.entry(PerkAbility.SECOND_DAWN, reg("perk.second_dawn")),
            Map.entry(PerkAbility.COOL_HITS, reg("perk.cool_hits")),
            Map.entry(PerkAbility.ELASTIC, reg("perk.elastic")),
            Map.entry(PerkAbility.MEMORY, reg("perk.memory")),
            Map.entry(PerkAbility.FEATHER, reg("perk.feather")),
            Map.entry(PerkAbility.CHAIN_BLAST, reg("perk.chain_blast")),
            Map.entry(PerkAbility.RAM_ENERGY, reg("perk.ram_energy")),
            Map.entry(PerkAbility.SLIPSTREAM, reg("perk.slipstream")),
            Map.entry(PerkAbility.DOCK, reg("perk.dock")),
            Map.entry(PerkAbility.SILENT, reg("perk.silent"))));
    public static final DeferredHolder<SoundEvent, SoundEvent> PERK_SILENT_END = reg("perk.silent_end");

    public static final DeferredHolder<SoundEvent, SoundEvent> EMERGENCY_CELL_IN = reg("emergency.cell_in");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMERGENCY_CELL_OUT = reg("emergency.cell_out");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMERGENCY_CELL_CHARGED = reg("emergency.cell_charged");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMERGENCY_DISCHARGE = reg("emergency.discharge");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMERGENCY_LINK_RECEIVE = reg("emergency.link_receive");

    public static final DeferredHolder<SoundEvent, SoundEvent> MOORING_JOIN = reg("mooring.join");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOORING_RELEASE = reg("mooring.release");

    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_STARTUP = reg("machine.startup");
    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_SHUTDOWN = reg("machine.shutdown");
    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_LOOP = reg("machine.loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_LOOP_HEAVY = reg("machine.loop_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_VENT = reg("machine.vent");
    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_SCRAM = regFixed("machine.scram", 40f);
    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_LINK_LOST = reg("machine.link_lost");
    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_LINK_FOUND = reg("machine.link_found");
    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_STRAIN = reg("machine.strain");
    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_LATCH = reg("machine.latch");

    public static final List<DeferredHolder<SoundEvent, SoundEvent>> STYLE_VARIANTS = Stream.of(
            "field.impact_light_glass", "field.impact_kinetic_glass", "field.impact_shrapnel_glass", "field.rain_glass",
            "field.impact_light_metal", "field.impact_kinetic_metal", "field.impact_shrapnel_metal", "field.impact_explosive_metal",
            "field.impact_light_storm", "field.impact_kinetic_storm", "field.impact_energy_storm", "field.rain_storm",
            "field.impact_light_soft", "field.impact_kinetic_soft", "field.impact_light_hex", "field.impact_kinetic_hex",
            "field.impact_light_ghost").map(BulwarkSounds::reg).toList();

    private BulwarkSounds() {
    }

    public static SoundEvent perk(PerkAbility ability) {
        DeferredHolder<SoundEvent, SoundEvent> h = PERKS.get(ability);
        return h == null ? null : h.get();
    }

    private static DeferredHolder<SoundEvent, SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, name)));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> regFixed(String name, float range) {
        return SOUNDS.register(name, () -> SoundEvent.createFixedRangeEvent(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, name), range));
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
