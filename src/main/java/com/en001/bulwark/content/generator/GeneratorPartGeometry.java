package com.en001.bulwark.content.generator;

import com.en001.bulwark.core.GeneratorClass;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

final class GeneratorPartGeometry {
    record SignalFace(BlockPos outside, Direction outward) {}

    private static final Map<GeneratorClass, List<SignalFace>> SIGNAL_FACES = buildSignalFaces();

    private GeneratorPartGeometry() {
    }

    static List<SignalFace> signalFaces(GeneratorClass cls) {
        return SIGNAL_FACES.get(cls);
    }

    private static Map<GeneratorClass, List<SignalFace>> buildSignalFaces() {
        var result = new EnumMap<GeneratorClass, List<SignalFace>>(GeneratorClass.class);
        Direction[] directions = Direction.values();
        for (var cls : GeneratorClass.values()) {
            var footprint = cls.footprint();
            var faces = new ArrayList<SignalFace>();
            for (var part : footprint.parts()) {
                for (var direction : directions) {
                    BlockPos outside = part.relative(direction);
                    if (!footprint.contains(outside.getX(), outside.getY(), outside.getZ())) {
                        faces.add(new SignalFace(outside, direction));
                    }
                }
            }
            result.put(cls, List.copyOf(faces));
        }
        return result;
    }

    static boolean containsPart(@Nullable GeneratorClass cls, int dx, int dy, int dz) {
        return cls != null && (dx != 0 || dy != 0 || dz != 0) && cls.footprint().contains(dx, dy, dz);
    }

    static int wingAt(GeneratorClass cls, int dx, int dy, int dz) {
        if (cls != GeneratorClass.GIGANTIC || dy != 0 || Math.abs(dx) != 1 || Math.abs(dz) != 1) {
            return 0;
        }
        return dx == 1 ? (dz == -1 ? 1 : 2) : (dz == 1 ? 3 : 4);
    }

    static int rotateWing(int wing, Rotation rotation) {
        return wing == 0 ? 0 : rotation.rotate(wing - 1, 4) + 1;
    }

    static int mirrorWing(int wing, Mirror mirror) {
        if (wing == 0) {
            return 0;
        }
        return switch (mirror) {
            case NONE -> wing;
            case FRONT_BACK -> 5 - wing;
            case LEFT_RIGHT -> wing % 2 == 0 ? wing - 1 : wing + 1;
        };
    }

    static boolean pointsToMain(int dx, int dy, int dz, Direction step) {
        return step == GeneratorClass.Footprint.stepToMain(dx, dy, dz)
                || dy == 0 && dx != 0 && Math.abs(dx) == Math.abs(dz)
                && step == GeneratorClass.Footprint.stepToMain(0, 0, dz);
    }
}
