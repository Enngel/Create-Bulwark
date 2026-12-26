package com.en001.bulwark.registry;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.reactor.ReactorCasingBlock;
import com.en001.bulwark.content.reactor.ReactorCirculatorBlock;
import com.en001.bulwark.content.reactor.ReactorCirculatorBlockEntity;
import com.en001.bulwark.content.reactor.ReactorConsoleBlock;
import com.en001.bulwark.content.reactor.ReactorConsoleBlockEntity;
import com.en001.bulwark.content.reactor.ReactorCoreBlock;
import com.en001.bulwark.content.reactor.ReactorCouplingBlock;
import com.en001.bulwark.content.reactor.ReactorCouplingBlockEntity;
import com.en001.bulwark.content.reactor.ReactorDisplaySources;
import com.en001.bulwark.content.reactor.ReactorInjectorBlock;
import com.en001.bulwark.content.reactor.ReactorInjectorBlockEntity;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import static com.en001.bulwark.registry.BulwarkRegistry.REGISTRATE;

public final class ReactorRegistry {
    public static final BlockEntry<ReactorConsoleBlock> CONSOLE = REGISTRATE.block("field_reactor_console", ReactorConsoleBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK).properties(ReactorRegistry::vessel).item().build().register();
    public static final BlockEntry<ReactorCasingBlock> CASING = REGISTRATE.block("reactor_casing", ReactorCasingBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK).properties(ReactorRegistry::vessel).item().build().register();
    public static final BlockEntry<ReactorCoreBlock> CHANNEL = REGISTRATE.block("reactor_fuel_channel", p -> new ReactorCoreBlock(p, false))
            .initialProperties(() -> Blocks.IRON_BLOCK).properties(ReactorRegistry::vessel).item().build().register();
    public static final BlockEntry<ReactorCoreBlock> DRIVE = REGISTRATE.block("reactor_rod_drive", p -> new ReactorCoreBlock(p, true))
            .initialProperties(() -> Blocks.IRON_BLOCK).properties(ReactorRegistry::vessel).item().build().register();
    public static final BlockEntry<ReactorInjectorBlock> INJECTOR = REGISTRATE.block("reactor_fuel_injector", ReactorInjectorBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK).properties(ReactorRegistry::machine).item().build().register();
    public static final BlockEntry<ReactorCirculatorBlock> CIRCULATOR = REGISTRATE.block("reactor_circulator", ReactorCirculatorBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK).properties(p -> machine(p).sound(SoundType.COPPER)).item().build().register();
    public static final BlockEntry<ReactorCouplingBlock> COUPLING = REGISTRATE.block("reactor_field_coupling", ReactorCouplingBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK).properties(ReactorRegistry::machine).item().build().register();

    public static final BlockEntityEntry<ReactorConsoleBlockEntity> CONSOLE_BE = REGISTRATE
            .blockEntity("field_reactor_console", ReactorConsoleBlockEntity::new).validBlocks(CONSOLE).register();
    public static final BlockEntityEntry<ReactorInjectorBlockEntity> INJECTOR_BE = REGISTRATE
            .blockEntity("reactor_fuel_injector", ReactorInjectorBlockEntity::new).validBlocks(INJECTOR).register();
    public static final BlockEntityEntry<ReactorCirculatorBlockEntity> CIRCULATOR_BE = REGISTRATE
            .blockEntity("reactor_circulator", ReactorCirculatorBlockEntity::new)
            .visual(() -> com.simibubi.create.content.kinetics.base.SingleAxisRotatingVisual::shaft, true).validBlocks(CIRCULATOR).register();
    public static final BlockEntityEntry<ReactorCouplingBlockEntity> COUPLING_BE = REGISTRATE
            .blockEntity("reactor_field_coupling", ReactorCouplingBlockEntity::new).validBlocks(COUPLING).register();

    public static final ItemEntry<Item> EMBER_MIX = REGISTRATE.item("ember_mix", Item::new).register();
    public static final ItemEntry<Item> EMBER_BRIQUETTE = REGISTRATE.item("ember_briquette", Item::new).register();
    public static final ItemEntry<Item> CLAD_FUEL_ROD = REGISTRATE.item("clad_fuel_rod", Item::new).register();
    public static final ItemEntry<Item> RESONANT_FUEL_ROD = REGISTRATE.item("resonant_fuel_rod", Item::new).register();
    public static final ItemEntry<SequencedAssemblyItem> INCOMPLETE_CLAD_FUEL_ROD = REGISTRATE
            .item("incomplete_clad_fuel_rod", SequencedAssemblyItem::new).register();
    public static final ItemEntry<SequencedAssemblyItem> INCOMPLETE_RESONANT_FUEL_ROD = REGISTRATE
            .item("incomplete_resonant_fuel_rod", SequencedAssemblyItem::new).register();
    public static final ItemEntry<Item> CLINKER = REGISTRATE.item("clinker", Item::new).register();
    public static final ItemEntry<Item> SPENT_FUEL_ROD = REGISTRATE.item("spent_fuel_rod", Item::new).register();
    public static final ItemEntry<Item> SPENT_RESONANT_ROD = REGISTRATE.item("spent_resonant_rod", Item::new).register();

    private ReactorRegistry() {
    }

    private static BlockBehaviour.Properties vessel(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.METAL).strength(5.0f, 1200.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion().requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties machine(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.METAL).strength(4.0f, 12.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion().requiresCorrectToolForDrops();
    }

    public static void init() {
        ReactorDisplaySources.init();
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterCapabilitiesEvent.class, ReactorRegistry::capabilities);
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(ReactorRegistry::setup));
        if (ModList.get().isLoaded("computercraft")) {
            com.en001.bulwark.compat.cc.ReactorPeripheral.init(modBus);
        }
    }

    private static void setup() {
        BlockMovementChecks.registerMovementAllowedCheck((state, level, pos) -> state.getBlock() instanceof ReactorCasingBlock
                || state.getBlock() instanceof ReactorCoreBlock || state.getBlock() instanceof ReactorConsoleBlock
                ? BlockMovementChecks.CheckResult.SUCCESS : BlockMovementChecks.CheckResult.PASS);
        BlockStressValues.IMPACTS.register(CIRCULATOR.get(), () -> BulwarkConfig.get(BulwarkConfig.REACTOR_CIRCULATOR_STRESS));
        for (Block b : new Block[]{CONSOLE.get(), CASING.get(), CHANNEL.get(), DRIVE.get()}) {
            for (var source : ReactorDisplaySources.ALL) {
                DisplaySource.BY_BLOCK.add(b, source.get());
            }
        }
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, INJECTOR_BE.get(), (be, side) -> be.access());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, CIRCULATOR_BE.get(), (be, side) -> be.fluids());
    }
}
