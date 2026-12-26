package com.en001.bulwark.client.block;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.registry.ArchitectRegistry;
import com.en001.bulwark.registry.BulwarkRegistry;
import com.en001.bulwark.registry.ShapeRegistry;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public final class BlockVisualsClient {
    public static final PartialModel FLYWHEEL_RING = partial("flywheel_capacitor_ring");
    public static final PartialModel RELAY_DISH = partial("threat_relay_dish");
    public static final PartialModel PROJECTOR_LENS = partial("pattern_projector_lens");
    public static final PartialModel TABLE_HOLO = partial("field_architect_table_holo");
    public static final PartialModel MODULATOR_DIAL = partial("frequency_modulator_dial");
    public static final PartialModel RADIATOR_LOUVRE = partial("radiator_fins_louvre");
    public static final PartialModel RADIATOR_COIL_HOT = partial("radiator_fins_coil_hot");
    public static final PartialModel MODULATOR_SCREEN = partial("frequency_modulator_screen");
    public static final PartialModel MODULATOR_NEEDLE = partial("frequency_modulator_needle");

    public static final PartialModel RACK_CELL = partial("emergency_rack_cell"), RACK_CHARGE = partial("emergency_rack_charge");
    public static final PartialModel MOORING_HEAD = partial("mooring_coupler_head"), MOORING_GLOW = partial("mooring_coupler_glow");
    public static final PartialModel WARD_GLOW = partial("ward_plate_glow"), WARD_FILL = partial("ward_plate_fill");
    public static final PartialModel WARD_LEAD = partial("ward_plate_lead"), WARD_LEAD_SIDE = partial("ward_plate_lead_side");
    public static final PartialModel METER_HAND = partial("service_meter_needle"), METER_FLAG = partial("service_meter_flag"), METER_LAMP = partial("service_meter_lamp");

    static {
        for (com.en001.bulwark.core.GeneratorClass cls : com.en001.bulwark.core.GeneratorClass.values()) {
            String id = cls.blockId();
            boolean ring = cls == com.en001.bulwark.core.GeneratorClass.BIG || cls == com.en001.bulwark.core.GeneratorClass.LARGE
                    || cls == com.en001.bulwark.core.GeneratorClass.GIGANTIC;
            GeneratorRenderer.GeneratorParts.put(cls, partial(id + "_core"), ring ? partial(id + "_ring") : null, partial(id + "_lit"));
        }
    }

    public static final PartialModel ANCHOR_BEACON = partial("field_anchor_beacon");

    private BlockVisualsClient() {
    }

    static PartialModel partial(String name) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "block/" + name));
    }

    public static void init(IEventBus modBus) {
        MachineLights.init();
        modBus.addListener(BlockVisualsClient::registerRenderers);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener(new MatrixShape.Listener()));
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(BulwarkRegistry.MODULE_BE.get(), ctx -> new ModuleRenderer());
        e.registerBlockEntityRenderer(BulwarkRegistry.THREAT_RELAY_BE.get(), ctx -> new RelayDishRenderer());
        e.registerBlockEntityRenderer(BulwarkRegistry.PATTERN_PROJECTOR_BE.get(), ctx -> new ProjectorLensRenderer());
        e.registerBlockEntityRenderer(ShapeRegistry.SHAPE_LENS_BE.get(), ctx -> new LensGlyphRenderer());
        e.registerBlockEntityRenderer(ArchitectRegistry.ARCHITECT_TABLE_BE.get(), ctx -> new HologramRenderer());
        e.registerBlockEntityRenderer(BulwarkRegistry.FREQUENCY_MODULATOR_BE.get(), ctx -> new ModulatorDialRenderer());
        e.registerBlockEntityRenderer(com.en001.bulwark.registry.EnergyRegistry.EMERGENCY_RACK_BE.get(), EmergencyRackRenderer::new);
        e.registerBlockEntityRenderer(com.en001.bulwark.registry.EnergyRegistry.MOORING_COUPLER_BE.get(), MooringCouplerRenderer::new);
        e.registerBlockEntityRenderer(com.en001.bulwark.registry.EnergyRegistry.WARD_PLATE_BE.get(), WardPlateRenderer::new);
        e.registerBlockEntityRenderer(com.en001.bulwark.registry.EnergyRegistry.ENERGY_PORT_BE.get(), MachineLights.Port::new);
        e.registerBlockEntityRenderer(com.en001.bulwark.registry.ServiceRegistry.SERVICE_METER_BE.get(), ServiceMeterRenderer::new);
        e.registerBlockEntityRenderer(ArchitectRegistry.FIELD_ANALYZER_BE.get(), ctx -> new AnalyzerNixieRenderer());
        e.registerBlockEntityRenderer(com.en001.bulwark.registry.GeneratorRegistry.GENERATOR_BE.get(), GeneratorRenderer::new);
        e.registerBlockEntityRenderer(com.en001.bulwark.registry.AnchorRegistry.FIELD_ANCHOR_BE.get(), FieldAnchorRenderer::new);
        ReactorRenderers.register(e);
    }
}
