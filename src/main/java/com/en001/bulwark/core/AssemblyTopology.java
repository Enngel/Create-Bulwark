package com.en001.bulwark.core;

import com.en001.bulwark.content.bus.FieldBusBlock;
import com.en001.bulwark.content.module.BulwarkModuleBlockProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

final class AssemblyTopology {
    enum Kind {
        BUS, MODULE, OTHER, CORE, PART
    }

    record Visit(BlockPos pos, Kind kind, boolean busAccepted, int depth) {
        Visit(BlockPos pos, Kind kind, boolean busAccepted) {
            this(pos, kind, busAccepted, 0);
        }
    }

    record Result(List<Visit> visits, List<BlockPos> buses, boolean overCapacity, List<BlockPos> cores) {
        Result {
            visits = List.copyOf(visits);
            buses = List.copyOf(buses);
            cores = cores == null ? List.of() : List.copyOf(cores);
        }

        Result(List<Visit> visits, List<BlockPos> buses, boolean overCapacity) {
            this(visits, buses, overCapacity, List.of());
        }
    }

    private AssemblyTopology() {
    }

    private static boolean standsAlone(net.minecraft.world.level.block.entity.BlockEntity be) {
        return be instanceof GeneratorClass.Source s && s.bulwark$generatorClass() != null && !s.bulwark$generatorClass().joinsBus();
    }

    static Result scan(ServerLevel level, BlockPos core, int maxBus) {
        if (standsAlone(level.getBlockEntity(core))) {
            return new Result(List.of(), List.of(), false);
        }
        return scan(core, maxBus, level::isLoaded, pos -> {
            var block = level.getBlockState(pos).getBlock();
            if (block instanceof FieldBusBlock) {
                return Kind.BUS;
            }
            if (block instanceof com.en001.bulwark.content.generator.GeneratorPartBlock) {
                BlockPos main = com.en001.bulwark.content.generator.GeneratorPartBlock.mainOf(level, pos);
                return main == null ? Kind.OTHER : main.equals(core) ? Kind.PART : Kind.CORE;
            }
            var be = level.getBlockEntity(pos);
            if (be instanceof com.en001.bulwark.core.BulwarkCoreHolder) {
                return standsAlone(be) ? Kind.OTHER : Kind.CORE;
            }
            return block instanceof BulwarkModuleBlockProvider ? Kind.MODULE : Kind.OTHER;
        }, pos -> {
            BlockPos main = com.en001.bulwark.content.generator.GeneratorPartBlock.resolve(level, pos);
            return main == null ? pos : main;
        });
    }

    static Result scan(BlockPos core, int maxBus, Predicate<BlockPos> loaded, Function<BlockPos, Kind> kindAt) {
        return scan(core, maxBus, loaded, kindAt, Function.identity());
    }

    static Result scan(BlockPos core, int maxBus, Predicate<BlockPos> loaded, Function<BlockPos, Kind> kindAt,
                       Function<BlockPos, BlockPos> coreAt) {
        Set<BlockPos> seen = new HashSet<>();
        java.util.Map<BlockPos, Integer> depth = new java.util.HashMap<>();
        depth.put(core, 0);
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        List<Visit> visits = new ArrayList<>();
        List<BlockPos> buses = new ArrayList<>();
        List<BlockPos> cores = new ArrayList<>();
        queue.add(core);
        seen.add(core);
        boolean overCapacity = false;

        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            int d = depth.getOrDefault(at, 0);
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = at.relative(direction);
                if (!seen.add(neighbor) || !loaded.test(neighbor)) {
                    continue;
                }
                Kind kind = kindAt.apply(neighbor);
                if (kind == Kind.BUS) {
                    boolean accepted = buses.size() < maxBus;
                    visits.add(new Visit(neighbor.immutable(), Kind.BUS, accepted, d + 1));
                    if (accepted) {
                        buses.add(neighbor.immutable());
                        depth.put(neighbor.immutable(), d + 1);
                        queue.add(neighbor);
                    } else {
                        overCapacity = true;
                    }
                } else if (kind == Kind.MODULE) {
                    visits.add(new Visit(neighbor.immutable(), Kind.MODULE, false, d));
                } else if (kind == Kind.PART && depth.getOrDefault(at, 0) == 0 && !buses.contains(at)) {
                    depth.put(neighbor.immutable(), 0);
                    queue.add(neighbor);
                } else if (kind == Kind.CORE && !at.equals(core) && !isPartOrCore(at, core, depth, buses)) {
                    BlockPos other = coreAt.apply(neighbor).immutable();
                    if (!cores.contains(other)) {
                        cores.add(other);
                    }
                }
            }
        }
        return new Result(visits, buses, overCapacity, cores);
    }

    private static boolean isPartOrCore(BlockPos at, BlockPos core, java.util.Map<BlockPos, Integer> depth, List<BlockPos> buses) {
        return at.equals(core) || (depth.getOrDefault(at, -1) == 0 && !buses.contains(at));
    }
}
