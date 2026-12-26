package com.en001.bulwark.registry;

import com.en001.bulwark.content.architect.ArchitectTableBlock;
import com.en001.bulwark.content.architect.ArchitectTableBlockEntity;
import com.en001.bulwark.content.analyzer.FieldAnalyzerBlock;
import com.en001.bulwark.content.analyzer.FieldAnalyzerBlockEntity;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

import static com.en001.bulwark.registry.BulwarkRegistry.REGISTRATE;

public final class ArchitectRegistry {
    public static final BlockEntry<ArchitectTableBlock> ARCHITECT_TABLE = REGISTRATE.block("field_architect_table", ArchitectTableBlock::new)
            .initialProperties(() -> Blocks.OAK_PLANKS)
            .properties(p -> p.mapColor(MapColor.WOOD).strength(2.5f, 6.0f).sound(SoundType.WOOD).noOcclusion().lightLevel(s -> 5))
            .item().build()
            .register();

    public static final BlockEntityEntry<ArchitectTableBlockEntity> ARCHITECT_TABLE_BE = REGISTRATE
            .blockEntity("field_architect_table", ArchitectTableBlockEntity::new)
            .validBlocks(ARCHITECT_TABLE)
            .register();

    public static final BlockEntry<FieldAnalyzerBlock> FIELD_ANALYZER = REGISTRATE.block("field_analyzer", FieldAnalyzerBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_BLACK).strength(3.0f, 6.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
                    .lightLevel(s -> 6))
            .item().build()
            .register();

    public static final BlockEntityEntry<FieldAnalyzerBlockEntity> FIELD_ANALYZER_BE = REGISTRATE
            .blockEntity("field_analyzer", FieldAnalyzerBlockEntity::new)
            .validBlocks(FIELD_ANALYZER)
            .register();

    private ArchitectRegistry() {
    }

    public static void init() {
    }
}
