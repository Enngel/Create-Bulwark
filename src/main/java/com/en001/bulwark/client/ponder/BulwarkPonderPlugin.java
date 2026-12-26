package com.en001.bulwark.client.ponder;

import com.en001.bulwark.Bulwark;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

public final class BulwarkPonderPlugin implements PonderPlugin {
    public static final ResourceLocation TAG = id("shields");

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, path);
    }

    @Override
    public String getModId() {
        return Bulwark.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(id("field_bus"), id("integrity_matrix"), id("regenerator_coil"))
                .addStoryBoard("assembly", BulwarkScenes::assembly, TAG);
        helper.forComponents(id("field_dynamo")).addStoryBoard("field_dynamo", BulwarkScenes::fieldDynamo, TAG);
        helper.forComponents(id("small_shield_generator")).addStoryBoard("small_shield_generator", BulwarkScenes::smallShieldGenerator, TAG);
        helper.forComponents(id("medium_shield_generator")).addStoryBoard("medium_shield_generator", BulwarkScenes::mediumShieldGenerator, TAG);
        helper.forComponents(id("big_shield_generator")).addStoryBoard("big_shield_generator", BulwarkScenes::bigShieldGenerator, TAG);
        helper.forComponents(id("large_shield_generator")).addStoryBoard("large_shield_generator", BulwarkScenes::largeShieldGenerator, TAG);
        helper.forComponents(id("gigantic_shield_generator")).addStoryBoard("gigantic_shield_generator", BulwarkScenes::giganticShieldGenerator, TAG);
        helper.forComponents(id("hull_shield_generator")).addStoryBoard("hull_shield_generator", BulwarkScenes::hullShieldGenerator, TAG);
        helper.forComponents(id("shape_lens")).addStoryBoard("shape_lens", BulwarkScenes::shapeLens, TAG);
        helper.forComponents(id("field_architect_table")).addStoryBoard("architect_table", BulwarkScenes::architectTable, TAG);
        helper.forComponents(id("field_impact_sensor")).addStoryBoard("impact_sensor", BulwarkScenes::impactSensor, TAG);
        helper.forComponents(id("field_link")).addStoryBoard("field_link", BulwarkScenes::fieldLink, TAG);
        helper.forComponents(id("signal_interface")).addStoryBoard("signal_interface", BulwarkScenes::signalInterface, TAG);
        helper.forComponents(id("threat_relay")).addStoryBoard("threat_relay", BulwarkScenes::threatRelay, TAG);
        helper.forComponents(id("emergency_rack"), id("emergency_cell"), id("spent_emergency_cell"))
                .addStoryBoard("emergency_rack", BulwarkScenes::emergencyRack, TAG);
        helper.forComponents(id("mooring_coupler")).addStoryBoard("mooring_coupler", BulwarkScenes::mooringCoupler, TAG);
        helper.forComponents(id("ward_plate")).addStoryBoard("ward_plate", BulwarkScenes::wardPlate, TAG);
        helper.forComponents(id("service_meter")).addStoryBoard("service_meter", BulwarkScenes::serviceMeter, TAG);
        helper.forComponents(id("field_energy_port")).addStoryBoard("energy_port", BulwarkScenes::energyPort, TAG);
        helper.forComponents(id("lightning_collector")).addStoryBoard("lightning_collector", BulwarkScenes::lightningCollector, TAG);
        helper.forComponents(id("overcharge_coil")).addStoryBoard("overcharge_coil", BulwarkScenes::overchargeCoil, TAG);
        helper.forComponents(id("sector_distributor")).addStoryBoard("sector_distributor", BulwarkScenes::sectorDistributor, TAG);
        helper.forComponents(id("field_analyzer")).addStoryBoard("field_analyzer", BulwarkScenes::fieldAnalyzer, TAG);
        helper.forComponents(id("flywheel_capacitor"), id("radiator_fins"), id("pattern_projector"), id("frequency_modulator"))
                .addStoryBoard("modules", BulwarkScenes::modules, TAG);
        helper.forComponents(id("field_anchor")).addStoryBoard("field_anchor", BulwarkScenes::fieldAnchor, TAG);
        helper.forComponents(id("field_reactor_console"), id("reactor_casing"), id("reactor_fuel_channel"), id("reactor_rod_drive"),
                id("reactor_fuel_injector"), id("reactor_circulator"), id("reactor_field_coupling"), id("ember_briquette"), id("clad_fuel_rod"),
                id("resonant_fuel_rod")).addStoryBoard("field_reactor", BulwarkScenes::fieldReactor, TAG);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.registerTag(TAG).addToIndex().item(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id("integrity_matrix")))
                .title("Bulwark Shields").description("Modules that turn a Shield Generator into a Bulwark shield")
                .register();
        helper.addToTag(TAG).add(id("field_bus")).add(id("field_dynamo")).add(id("integrity_matrix")).add(id("regenerator_coil"))
                .add(id("radiator_fins")).add(id("flywheel_capacitor")).add(id("signal_interface")).add(id("threat_relay"))
                .add(id("frequency_modulator")).add(id("pattern_projector")).add(id("shape_lens")).add(id("field_architect_table"))
                .add(id("field_impact_sensor")).add(id("emergency_rack")).add(id("mooring_coupler")).add(id("ward_plate")).add(id("service_meter")).add(id("field_link")).add(id("small_shield_generator"))
                .add(id("medium_shield_generator")).add(id("big_shield_generator")).add(id("large_shield_generator"))
                .add(id("gigantic_shield_generator")).add(id("hull_shield_generator")).add(id("field_anchor")).add(id("field_reactor_console"));
    }
}
