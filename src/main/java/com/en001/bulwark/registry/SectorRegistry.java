package com.en001.bulwark.registry;

import com.en001.bulwark.content.module.SectorDistributorBlock;
import com.en001.bulwark.content.module.SectorDistributorBlockEntity;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

import static com.en001.bulwark.registry.BulwarkRegistry.REGISTRATE;

public final class SectorRegistry {
    public static final BlockEntry<SectorDistributorBlock> SECTOR_DISTRIBUTOR = REGISTRATE
            .block("sector_distributor", SectorDistributorBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntityEntry<SectorDistributorBlockEntity> SECTOR_DISTRIBUTOR_BE = REGISTRATE
            .blockEntity("sector_distributor", SectorDistributorBlockEntity::new)
            .validBlocks(SECTOR_DISTRIBUTOR)
            .register();

    private SectorRegistry() {
    }

    public static void init() {
    }
}
