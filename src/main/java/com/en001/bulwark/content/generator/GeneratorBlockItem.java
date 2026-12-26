package com.en001.bulwark.content.generator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;

import javax.annotation.Nullable;

public class GeneratorBlockItem extends BlockItem {
    private final BulwarkGeneratorBlock generator;

    public GeneratorBlockItem(BulwarkGeneratorBlock block, Properties properties) {
        super(block, properties);
        this.generator = block;
    }

    @Override
    @Nullable
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext ctx) {
        int below = generator.generatorClass().footprint().below();
        if (below <= 0) {
            return ctx;
        }
        BlockPos main = ctx.getClickedPos().above(below);
        if (ctx.getLevel().isOutsideBuildHeight(main) || !ctx.getLevel().isLoaded(main)) {
            return null;
        }
        BlockPlaceContext lifted = BlockPlaceContext.at(ctx, main, Direction.UP);
        return lifted.replacingClickedOnBlock() ? lifted : null;
    }
}
