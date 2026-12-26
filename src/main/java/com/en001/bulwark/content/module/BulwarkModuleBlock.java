package com.en001.bulwark.content.module;

import com.en001.bulwark.registry.BulwarkRegistry;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public class BulwarkModuleBlock extends Block implements IBE<BlockEntity>, IWrenchable, BulwarkModuleBlockProvider {
    public static final int WATCH_TICKS = 100;

    private final ModuleType type;

    public BulwarkModuleBlock(Properties properties, ModuleType type) {
        super(properties);
        this.type = type;
    }

    public ModuleType type() {
        return type;
    }

    protected static List<ItemStack> withCards(List<ItemStack> drops, ItemStack... cards) {
        if (drops.isEmpty()) {
            return drops;
        }
        List<ItemStack> result = new ArrayList<>(drops);
        for (ItemStack card : cards) {
            if (!card.isEmpty()) {
                result.add(card.copyWithCount(1));
            }
        }
        return result;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return blocksLightAsFullCube() ? level.getMaxLightLevel() : super.getLightBlock(state, level, pos);
    }

    protected boolean blocksLightAsFullCube() {
        return true;
    }

    @Override
    public Class<BlockEntity> getBlockEntityClass() {
        return BlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BlockEntity> getBlockEntityType() {
        return BulwarkRegistry.MODULE_BE.get();
    }

    public BlockState restingState(BlockState state) {
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState rest = restingState(state);
        if (rest == state) {
            return;
        }
        if (level.getBlockEntity(pos) instanceof BulwarkModule be && be.bulwark$connected(level.getGameTime())) {
            level.scheduleTick(pos, this, WATCH_TICKS);
        } else {
            level.setBlock(pos, rest, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public net.minecraft.world.InteractionResult onSneakWrenched(net.minecraft.world.level.block.state.BlockState state,
                                                                 net.minecraft.world.item.context.UseOnContext context) {
        return com.en001.bulwark.content.module.WrenchPickup.pickUp(state, context);
    }
}
