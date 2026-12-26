package com.en001.bulwark.content.generator;

import com.en001.bulwark.core.GeneratorClass;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeneratorGeometryTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/create_bulwark");
    private static final Direction[] FACINGS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    @Test
    void hullControlFaceAndRaisedFrameTurnWithTheBlock() {
        for (int turns = 0; turns < FACINGS.length; turns++) {
            var shape = GeneratorShapes.of(GeneratorClass.HULL, FACINGS[turns]);
            assertSame(shape, GeneratorShapes.of(GeneratorClass.HULL, FACINGS[turns]));
            var boxes = shape.toAabbs();
            assertTrue(inside(boxes, turn(2.75, 4.25, 0.3, turns)), "control");
            assertFalse(inside(boxes, turn(2.75, 4.25, 15.7, turns)), "behind the casing");
            assertTrue(inside(boxes, turn(3.5, 10, 8, turns)), "frame upright");
            assertFalse(inside(boxes, turn(8, 10, 3.5, turns)), "clear of the frame");
            assertFalse(inside(boxes, turn(8, 12.6, 8, turns)), "above the frame");
        }
    }

    @Test
    void transformedPartsLeadToTheSameMainAndKeepTheirOwnWings() {
        for (var cls : GeneratorClass.values()) {
            var footprint = cls.footprint();
            for (var mirror : Mirror.values()) {
                for (var rotation : Rotation.values()) {
                    Map<BlockPos, Direction> links = new HashMap<>();
                    int wings = 0;
                    for (BlockPos p : footprint.parts()) {
                        int x = p.getX(), y = p.getY(), z = p.getZ();
                        var q = new BlockPos(mirror == Mirror.FRONT_BACK ? -x : x, y,
                                mirror == Mirror.LEFT_RIGHT ? -z : z).rotate(rotation);
                        var step = rotation.rotate(mirror.mirror(GeneratorClass.Footprint.stepToMain(x, y, z)));
                        assertTrue(footprint.contains(q.getX(), q.getY(), q.getZ()));
                        assertTrue(GeneratorPartGeometry.pointsToMain(q.getX(), q.getY(), q.getZ(), step));
                        assertFalse(GeneratorPartGeometry.pointsToMain(q.getX(), q.getY(), q.getZ(), step.getOpposite()));
                        assertNull(links.put(q, step));
                        int wing = GeneratorPartGeometry.wingAt(cls, x, y, z);
                        int transformed = GeneratorPartGeometry.rotateWing(GeneratorPartGeometry.mirrorWing(wing, mirror), rotation);
                        assertEquals(GeneratorPartGeometry.wingAt(cls, q.getX(), q.getY(), q.getZ()), transformed);
                        if (transformed > 0) wings++;
                    }
                    assertEquals(cls == GeneratorClass.GIGANTIC ? 4 : 0, wings);
                    for (BlockPos start : links.keySet()) {
                        BlockPos at = start;
                        for (int i = 0; i < 5 && !at.equals(BlockPos.ZERO); i++) {
                            assertTrue(links.containsKey(at));
                            at = at.relative(links.get(at));
                        }
                        assertEquals(BlockPos.ZERO, at, () -> cls + " " + start);
                    }
                }
            }
        }
        assertFalse(GeneratorPartGeometry.pointsToMain(2, 0, 1, Direction.NORTH), "shorter axis");
        assertFalse(GeneratorPartGeometry.pointsToMain(1, 1, 1, Direction.WEST), "wrong layer");
    }

    @Test
    void redstoneProbesCoverEveryExposedPartFaceOnce() {
        for (var cls : GeneratorClass.values()) {
            var faces = GeneratorPartGeometry.signalFaces(cls);
            assertSame(faces, GeneratorPartGeometry.signalFaces(cls));
            int expected = switch (cls) {
                case HULL, SMALL, ANCHOR -> 0;
                case MEDIUM -> 5;
                case BIG -> 41;
                case LARGE -> 54;
                case GIGANTIC -> 110;
            };
            assertEquals(expected, faces.size(), cls.name());
            var seen = new HashSet<BlockPos>();
            for (var face : faces) {
                BlockPos p = face.outside();
                assertTrue(seen.add(p), "duplicate neighbour");
                assertFalse(cls.footprint().contains(p.getX(), p.getY(), p.getZ()));
                BlockPos part = p.relative(face.outward().getOpposite());
                assertTrue(GeneratorPartGeometry.containsPart(cls, part.getX(), part.getY(), part.getZ()));
            }
        }
    }

    @Test
    void replacingAMachineRetainsOnlyTheSharedCellsAndRebindsItsWings() {
        for (var old : GeneratorClass.values()) {
            var oldParts = old.footprint().parts();
            for (var next : GeneratorClass.values()) {
                var nextParts = next.footprint().parts();
                assertFalse(GeneratorPartGeometry.containsPart(next, 0, 0, 0));
                int retained = 0, wings = 0;
                for (BlockPos off : oldParts) {
                    int x = off.getX(), y = off.getY(), z = off.getZ();
                    assertFalse(GeneratorPartGeometry.containsPart(null, x, y, z), "ordinary teardown");
                    boolean keep = GeneratorPartGeometry.containsPart(next, x, y, z);
                    assertEquals(nextParts.contains(off), keep, () -> old + " to " + next + " at " + off);
                    if (keep) {
                        retained++;
                        if (GeneratorPartGeometry.wingAt(next, x, y, z) > 0) wings++;
                    }
                }
                assertEquals(Math.min(oldParts.size(), nextParts.size()), retained);
                assertEquals(next == GeneratorClass.GIGANTIC && old.footprint().half() > 0 ? 4 : 0, wings);
            }
        }
    }

    @Test
    void allCasingsLightsAndSpinningPartsFitThePlacedCells() throws IOException {
        for (var cls : GeneratorClass.values()) {
            var variants = read("blockstates/" + cls.blockId()).getAsJsonObject("variants");
            var f = cls.footprint();
            for (int turns = 0; turns < FACINGS.length; turns++) {
                Direction facing = FACINGS[turns];
                for (boolean lit : new boolean[]{true, false}) {
                    String key = "facing=" + facing.getSerializedName() + ",lit=" + lit;
                    checkVariant(variants.getAsJsonObject(key), cls.blockId(), turns);
                }
                checkModel(cls, "", turns, BlockPos.ZERO);
                checkModel(cls, "_lit", turns, BlockPos.ZERO);
                checkModel(cls, "_core", turns, BlockPos.ZERO);
                if (f.half() > 0) checkModel(cls, "_ring", turns, BlockPos.ZERO);
            }
        }
        var variants = read("blockstates/shield_generator_part").getAsJsonObject("variants");
        var cls = GeneratorClass.GIGANTIC;
        for (var anchor : cls.footprint().parts()) {
            int wing = GeneratorPartGeometry.wingAt(cls, anchor.getX(), anchor.getY(), anchor.getZ());
            if (wing == 0) continue;
            for (Direction link : Direction.values()) {
                String key = "facing=" + link.getSerializedName() + ",wing=" + wing;
                checkVariant(variants.getAsJsonObject(key), cls.blockId() + "_wing", wing - 1);
            }
            checkModel(cls, "_wing", wing - 1, anchor);
        }
    }

    private static JsonObject read(String path) throws IOException {
        return JsonParser.parseString(Files.readString(ASSETS.resolve(path + ".json"))).getAsJsonObject();
    }

    private static void checkVariant(JsonObject variant, String id, int turns) {
        assertEquals("create_bulwark:block/" + id, variant.get("model").getAsString());
        assertEquals(turns * 90, variant.has("y") ? variant.get("y").getAsInt() : 0);
    }

    private static void checkModel(GeneratorClass cls, String suffix, int turns, BlockPos anchor) throws IOException {
        String id = cls.blockId() + suffix;
        var f = cls.footprint();
        var boxes = f.single() ? GeneratorShapes.of(cls, FACINGS[turns]).toAabbs()
                : List.of(new AABB(-f.half(), f.minY(), -f.half(), f.half()+1, f.maxY()+1, f.half()+1));
        for (var entry : read("models/block/" + id).getAsJsonArray("elements")) {
            for (int i = 0; i < 8; i++) {
                double[] p = corner(entry.getAsJsonObject(), i);
                if (suffix.equals("_core") || suffix.equals("_ring")) {
                    double r = Math.hypot(p[0] - 8, p[2] - 8);
                    for (int side = 0; side < 4; side++) {
                        assertTrue(inside(boxes, turn(8 + r, p[1], 8, side)), id);
                    }
                } else {
                    p = turn(p[0], p[1], p[2], turns);
                    p[0] += 16 * anchor.getX();
                    p[2] += 16 * anchor.getZ();
                    assertTrue(inside(boxes, p), id + " " + FACINGS[turns] + " " + java.util.Arrays.toString(p));
                }
            }
        }
    }

    private static boolean inside(List<AABB> boxes, double[] p) {
        return boxes.stream().anyMatch(b -> b.inflate(0.00001).contains(p[0]/16, p[1]/16, p[2]/16));
    }

    private static double[] turn(double x, double y, double z, int turns) {
        for (int i = 0; i < turns; i++) {
            double next = 16 - z;
            z = x;
            x = next;
        }
        return new double[]{x, y, z};
    }

    private static double[] corner(JsonObject cube, int bits) {
        double[] p = new double[3];
        for (int i = 0; i < p.length; i++) {
            p[i] = cube.getAsJsonArray((bits & (1 << i)) == 0 ? "from" : "to").get(i).getAsDouble();
        }
        if (cube.has("rotation")) {
            JsonObject rotation = cube.getAsJsonObject("rotation");
            JsonArray origin = rotation.getAsJsonArray("origin");
            int axis = "xyz".indexOf(rotation.get("axis").getAsString());
            assertTrue(axis >= 0);
            int i = (axis + 1) % 3, j = (axis + 2) % 3;
            double u = origin.get(i).getAsDouble(), v = origin.get(j).getAsDouble();
            double a = p[i] - u, b = p[j] - v, angle = Math.toRadians(rotation.get("angle").getAsDouble());
            double c = Math.cos(angle), s = Math.sin(angle);
            double scale = rotation.has("rescale") && rotation.get("rescale").getAsBoolean() ? 1 / c : 1;
            p[i] = u + (a * c - b * s) * scale;
            p[j] = v + (a * s + b * c) * scale;
        }
        return p;
    }
}
