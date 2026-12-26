package com.en001.bulwark.content.generator;

import com.en001.bulwark.core.GeneratorClass;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class GeneratorShapes {
    private static final VoxelShape SMALL = Shapes.or(box(0, 0, 0, 16, 4, 16), box(1, 4, 1, 15, 16, 15));
    private static final VoxelShape HULL_BASE = box(0, 0, 0, 16, 2, 16);
    private static final VoxelShape HULL_NORTH = hull(0.5, 0.25, 15.5, 15, false);
    private static final VoxelShape HULL_EAST = hull(1, 0.5, 15.75, 15.5, true);
    private static final VoxelShape HULL_SOUTH = hull(0.5, 1, 15.5, 15.75, false);
    private static final VoxelShape HULL_WEST = hull(0.25, 0.5, 15, 15.5, true);

    private GeneratorShapes() {
    }

    private static VoxelShape box(double x, double y, double z, double x1, double y1, double z1) {
        return Shapes.box(x / 16, y / 16, z / 16, x1 / 16, y1 / 16, z1 / 16);
    }

    private static VoxelShape hull(double x, double z, double x1, double z1, boolean sideways) {
        return Shapes.or(HULL_BASE, box(x, 2, z, x1, 8, z1),
                sideways ? box(5, 8, 3, 11, 12.5, 13) : box(3, 8, 5, 13, 12.5, 11));
    }

    static VoxelShape of(GeneratorClass cls, Direction facing) {
        return switch (cls) {
            case SMALL -> SMALL;
            case HULL -> switch (facing) {
                case EAST -> HULL_EAST;
                case SOUTH -> HULL_SOUTH;
                case WEST -> HULL_WEST;
                default -> HULL_NORTH;
            };
            default -> Shapes.block();
        };
    }
}
