package com.en001.bulwark.client.block;

import com.en001.bulwark.content.reactor.ReactorLookup;
import com.en001.bulwark.content.reactor.ReactorStructure;
import com.en001.bulwark.content.reactor.ReactorStructure.Part;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

public final class ReactorGuide {
    private static final int CASING = 0xC9A15A, CHANNEL = 0xFF8A3A, DRIVE = 0x7FD8F0, WRONG = 0xE04B3A;

    private ReactorGuide() {
    }

    public static void show(Level level, BlockPos console) {
        BlockState state = level.getBlockState(console);
        if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return;
        }
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        BlockPos axis = ReactorStructure.axis(console, facing);
        int stages = Math.max(1, ReactorStructure.check(console, facing, p -> ReactorLookup.part(level, p)).stages());
        for (int y = -1; y <= stages; y++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    BlockPos p = axis.offset(dx, y, dz);
                    Part want = ReactorStructure.wanted(console, axis, stages, p);
                    if (ReactorLookup.part(level, p) == want) {
                        continue;
                    }
                    boolean free = level.getBlockState(p).canBeReplaced();
                    int colour = !free ? WRONG : want == Part.CHANNEL ? CHANNEL : want == Part.DRIVE ? DRIVE : CASING;
                    Outliner.getInstance().showAABB("bulwark_reactor" + p.asLong(), new AABB(p).deflate(free ? 0.12 : -0.01), 3)
                            .colored(colour).lineWidth(1 / 32f);
                }
            }
        }
    }
}
