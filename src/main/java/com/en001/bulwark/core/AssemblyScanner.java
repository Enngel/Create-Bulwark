package com.en001.bulwark.core;

import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.module.ModuleType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class AssemblyScanner {
    public record Result(Map<ModuleType, Integer> counts, List<BlockPos> buses, List<BlockPos> dynamos, List<BlockPos> capacitors,
                         List<BlockPos> interfaces, List<BlockPos> relays, String frequency, BlockPos projector, BlockPos lens, int radiatorFaces,
                         int total, boolean overCapacity, List<BlockPos> sensors, BlockPos foreignCore, int foreign,
                         BlockPos distributor, BlockPos table, int slotsUsed, int slotLimit, List<IgnoredModule> ignored,
                         java.util.Map<BlockPos, Integer> depths, Map<ModuleType, Double> healths, List<BlockPos> otherCores) {
        public double health(ModuleType t) {
            return healths == null ? count(t) : healths.getOrDefault(t, (double) count(t));
        }

        public int depth(BlockPos pos) {
            return depths == null ? 0 : depths.getOrDefault(pos, 0);
        }

        public int count(ModuleType t) {
            return counts.getOrDefault(t, 0);
        }
    }

    public record IgnoredModule(ModuleType type, BlockPos pos, ModuleSelector.Reason reason) {
    }

    private AssemblyScanner() {
    }

    public static Result scan(ServerLevel level, BlockPos core, long now, int maxBus, int maxModules) {
        return scan(level, core, now, maxBus, maxModules, com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.REGEN_MAX_COILS));
    }

    public static final int CLAIM_NEAREST = 0, CLAIM_ALL = 1, CLAIM_NONE = 2;

    public static Result scan(ServerLevel level, BlockPos core, long now, int maxBus, int maxModules, int maxCoils) {
        return scan(level, core, now, maxBus, maxModules, maxCoils, CLAIM_NEAREST);
    }

    public static Result scan(ServerLevel level, BlockPos core, long now, int maxBus, int maxModules, int maxCoils, int claimMode) {
        return scan(level, core, now, maxBus, maxModules, maxCoils, claimMode, java.util.Set.of());
    }

    public static Result scan(ServerLevel level, BlockPos core, long now, int maxBus, int maxModules, int maxCoils, int claimMode,
                              java.util.Set<ModuleType> slotFree) {
        Map<ModuleType, Integer> counts = new EnumMap<>(ModuleType.class);
        List<BlockPos> dynamos = new ArrayList<>();
        List<BlockPos> buses = new ArrayList<>();
        List<BlockPos> capacitors = new ArrayList<>();
        List<BlockPos> interfaces = new ArrayList<>();
        List<BlockPos> relays = new ArrayList<>();
        List<BlockPos> sensors = new ArrayList<>();
        String frequency = null;
        BlockPos projector = null;
        BlockPos lens = null;
        BlockPos table = null;
        BlockPos distributor = null;
        int finFaces = 0;
        BlockPos foreignCore = null;
        int foreign = 0;

        AssemblyTopology.Result topology = AssemblyTopology.scan(level, core, maxBus);
        List<ModuleSelector.Candidate> candidates = new ArrayList<>();
        List<BlockPos> positions = new ArrayList<>();
        List<BulwarkModule> modules = new ArrayList<>();
        List<BlockEntity> entities = new ArrayList<>();
        java.util.Map<BlockPos, Integer> depths = new java.util.HashMap<>();
        Map<ModuleType, Double> healths = new EnumMap<>(ModuleType.class);
        for (AssemblyTopology.Visit visit : topology.visits()) {
            BlockPos n = visit.pos();
            if (visit.kind() == AssemblyTopology.Kind.MODULE) {
                depths.putIfAbsent(n.immutable(), visit.depth());
            }
            if (visit.kind() == AssemblyTopology.Kind.BUS) {
                if (visit.busAccepted()) {
                    buses.add(n);
                    FieldEnergy.noteBus(level, n, core, now);
                }
                continue;
            }
            BlockEntity be = level.getBlockEntity(n);
            if (!(be instanceof BulwarkModule module)) {
                continue;
            }
            ModuleType type = module.bulwark$type();
            if (type == null) {
                continue;
            }
            int claimDepth = claimMode == CLAIM_ALL ? -1 : depths.getOrDefault(n.immutable(), 0);
            candidates.add(new ModuleSelector.Candidate(type, positions.size(),
                    claimMode == CLAIM_NONE || !module.bulwark$canClaim(core, now, claimDepth)));
            positions.add(n.immutable());
            modules.add(module);
            entities.add(be);
        }
        ModuleSelector.Selection sel = ModuleSelector.select(candidates, maxModules, maxCoils, slotFree);
        List<IgnoredModule> ignored = new ArrayList<>();
        for (ModuleSelector.Ignored i : sel.ignored()) {
            int idx = (int) i.key();
            ignored.add(new IgnoredModule(i.type(), positions.get(idx), i.reason()));
            if (i.reason() == ModuleSelector.Reason.FOREIGN) {
                foreign++;
                BlockPos other = modules.get(idx).bulwark$core();
                if (foreignCore == null && other != null) {
                    foreignCore = other.immutable();
                }
            }
        }
        int total = 0;
        for (ModuleSelector.Candidate c : sel.accepted()) {
            int idx = (int) c.key();
            BlockPos n = positions.get(idx);
            BulwarkModule module = modules.get(idx);
            BlockEntity be = entities.get(idx);
            if (!module.bulwark$claim(core, now, claimMode == CLAIM_ALL ? -1 : depths.getOrDefault(n, 0))) {
                foreign++;
                continue;
            }
            ModuleType type = c.type();
            total++;
            counts.merge(type, 1, Integer::sum);
            double health = module.bulwark$health();
            healths.merge(type, health, Double::sum);
            switch (type) {
                case FIELD_DYNAMO -> dynamos.add(n);
                case FLYWHEEL_CAPACITOR -> capacitors.add(n);
                case SIGNAL_INTERFACE -> interfaces.add(n);
                case THREAT_RELAY -> relays.add(n);
                case IMPACT_SENSOR -> sensors.add(n);
                case PATTERN_PROJECTOR -> projector = n;
                case SHAPE_LENS -> lens = n;
                case ARCHITECT_TABLE -> table = n;
                case FREQUENCY_MODULATOR -> {
                    if (be instanceof com.en001.bulwark.content.module.FrequencyModulatorBlockEntity f) {
                        frequency = f.frequencyKey();
                    }
                }
                case RADIATOR_FINS -> {
                    if (finFaces >= com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.MAX_FIN_FACES)) {
                        ignored.add(new IgnoredModule(type, n, ModuleSelector.Reason.SURPLUS_FIN));
                    }
                    finFaces += (int) Math.round(exposedFaces(level, n) * health);
                }
                case SECTOR_DISTRIBUTOR -> distributor = n;
                default -> {
                }
            }
        }
        boolean over = topology.overCapacity() || sel.overLimit();
        return new Result(counts, buses, dynamos, capacitors, interfaces, relays, frequency == null ? "" : frequency,
                projector, lens, finFaces, total, over, sensors, foreignCore, foreign, distributor, table,
                sel.used(), sel.limit(), List.copyOf(ignored), java.util.Map.copyOf(depths), Map.copyOf(healths), topology.cores());
    }

    private static int exposedFaces(ServerLevel level, BlockPos pos) {
        int n = 0;
        for (Direction d : Direction.values()) {
            BlockState s = level.getBlockState(pos.relative(d));
            if (s.isAir() || !s.isSolidRender(level, pos.relative(d))) {
                n++;
            }
        }
        return n;
    }
}
