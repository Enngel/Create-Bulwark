package com.en001.bulwark.registry;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.content.bus.FieldBusBlock;
import com.en001.bulwark.content.dynamo.FieldDynamoBlock;
import com.en001.bulwark.content.dynamo.FieldDynamoBlockEntity;
import com.en001.bulwark.content.module.BulwarkModuleBlock;
import com.en001.bulwark.content.module.BulwarkModuleBlockEntity;
import com.en001.bulwark.content.module.FlywheelCapacitorBlock;
import com.en001.bulwark.content.module.FrequencyModulatorBlock;
import com.en001.bulwark.content.module.FrequencyModulatorBlockEntity;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.content.module.SignalInterfaceBlock;
import com.en001.bulwark.content.module.ThreatRelayBlock;
import com.en001.bulwark.content.module.ThreatRelayBlockEntity;
import com.en001.bulwark.content.display.FieldDisplaySources;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.tterrag.registrate.util.entry.RegistryEntry;
import com.simibubi.create.content.kinetics.base.SingleAxisRotatingVisual;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class BulwarkRegistry {
    public static final CreateRegistrate REGISTRATE = BulwarkRegistrate.INSTANCE;

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Bulwark.MOD_ID);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.create_bulwark"))
            .icon(BulwarkRegistry::tabIcon)
            .build());

    static {
        REGISTRATE.setCreativeTab(TAB);
    }

    public static final BlockEntry<FieldBusBlock> FIELD_BUS = REGISTRATE.block("field_bus", FieldBusBlock::new)
            .initialProperties(() -> Blocks.COPPER_BLOCK)
            .properties(p -> p.mapColor(MapColor.TERRACOTTA_YELLOW).strength(1.5f, 6.0f).sound(SoundType.COPPER).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntry<FieldDynamoBlock> FIELD_DYNAMO = REGISTRATE.block("field_dynamo", FieldDynamoBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.PODZOL).strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntry<BulwarkModuleBlock> INTEGRITY_MATRIX = module("integrity_matrix",
            com.en001.bulwark.content.module.IntegrityMatrixBlock::new, MapColor.COLOR_LIGHT_BLUE);
    public static final BlockEntry<BulwarkModuleBlock> REGENERATOR_COIL = REGISTRATE.<BulwarkModuleBlock>block("regenerator_coil",
                    com.en001.bulwark.content.module.RegeneratorCoilBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion()
                    .lightLevel(com.en001.bulwark.content.module.RegeneratorCoilBlock::light))
            .item().build()
            .register();
    public static final BlockEntry<BulwarkModuleBlock> RADIATOR_FINS = module("radiator_fins", ModuleType.RADIATOR_FINS, MapColor.METAL, true);

    public static final BlockEntry<FlywheelCapacitorBlock> FLYWHEEL_CAPACITOR = REGISTRATE.block("flywheel_capacitor", FlywheelCapacitorBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.GOLD).strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion()
                    .lightLevel(s -> s.getValue(FlywheelCapacitorBlock.CHARGE) * 2))
            .item().build()
            .register();

    public static final BlockEntry<SignalInterfaceBlock> SIGNAL_INTERFACE = REGISTRATE.block("signal_interface", SignalInterfaceBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_BROWN).strength(2.5f, 6.0f).sound(SoundType.METAL).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntry<BulwarkModuleBlock> CREATIVE_FIELD_CELL = REGISTRATE.<BulwarkModuleBlock>block("creative_field_cell",
                    p -> new com.en001.bulwark.content.module.LampModuleBlock(p, ModuleType.CREATIVE_FIELD_CELL))
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_PURPLE).strength(-1.0f, 3600000.0f).noLootTable().noOcclusion())
            .item().properties(p -> p.rarity(Rarity.EPIC)).build()
            .register();

    public static final BlockEntry<ThreatRelayBlock> THREAT_RELAY = REGISTRATE.block("threat_relay", ThreatRelayBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_GREEN).strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntry<FrequencyModulatorBlock> FREQUENCY_MODULATOR = REGISTRATE.block("frequency_modulator", FrequencyModulatorBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_CYAN).strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntry<com.en001.bulwark.content.module.PatternProjectorBlock> PATTERN_PROJECTOR = REGISTRATE
            .block("pattern_projector", com.en001.bulwark.content.module.PatternProjectorBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_MAGENTA).strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 6))
            .item().build()
            .register();

    public static final BlockEntityEntry<com.en001.bulwark.content.module.PatternProjectorBlockEntity> PATTERN_PROJECTOR_BE = REGISTRATE
            .blockEntity("pattern_projector", com.en001.bulwark.content.module.PatternProjectorBlockEntity::new)
            .validBlocks(PATTERN_PROJECTOR)
            .register();

    public static final BlockEntityEntry<FrequencyModulatorBlockEntity> FREQUENCY_MODULATOR_BE = REGISTRATE
            .blockEntity("frequency_modulator", FrequencyModulatorBlockEntity::new)
            .validBlocks(FREQUENCY_MODULATOR)
            .register();

    public static final BlockEntityEntry<ThreatRelayBlockEntity> THREAT_RELAY_BE = REGISTRATE
            .blockEntity("threat_relay", ThreatRelayBlockEntity::new)
            .validBlocks(THREAT_RELAY)
            .register();

    public static final BlockEntry<BulwarkModuleBlock> LIGHTNING_COLLECTOR = REGISTRATE.<BulwarkModuleBlock>block("lightning_collector",
                    p -> new BulwarkModuleBlock(p, ModuleType.LIGHTNING_COLLECTOR))
            .initialProperties(() -> Blocks.COPPER_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntry<BulwarkModuleBlock> OVERCHARGE_COIL = REGISTRATE.<BulwarkModuleBlock>block("overcharge_coil",
                    p -> new BulwarkModuleBlock(p, ModuleType.OVERCHARGE_COIL))
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_MAGENTA).strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntityEntry<BulwarkModuleBlockEntity> MODULE_BE = REGISTRATE
            .blockEntity("module", IoRegistry.orSignalInterface(BulwarkModuleBlockEntity::new))
            .validBlocks(INTEGRITY_MATRIX, REGENERATOR_COIL, RADIATOR_FINS, FLYWHEEL_CAPACITOR, SIGNAL_INTERFACE, CREATIVE_FIELD_CELL,
                    LIGHTNING_COLLECTOR, OVERCHARGE_COIL)
            .register();

    public static final BlockEntityEntry<FieldDynamoBlockEntity> DYNAMO_BE = REGISTRATE
            .blockEntity("field_dynamo", FieldDynamoBlockEntity::new)
            .visual(() -> SingleAxisRotatingVisual::shaft, true)
            .validBlocks(FIELD_DYNAMO)
            .renderer(() -> com.en001.bulwark.client.block.MachineLights.Dynamo::new)
            .register();

    public static final RegistryEntry<DisplaySource, FieldDisplaySources.Integrity> DS_INTEGRITY =
            REGISTRATE.displaySource("field_integrity", FieldDisplaySources.Integrity::new).register();
    public static final RegistryEntry<DisplaySource, FieldDisplaySources.State> DS_STATE =
            REGISTRATE.displaySource("field_state", FieldDisplaySources.State::new).register();
    public static final RegistryEntry<DisplaySource, FieldDisplaySources.Charge> DS_CHARGE =
            REGISTRATE.displaySource("field_charge", FieldDisplaySources.Charge::new).register();
    public static final RegistryEntry<DisplaySource, FieldDisplaySources.Temperature> DS_TEMPERATURE =
            REGISTRATE.displaySource("coil_temperature", FieldDisplaySources.Temperature::new).register();
    public static final RegistryEntry<DisplaySource, FieldDisplaySources.PulseFlow> DS_PULSE_FLOW =
            REGISTRATE.displaySource("field_pulse_flow", FieldDisplaySources.PulseFlow::new).register();
    public static final RegistryEntry<DisplaySource, FieldDisplaySources.FeBalance> DS_FE_BALANCE =
            REGISTRATE.displaySource("field_fe_balance", FieldDisplaySources.FeBalance::new).register();

    public static void bindDisplaySources(net.minecraft.world.level.block.Block... blocks) {
        for (net.minecraft.world.level.block.Block b : blocks) {
            DisplaySource.BY_BLOCK.add(b, DS_INTEGRITY.get());
            DisplaySource.BY_BLOCK.add(b, DS_STATE.get());
            DisplaySource.BY_BLOCK.add(b, DS_CHARGE.get());
            DisplaySource.BY_BLOCK.add(b, DS_TEMPERATURE.get());
            DisplaySource.BY_BLOCK.add(b, DS_PULSE_FLOW.get());
            DisplaySource.BY_BLOCK.add(b, DS_FE_BALANCE.get());
            DisplaySource.BY_BLOCK.add(b, IoRegistry.DS_SECTORS.get());
            DisplaySource.BY_BLOCK.add(b, IoRegistry.DS_PASSAGE.get());
            DisplaySource.BY_BLOCK.add(b, IoRegistry.DS_ENERGY.get());
            DisplaySource.BY_BLOCK.add(b, IoRegistry.DS_PERK.get());
            DisplaySource.BY_BLOCK.add(b, IoRegistry.DS_ALARM.get());
            DisplaySource.BY_BLOCK.add(b, IoRegistry.DS_LAST_HIT.get());
            DisplaySource.BY_BLOCK.add(b, IoRegistry.DS_REPORT.get());
            DisplaySource.BY_BLOCK.add(b, IoRegistry.DS_MODULES.get());
        }
    }

    public static final ItemEntry<Item> RESONANT_BRASS_INGOT = REGISTRATE.item("resonant_brass_ingot", Item::new).register();
    public static final ItemEntry<Item> FIELD_COIL = REGISTRATE.item("field_coil", Item::new).register();
    public static final ItemEntry<com.en001.bulwark.content.module.SparePartsItem> SPARE_PARTS = REGISTRATE
            .item("spare_parts", com.en001.bulwark.content.module.SparePartsItem::new).register();
    public static final ItemEntry<com.en001.bulwark.content.energy.EmergencyCellItem> EMERGENCY_CELL = REGISTRATE
            .item("emergency_cell", com.en001.bulwark.content.energy.EmergencyCellItem::new).properties(p -> p.stacksTo(16)).register();
    public static final ItemEntry<Item> SPENT_EMERGENCY_CELL = REGISTRATE.item("spent_emergency_cell", Item::new)
            .properties(p -> p.stacksTo(16)).register();
    public static final ItemEntry<com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem> INCOMPLETE_EMERGENCY_CELL = REGISTRATE
            .item("incomplete_emergency_cell", com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem::new).register();
    public static final ItemEntry<com.en001.bulwark.content.module.StyleCardItem> STYLE_CARD = REGISTRATE
            .item("style_card", com.en001.bulwark.content.module.StyleCardItem::new).register();

    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(
            Registries.DATA_COMPONENT_TYPE, Bulwark.MOD_ID);
    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>,
            net.minecraft.core.component.DataComponentType<net.minecraft.resources.ResourceLocation>> STYLE =
            COMPONENTS.registerComponentType("style", b -> b.persistent(net.minecraft.resources.ResourceLocation.CODEC)
                    .networkSynchronized(net.minecraft.resources.ResourceLocation.STREAM_CODEC));

    private static BlockEntry<BulwarkModuleBlock> module(String name, ModuleType type, MapColor color, boolean shaped) {
        return module(name, p -> new BulwarkModuleBlock(p, type), color, shaped);
    }

    private static BlockEntry<BulwarkModuleBlock> module(String name,
                                                         com.tterrag.registrate.util.nullness.NonNullFunction<net.minecraft.world.level.block.state.BlockBehaviour.Properties, BulwarkModuleBlock> factory,
                                                         MapColor color) {
        return module(name, factory, color, false);
    }

    private static BlockEntry<BulwarkModuleBlock> module(String name,
                                                         com.tterrag.registrate.util.nullness.NonNullFunction<net.minecraft.world.level.block.state.BlockBehaviour.Properties, BulwarkModuleBlock> factory,
                                                         MapColor color, boolean shaped) {
        return REGISTRATE.block(name, factory)
                .initialProperties(() -> Blocks.IRON_BLOCK)
                .properties(p -> {
                    p = p.mapColor(color).strength(3.0f, 6.0f).sound(SoundType.METAL);
                    return shaped ? p.noOcclusion() : p;
                })
                .item().build()
                .register();
    }

    private BulwarkRegistry() {
    }

    public static void fillTab(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != TAB.getKey()) {
            return;
        }
        for (var entry : REGISTRATE.getAll(Registries.ITEM)) {
            if (entry.get() != ShapeRegistry.PERK_CARD.get()) {
                addOnce(event, new ItemStack(entry.get()), CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
            }
        }
        for (String id : com.en001.bulwark.content.module.PatternProjectorBlock.BUILT_IN) {
            addOnce(event, com.en001.bulwark.content.module.StyleCardItem.of(id), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
        for (String id : com.en001.bulwark.shape.ShieldTypeDef.PLAYABLE) {
            addOnce(event, com.en001.bulwark.content.shape.ShapeCardItem.of(id), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
        for (String id : com.en001.bulwark.shape.ShieldTypeDef.BUILT_IN_PERKS) {
            addOnce(event, com.en001.bulwark.content.shape.PerkCardItem.of(id), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }

    private static void addOnce(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event, ItemStack stack,
                                CreativeModeTab.TabVisibility visibility) {
        if (stack.isEmpty() || event.getParentEntries().contains(stack)) {
            return;
        }
        if (visibility != CreativeModeTab.TabVisibility.PARENT_TAB_ONLY && event.getSearchEntries().contains(stack)) {
            visibility = CreativeModeTab.TabVisibility.PARENT_TAB_ONLY;
        }
        event.accept(stack, visibility);
    }

    private static ItemStack tabIcon() {
        return FIELD_DYNAMO.asStack();
    }

    public static void init() {
        ShapeRegistry.init();
        ArchitectRegistry.init();
        SensorRegistry.init();
        IoRegistry.init();
        SectorRegistry.init();
        EnergyRegistry.init();
        ServiceRegistry.init();
        GeneratorRegistry.init();
        AnchorRegistry.init();
        ReactorRegistry.init();
        PersonalRegistry.init();
    }
}
