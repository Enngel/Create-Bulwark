package com.en001.bulwark.content.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

import java.util.Locale;

public enum ReactorCell implements StringRepresentable {
    NONE(0, 0),
    NORTH_WEST(-1, -1), NORTH(0, -1), NORTH_EAST(1, -1),
    WEST(-1, 0), CENTER(0, 0), EAST(1, 0),
    SOUTH_WEST(-1, 1), SOUTH(0, 1), SOUTH_EAST(1, 1);

    public final int dx, dz;

    ReactorCell(int dx, int dz) {
        this.dx = dx;
        this.dz = dz;
    }

    public static ReactorCell of(int dx, int dz) {
        for (ReactorCell c : values()) {
            if (c != NONE && c.dx == dx && c.dz == dz) {
                return c;
            }
        }
        return NONE;
    }

    public boolean corner() {
        return dx != 0 && dz != 0;
    }

    public boolean side() {
        return (dx == 0) != (dz == 0);
    }

    public BlockPos center(BlockPos pos) {
        return pos.offset(-dx, 0, -dz);
    }

    public boolean outer(Direction face) {
        return this != NONE && face.getAxis().isHorizontal()
                && (face.getStepX() != 0 ? face.getStepX() == dx : face.getStepZ() == dz);
    }

    public ReactorCell rotate(Rotation r) {
        if (this == NONE || this == CENTER) {
            return this;
        }
        return switch (r) {
            case NONE -> this;
            case CLOCKWISE_90 -> of(-dz, dx);
            case CLOCKWISE_180 -> of(-dx, -dz);
            case COUNTERCLOCKWISE_90 -> of(dz, -dx);
        };
    }

    public ReactorCell mirror(Mirror m) {
        if (this == NONE || this == CENTER) {
            return this;
        }
        return switch (m) {
            case NONE -> this;
            case LEFT_RIGHT -> of(dx, -dz);
            case FRONT_BACK -> of(-dx, dz);
        };
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public enum Layer implements StringRepresentable {
        BASE, CORE, HEAD;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
