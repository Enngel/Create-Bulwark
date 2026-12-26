package com.en001.bulwark.registry;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlock;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.content.generator.GeneratorBlockItem;
import com.en001.bulwark.content.generator.GeneratorFuel;
import com.en001.bulwark.content.generator.GeneratorPartBlock;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.FieldEnergy;
import com.en001.bulwark.core.GeneratorClass;

import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import java.util.EnumMap;
import java.util.Map;

import static com.en001.bulwark.registry.BulwarkRegistry.REGISTRATE;

public final class GeneratorRegistry {
    public static final BlockEntry<BulwarkGeneratorBlock> SMALL = generator(GeneratorClass.SMALL, MapColor.COLOR_LIGHT_BLUE);
    public static final BlockEntry<BulwarkGeneratorBlock> MEDIUM = generator(GeneratorClass.MEDIUM, MapColor.COLOR_CYAN);
    public static final BlockEntry<BulwarkGeneratorBlock> BIG = generator(GeneratorClass.BIG, MapColor.COLOR_BLUE);
    public static final BlockEntry<BulwarkGeneratorBlock> LARGE = generator(GeneratorClass.LARGE, MapColor.COLOR_PURPLE);
    public static final BlockEntry<BulwarkGeneratorBlock> GIGANTIC = generator(GeneratorClass.GIGANTIC, MapColor.COLOR_MAGENTA);
    public static final BlockEntry<BulwarkGeneratorBlock> HULL = generator(GeneratorClass.HULL, MapColor.COLOR_ORANGE);

    public static final BlockEntry<GeneratorPartBlock> PART = REGISTRATE.block("shield_generator_part", GeneratorPartBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.METAL).strength(5.0f, 1200.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
                    .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK).noLootTable()
                    .isRedstoneConductor((state, level, pos) -> false))
            .register();

    public static final BlockEntityEntry<BulwarkGeneratorBlockEntity> GENERATOR_BE = REGISTRATE
            .<BulwarkGeneratorBlockEntity>blockEntity("shield_generator_class", (type, pos, state) -> new BulwarkGeneratorBlockEntity(pos, state))
            .validBlocks(SMALL, MEDIUM, BIG, LARGE, GIGANTIC, HULL)
            .register();

    private static final Map<GeneratorClass, BlockEntry<BulwarkGeneratorBlock>> BY_CLASS = new EnumMap<>(GeneratorClass.class);

    static {
        BY_CLASS.put(GeneratorClass.HULL, HULL);
        BY_CLASS.put(GeneratorClass.SMALL, SMALL);
        BY_CLASS.put(GeneratorClass.MEDIUM, MEDIUM);
        BY_CLASS.put(GeneratorClass.BIG, BIG);
        BY_CLASS.put(GeneratorClass.LARGE, LARGE);
        BY_CLASS.put(GeneratorClass.GIGANTIC, GIGANTIC);
    }

    private GeneratorRegistry() {
    }

    private static BlockEntry<BulwarkGeneratorBlock> generator(GeneratorClass cls, MapColor color) {
        return REGISTRATE.<BulwarkGeneratorBlock>block(cls.blockId(), p -> new BulwarkGeneratorBlock(p, cls))
                .initialProperties(() -> Blocks.IRON_BLOCK)
                .properties(p -> p.mapColor(color).strength(5.0f, 1200.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
                        .requiresCorrectToolForDrops()
                        .lightLevel(s -> s.hasProperty(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.LIT) ? 9 : 3))
                .item(GeneratorBlockItem::new).build()
                .register();
    }

    public static BlockEntry<BulwarkGeneratorBlock> block(GeneratorClass cls) {
        return BY_CLASS.get(cls);
    }

    public static net.minecraft.world.level.block.Block[] blocks() {
        return java.util.stream.Stream.concat(BY_CLASS.values().stream(), java.util.stream.Stream.of(AnchorRegistry.FIELD_ANCHOR))
                .map(BlockEntry::get).toArray(net.minecraft.world.level.block.Block[]::new);
    }

    public static net.minecraft.world.level.block.Block[] blocksAndParts() {
        net.minecraft.world.level.block.Block[] b = blocks();
        net.minecraft.world.level.block.Block[] out = java.util.Arrays.copyOf(b, b.length + 1);
        out[b.length] = PART.get();
        return out;
    }

    public static BulwarkGeneratorBlockEntity mainEntity(Level level, BlockPos part) {
        BlockPos main = GeneratorPartBlock.mainOf(level, part);
        if (main == null) {
            return null;
        }
        var entity = level instanceof ServerLevel server ? FieldAccessService.loaded(server, main) : level.getBlockEntity(main);
        return entity instanceof BulwarkGeneratorBlockEntity be ? be : null;
    }

    public static void init() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterCapabilitiesEvent.class, GeneratorRegistry::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, GENERATOR_BE.get(), (be, side) -> be.fuelAccess());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, GENERATOR_BE.get(), (be, side) -> be.energyStorage());
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) -> {
            BlockPos part = pos.immutable();
            return GeneratorFuel.access(() -> {
                var main = level instanceof ServerLevel ? mainEntity(level, part) : null;
                return main == null ? null : main.fuelSlot();
            });
        }, PART.get());
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> {
            BlockPos part = pos.immutable();
            return FieldEnergy.storage(level::getGameTime, () -> {
                var main = level instanceof ServerLevel ? mainEntity(level, part) : null;
                return main != null && main.bulwark$assembly().energyRule() ? main.bulwark$assembly() : null;
            }, null);
        }, PART.get());
    }
}
