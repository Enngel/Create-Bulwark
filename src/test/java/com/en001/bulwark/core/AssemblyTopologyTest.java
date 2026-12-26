package com.en001.bulwark.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssemblyTopologyTest {
    @Test
    void followsOnlyConnectedBusesAndKeepsAdjacentCandidatesInDiscoveryOrder() {
        BlockPos core = BlockPos.ZERO;
        BlockPos firstBus = core.relative(Direction.EAST);
        BlockPos secondBus = firstBus.relative(Direction.EAST);
        BlockPos module = firstBus.relative(Direction.UP);
        Set<BlockPos> loaded = Set.of(firstBus, secondBus, module, core.relative(Direction.UP));
        Set<BlockPos> buses = Set.of(firstBus, secondBus);

        AssemblyTopology.Result result = AssemblyTopology.scan(core, 4, loaded::contains,
                pos -> buses.contains(pos) ? AssemblyTopology.Kind.BUS
                        : pos.equals(module) ? AssemblyTopology.Kind.MODULE : AssemblyTopology.Kind.OTHER);

        assertEquals(Set.of(firstBus, secondBus), Set.copyOf(result.buses()));
        assertTrue(result.visits().stream().anyMatch(v -> v.pos().equals(module) && v.kind() == AssemblyTopology.Kind.MODULE));
        assertFalse(result.overCapacity());
    }

    @Test
    void findsOtherCoresThroughTheBusAndGivesBusDepth() {
        BlockPos core = BlockPos.ZERO;
        BlockPos b1 = core.relative(Direction.EAST);
        BlockPos b2 = b1.relative(Direction.EAST);
        BlockPos other = b2.relative(Direction.EAST);
        BlockPos module = b2.relative(Direction.UP);
        BlockPos besideCore = core.relative(Direction.WEST);
        Set<BlockPos> loaded = Set.of(b1, b2, other, module, besideCore);
        AssemblyTopology.Result result = AssemblyTopology.scan(core, 8, loaded::contains,
                pos -> pos.equals(b1) || pos.equals(b2) ? AssemblyTopology.Kind.BUS
                        : pos.equals(module) ? AssemblyTopology.Kind.MODULE
                        : pos.equals(other) || pos.equals(besideCore) ? AssemblyTopology.Kind.CORE : AssemblyTopology.Kind.OTHER);
        assertEquals(java.util.List.of(other), result.cores());
        assertTrue(result.visits().stream().anyMatch(v -> v.pos().equals(module) && v.depth() == 2));
    }

    @Test
    void doesNotTraversePastBusCapacity() {
        BlockPos core = BlockPos.ZERO;
        BlockPos firstBus = core.relative(Direction.EAST);
        BlockPos rejectedBus = firstBus.relative(Direction.EAST);
        BlockPos beyond = rejectedBus.relative(Direction.EAST);
        Set<BlockPos> loaded = Set.of(firstBus, rejectedBus, beyond);
        Set<BlockPos> buses = Set.of(firstBus, rejectedBus);

        AssemblyTopology.Result result = AssemblyTopology.scan(core, 1, loaded::contains,
                pos -> buses.contains(pos) ? AssemblyTopology.Kind.BUS
                        : pos.equals(beyond) ? AssemblyTopology.Kind.MODULE : AssemblyTopology.Kind.OTHER);

        assertEquals(java.util.List.of(firstBus), result.buses());
        assertTrue(result.overCapacity());
        assertTrue(result.visits().stream().anyMatch(v -> v.pos().equals(rejectedBus)
                && v.kind() == AssemblyTopology.Kind.BUS && !v.busAccepted()));
        assertFalse(result.visits().stream().anyMatch(v -> v.pos().equals(beyond)));
    }

    @Test
    void ignoresUnloadedNeighbors() {
        BlockPos core = BlockPos.ZERO;
        BlockPos unloaded = core.relative(Direction.UP);

        AssemblyTopology.Result result = AssemblyTopology.scan(core, 4, pos -> !pos.equals(unloaded), pos -> AssemblyTopology.Kind.OTHER);

        assertFalse(result.visits().stream().anyMatch(v -> v.pos().equals(unloaded)));
    }
}
