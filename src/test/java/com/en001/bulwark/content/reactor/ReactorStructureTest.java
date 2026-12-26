package com.en001.bulwark.content.reactor;

import com.en001.bulwark.content.reactor.ReactorStructure.Part;
import com.en001.bulwark.content.reactor.ReactorStructure.Problem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ReactorStructureTest {
    private static final BlockPos CONSOLE = new BlockPos(5, 70, -9);

    private static Map<BlockPos, Part> vessel(Direction facing, int stages) {
        Map<BlockPos, Part> m = new HashMap<>();
        BlockPos axis = ReactorStructure.axis(CONSOLE, facing);
        for (BlockPos p : BlockPos.betweenClosed(axis.offset(-1, -1, -1), axis.offset(1, stages, 1))) {
            m.put(p.immutable(), ReactorStructure.wanted(CONSOLE, axis, stages, p));
        }
        return m;
    }

    private static ReactorStructure.Result check(Map<BlockPos, Part> m, Direction facing) {
        return ReactorStructure.check(CONSOLE, facing, p -> m.getOrDefault(p, Part.OTHER));
    }

    @Test
    void completeVesselsFormInEveryDirectionAndSize() {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int n = 1; n <= 3; n++) {
                Map<BlockPos, Part> m = vessel(d, n);
                assertEquals(9 * (n + 2), m.size());
                ReactorStructure.Result r = check(m, d);
                assertTrue(r.complete(), d + " " + n + " " + r);
                assertEquals(n, r.stages());
                assertFalse(check(m, d.getOpposite()).complete(), "a console that faces inward forms nothing");
            }
        }
    }

    @Test
    void anyMissingBlockUnformsAndIsNamed() {
        for (int n = 1; n <= 3; n++) {
            Map<BlockPos, Part> whole = vessel(Direction.NORTH, n);
            BlockPos axis = ReactorStructure.axis(CONSOLE, Direction.NORTH);
            for (BlockPos p : whole.keySet()) {
                if (p.equals(CONSOLE)) {
                    continue;
                }
                Map<BlockPos, Part> m = new HashMap<>(whole);
                m.remove(p);
                ReactorStructure.Result r = check(m, Direction.NORTH);
                assertFalse(r.complete(), n + " without " + p);
                assertNotNull(r.at());
                if (whole.get(p) == Part.CASING) {
                    assertEquals(new ReactorStructure.Result(Problem.NEEDS_CASING, p, n, 1), r);
                } else if (p.equals(axis)) {
                    assertEquals(Problem.NEEDS_CHANNEL, r.problem());
                }
            }
        }
    }

    @Test
    void aFourthChannelIsNoVessel() {
        Map<BlockPos, Part> m = vessel(Direction.EAST, 3);
        m.put(ReactorStructure.axis(CONSOLE, Direction.EAST).above(3), Part.CHANNEL);
        assertEquals(Problem.NEEDS_DRIVE, check(m, Direction.EAST).problem());
    }

    @Test
    void oneConsoleOnly() {
        Map<BlockPos, Part> m = vessel(Direction.SOUTH, 2);
        BlockPos other = ReactorStructure.axis(CONSOLE, Direction.SOUTH).north();
        m.put(other, Part.CONSOLE);
        assertEquals(new ReactorStructure.Result(Problem.SECOND_CONSOLE, other, 2, 1), check(m, Direction.SOUTH));
    }

    @Test
    void anUnloadedChunkIsNotABrokenVessel() {
        Map<BlockPos, Part> m = vessel(Direction.WEST, 3);
        BlockPos axis = ReactorStructure.axis(CONSOLE, Direction.WEST);
        for (BlockPos p : new BlockPos[]{axis, axis.above(3), axis.offset(1, -1, 1), axis.offset(1, 3, -1)}) {
            Map<BlockPos, Part> cut = new HashMap<>(m);
            cut.put(p, Part.UNLOADED);
            assertEquals(Problem.UNLOADED, check(cut, Direction.WEST).problem(), "at " + p);
        }
    }

    @Test
    void machinesFitOnTheShellAndFaceOutward() {
        BlockPos axis = BlockPos.ZERO;
        for (int n = 1; n <= 3; n++) {
            Set<BlockPos> seen = new HashSet<>();
            for (ReactorStructure.Mount m : ReactorStructure.mounts(axis, n)) {
                assertTrue(seen.add(m.pos()), "one machine per place");
                BlockPos behind = m.pos().relative(m.out().getOpposite());
                assertEquals(1, Math.max(Math.abs(behind.getX()), Math.abs(behind.getZ())), "it stands on the shell");
                assertEquals(2, Math.max(Math.abs(m.pos().getX()), Math.abs(m.pos().getZ())), "outside it");
            }
            assertEquals(12 * (n + 2), seen.size());
        }
    }

    @Test
    void cellsTurnWithAContraption() {
        for (ReactorCell c : ReactorCell.values()) {
            for (Rotation r : Rotation.values()) {
                ReactorCell t = c.rotate(r);
                assertEquals(new BlockPos(c.dx, 0, c.dz).rotate(r), new BlockPos(t.dx, 0, t.dz), c + " " + r);
                assertEquals(c == ReactorCell.NONE, t == ReactorCell.NONE);
            }
            assertEquals(new BlockPos(c.dx, 0, -c.dz), new BlockPos(c.mirror(Mirror.LEFT_RIGHT).dx, 0, c.mirror(Mirror.LEFT_RIGHT).dz));
            assertEquals(new BlockPos(-c.dx, 0, c.dz), new BlockPos(c.mirror(Mirror.FRONT_BACK).dx, 0, c.mirror(Mirror.FRONT_BACK).dz));
        }
        assertTrue(ReactorCell.NORTH_WEST.outer(Direction.NORTH) && ReactorCell.NORTH_WEST.outer(Direction.WEST));
        assertFalse(ReactorCell.NORTH_WEST.outer(Direction.SOUTH) || ReactorCell.NORTH.outer(Direction.EAST) || ReactorCell.CENTER.outer(Direction.UP));
    }
}
