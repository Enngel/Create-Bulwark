package com.en001.bulwark.content.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class ReactorStructure {
    public enum Part {
        CASING, CHANNEL, DRIVE, CONSOLE, OTHER, UNLOADED
    }

    public enum Problem {
        NONE, UNLOADED, NEEDS_CHANNEL, NEEDS_DRIVE, NEEDS_CASING, SECOND_CONSOLE
    }

    public record Result(Problem problem, BlockPos at, int stages, int missing) {
        public boolean complete() {
            return problem == Problem.NONE;
        }
    }

    private ReactorStructure() {
    }

    public static BlockPos axis(BlockPos console, Direction facing) {
        return console.relative(facing.getOpposite());
    }

    public static Result check(BlockPos console, Direction facing, Function<BlockPos, Part> at) {
        BlockPos axis = axis(console, facing);
        int stages = 0;
        while (stages < ReactorRules.MAX_STAGES && at.apply(axis.above(stages)) == Part.CHANNEL) {
            stages++;
        }
        if (stages == 0) {
            return at.apply(axis) == Part.UNLOADED ? new Result(Problem.UNLOADED, axis, 0, 0)
                    : new Result(Problem.NEEDS_CHANNEL, axis, 0, count(console, axis, 1, at) + 1);
        }
        Problem problem = Problem.NONE;
        BlockPos wrong = null;
        int missing = 0;
        Part top = at.apply(axis.above(stages));
        if (top == Part.UNLOADED) {
            return new Result(Problem.UNLOADED, axis.above(stages), stages, 0);
        }
        for (int y = -1; y <= stages; y++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    BlockPos p = axis.offset(dx, y, dz);
                    if (p.equals(console) || dx == 0 && dz == 0 && y >= 0) {
                        continue;
                    }
                    Part part = at.apply(p);
                    if (part == Part.UNLOADED) {
                        return new Result(Problem.UNLOADED, p, stages, 0);
                    }
                    if (part != Part.CASING) {
                        missing++;
                        if (wrong == null) {
                            wrong = p;
                            problem = part == Part.CONSOLE ? Problem.SECOND_CONSOLE : Problem.NEEDS_CASING;
                        }
                    }
                }
            }
        }
        if (top != Part.DRIVE) {
            missing++;
            if (wrong == null) {
                wrong = axis.above(stages);
                problem = Problem.NEEDS_DRIVE;
            }
        }
        return new Result(problem, wrong, stages, missing);
    }

    private static int count(BlockPos console, BlockPos axis, int stages, Function<BlockPos, Part> at) {
        int n = 0;
        for (int y = -1; y <= stages; y++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    BlockPos p = axis.offset(dx, y, dz);
                    if (!p.equals(console) && !(dx == 0 && dz == 0 && y >= 0) && at.apply(p) != Part.CASING) {
                        n++;
                    }
                }
            }
        }
        return at.apply(axis.above(stages)) == Part.DRIVE ? n : n + 1;
    }

    public static Part wanted(BlockPos console, BlockPos axis, int stages, BlockPos cell) {
        if (cell.equals(console)) {
            return Part.CONSOLE;
        }
        if (cell.getX() == axis.getX() && cell.getZ() == axis.getZ() && cell.getY() >= axis.getY()) {
            return cell.getY() == axis.getY() + stages ? Part.DRIVE : Part.CHANNEL;
        }
        return Part.CASING;
    }

    public static ReactorCell.Layer layer(int y, int stages) {
        return y < 0 ? ReactorCell.Layer.BASE : y >= stages ? ReactorCell.Layer.HEAD : ReactorCell.Layer.CORE;
    }

    public record Mount(BlockPos pos, Direction out) {
    }

    public static List<Mount> mounts(BlockPos axis, int stages) {
        List<Mount> out = new ArrayList<>(12 * (stages + 2));
        for (int y = -1; y <= stages; y++) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                Direction along = d.getClockWise();
                for (int i = -1; i <= 1; i++) {
                    out.add(new Mount(axis.above(y).relative(d, 2).relative(along, i), d));
                }
            }
        }
        return out;
    }
}
