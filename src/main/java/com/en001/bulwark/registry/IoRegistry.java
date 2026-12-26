package com.en001.bulwark.registry;

import com.en001.bulwark.content.link.FieldLinkBlock;
import com.en001.bulwark.content.module.SignalInterfaceBlockEntity;
import com.tterrag.registrate.builders.BlockEntityBuilder;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.en001.bulwark.content.link.FieldLinkBlockEntity;
import com.en001.bulwark.core.io.FieldLinks;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.entry.RegistryEntry;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.en001.bulwark.content.display.FieldReportSources;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import static com.en001.bulwark.registry.BulwarkRegistry.REGISTRATE;

public final class IoRegistry {
    public static final BlockEntry<FieldLinkBlock> FIELD_LINK = REGISTRATE.block("field_link", FieldLinkBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_BROWN).strength(2.5f, 6.0f).sound(SoundType.METAL).noOcclusion()
                    .lightLevel(s -> s.getValue(FieldLinkBlock.LIT) ? 4 : 0))
            .item().build()
            .register();

    public static final BlockEntityEntry<FieldLinkBlockEntity> FIELD_LINK_BE = REGISTRATE
            .blockEntity("field_link", FieldLinkBlockEntity::new)
            .validBlocks(FIELD_LINK)
            .renderer(() -> com.en001.bulwark.client.block.FieldLinkRenderer::new)
            .register();

    public static final BlockEntityEntry<SignalInterfaceBlockEntity> SIGNAL_INTERFACE_BE = REGISTRATE
            .blockEntity("signal_interface", SignalInterfaceBlockEntity::new)
            .validBlocks(BulwarkRegistry.SIGNAL_INTERFACE)
            .register();

    public static final com.tterrag.registrate.util.entry.RegistryEntry<com.simibubi.create.api.behaviour.display.DisplaySource,
            com.en001.bulwark.content.display.FieldMapSources.SectorMap> DS_SECTORS =
            REGISTRATE.displaySource("field_sectors", com.en001.bulwark.content.display.FieldMapSources.SectorMap::new).register();
    public static final com.tterrag.registrate.util.entry.RegistryEntry<com.simibubi.create.api.behaviour.display.DisplaySource,
            com.en001.bulwark.content.display.FieldMapSources.PassageSummary> DS_PASSAGE =
            REGISTRATE.displaySource("field_passage", com.en001.bulwark.content.display.FieldMapSources.PassageSummary::new).register();

    public static final RegistryEntry<DisplaySource, FieldReportSources.Energy> DS_ENERGY =
            REGISTRATE.displaySource("field_energy", FieldReportSources.Energy::new).register();
    public static final RegistryEntry<DisplaySource, FieldReportSources.Perk> DS_PERK =
            REGISTRATE.displaySource("field_perk", FieldReportSources.Perk::new).register();
    public static final RegistryEntry<DisplaySource, FieldReportSources.Alarm> DS_ALARM =
            REGISTRATE.displaySource("field_alarm", FieldReportSources.Alarm::new).register();
    public static final RegistryEntry<DisplaySource, FieldReportSources.LastHit> DS_LAST_HIT =
            REGISTRATE.displaySource("field_last_hit", FieldReportSources.LastHit::new).register();
    public static final RegistryEntry<DisplaySource, FieldReportSources.Report> DS_REPORT =
            REGISTRATE.displaySource("field_report", FieldReportSources.Report::new).register();
    public static final RegistryEntry<DisplaySource, FieldReportSources.Modules> DS_MODULES =
            REGISTRATE.displaySource("field_modules", FieldReportSources.Modules::new).register();

    private IoRegistry() {
    }

    @SuppressWarnings("unchecked")
    static <T extends BlockEntity> BlockEntityBuilder.BlockEntityFactory<T> orSignalInterface(BlockEntityBuilder.BlockEntityFactory<T> plain) {
        return (type, pos, state) -> state.is(BulwarkRegistry.SIGNAL_INTERFACE.get())
                ? (T) new SignalInterfaceBlockEntity(SIGNAL_INTERFACE_BE.get(), pos, state) : plain.create(type, pos, state);
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> {
            FieldLinks.clear();
            com.en001.bulwark.core.io.ComputerRequests.clear();
        });
        com.en001.bulwark.content.module.FieldGuard.register(NeoForge.EVENT_BUS);
        com.en001.bulwark.content.module.ModuleLinks.register(NeoForge.EVENT_BUS);
        com.en001.bulwark.core.io.FieldSignals.listen(com.en001.bulwark.content.sensor.ImpactSensorBlockEntity::hear);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.command.AccessCommands::register);
        if (net.neoforged.fml.ModList.get().isLoaded("computercraft")) {
            net.neoforged.bus.api.IEventBus modBus = net.neoforged.fml.ModLoadingContext.get().getActiveContainer().getEventBus();
            if (modBus != null) {
                com.en001.bulwark.compat.cc.CcCompat.init(modBus);
            }
        }
    }
}
