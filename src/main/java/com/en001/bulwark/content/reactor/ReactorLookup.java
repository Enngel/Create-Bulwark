package com.en001.bulwark.content.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

public final class ReactorLookup {
    private ReactorLookup() {
    }

    @Nullable
    static BlockState state(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            var chunk = server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            return chunk == null ? null : chunk.getBlockState(pos);
        }
        return level.getBlockState(pos);
    }

    public static ReactorStructure.Part part(Level level, BlockPos pos) {
        BlockState s = state(level, pos);
        if (s == null) {
            return ReactorStructure.Part.UNLOADED;
        }
        Block b = s.getBlock();
        return b instanceof ReactorCasingBlock ? ReactorStructure.Part.CASING
                : b instanceof ReactorCoreBlock c ? c.drive() ? ReactorStructure.Part.DRIVE : ReactorStructure.Part.CHANNEL
                : b instanceof ReactorConsoleBlock ? ReactorStructure.Part.CONSOLE : ReactorStructure.Part.OTHER;
    }

    @Nullable
    public static ReactorConsoleBlockEntity of(Level level, BlockPos pos) {
        return of(level, pos, level == null ? null : state(level, pos));
    }

    @Nullable
    static ReactorConsoleBlockEntity of(Level level, BlockPos pos, @Nullable BlockState state) {
        if (state == null) {
            return null;
        }
        if (state.getBlock() instanceof ReactorConsoleBlock) {
            return entity(level, pos);
        }
        BlockPos center;
        if (state.getBlock() instanceof ReactorCasingBlock) {
            ReactorCell cell = state.getValue(ReactorCasingBlock.CELL);
            if (cell == ReactorCell.NONE) {
                return null;
            }
            center = cell.center(pos);
        } else if (state.getBlock() instanceof ReactorCoreBlock) {
            center = pos;
        } else {
            return null;
        }
        for (int dy = 1; dy >= -ReactorRules.MAX_STAGES; dy--) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos p = center.offset(d.getStepX(), dy, d.getStepZ());
                BlockState s = state(level, p);
                if (s != null && s.getBlock() instanceof ReactorConsoleBlock && s.getValue(ReactorConsoleBlock.FACING) == d) {
                    ReactorConsoleBlockEntity be = entity(level, p);
                    if (be != null && -dy >= -1 && -dy <= be.stages()) {
                        return be;
                    }
                }
            }
        }
        return null;
    }

    @Nullable
    public static ReactorConsoleBlockEntity behind(Level level, BlockPos mount, Direction out) {
        BlockPos shell = mount.relative(out.getOpposite());
        BlockState s = level == null ? null : state(level, shell);
        if (s == null || !(s.getBlock() instanceof ReactorCasingBlock) || !s.getValue(ReactorCasingBlock.CELL).outer(out)) {
            return null;
        }
        ReactorConsoleBlockEntity be = of(level, shell, s);
        return be != null && be.formed() ? be : null;
    }

    @Nullable
    public static ReactorConsoleBlockEntity beside(Level level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            ReactorConsoleBlockEntity be = behind(level, pos, d);
            if (be != null) {
                return be;
            }
        }
        return null;
    }

    public static boolean mayTouch(Level level, BlockPos pos, Player player) {
        ReactorConsoleBlockEntity own = entity(level, pos);
        if (own != null && !own.mayOperate(player)) {
            return false;
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            ReactorConsoleBlockEntity be = behind(level, pos, d);
            if (be != null && !be.mayOperate(player)) {
                return false;
            }
        }
        return true;
    }

    @Nullable
    private static ReactorConsoleBlockEntity entity(Level level, BlockPos pos) {
        BlockEntity be;
        if (level instanceof ServerLevel server) {
            var chunk = server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            be = chunk == null ? null : chunk.getBlockEntity(pos);
        } else {
            be = level.getBlockEntity(pos);
        }
        return be instanceof ReactorConsoleBlockEntity c && !c.isRemoved() ? c : null;
    }

    public static double finsOpen(Level level, BlockPos pos) {
        ReactorConsoleBlockEntity be = beside(level, pos);
        return be == null ? 0 : ReactorRules.ramp(be.view().temperature(), ReactorRules.FINS_FROM, ReactorRules.FINS_FULL);
    }
}
