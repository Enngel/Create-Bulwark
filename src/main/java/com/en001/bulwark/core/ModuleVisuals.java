package com.en001.bulwark.core;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.module.BulwarkModuleBlock;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.module.IntegrityMatrixBlock;
import com.en001.bulwark.content.module.LampModuleBlock;
import com.en001.bulwark.content.module.LampStatus;
import com.en001.bulwark.content.module.RegeneratorCoilBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class ModuleVisuals {
    private static final int RESCAN_TICKS = 100;
    private static final int MIN_GAP_TICKS = 10;
    private static final Map<CoreAssembly, Tracker> TRACKERS = new WeakHashMap<>();

    private static final class Tracker {
        final List<BlockPos> modules = new ArrayList<>();
        long nextScan = Long.MIN_VALUE;
        long lastApply = Long.MIN_VALUE / 2;
        int moduleCount = -1;
        LampStatus lamp;
        int bars = -1;
        int heat = -1;
    }

    private ModuleVisuals() {
    }

    public static void update(ServerLevel level, BlockPos core, CoreAssembly a) {
        long now = level.getGameTime();
        Tracker t = TRACKERS.computeIfAbsent(a, k -> new Tracker());
        LampStatus lamp = LampStatus.of(a.state(), a.linked());
        int bars = ModuleDisplay.bars(a.integrityFraction(), a.hasPool());
        int heat = a.linked() ? ModuleDisplay.heat(a.band()) : 0;

        boolean rescan = now >= t.nextScan || a.moduleCount() != t.moduleCount;
        boolean lampChanged = lamp != t.lamp;
        boolean otherChanged = bars != t.bars || heat != t.heat;
        if (!rescan && !lampChanged && !(otherChanged && now - t.lastApply >= MIN_GAP_TICKS)) {
            return;
        }
        if (rescan) {
            List<BlockPos> old = new ArrayList<>(t.modules);
            scan(level, core, t.modules);
            t.nextScan = now + RESCAN_TICKS;
            t.moduleCount = a.moduleCount();
            for (BlockPos p : old) {
                if (!t.modules.contains(p)) {
                    rest(level, p, core);
                }
            }
        }
        t.lamp = lamp;
        t.bars = bars;
        t.heat = heat;
        t.lastApply = now;
        for (BlockPos p : t.modules) {
            apply(level, p, lamp, bars, heat, rescan);
        }
    }

    private static void apply(ServerLevel level, BlockPos p, LampStatus lamp, int bars, int heat, boolean arm) {
        if (!level.isLoaded(p)) {
            return;
        }
        BlockState s = level.getBlockState(p);
        if (!(s.getBlock() instanceof BulwarkModuleBlock block)) {
            return;
        }
        BlockState want = s;
        if (s.hasProperty(LampModuleBlock.STATUS)) {
            want = want.setValue(LampModuleBlock.STATUS, lamp);
        }
        if (s.hasProperty(IntegrityMatrixBlock.BARS)) {
            want = want.setValue(IntegrityMatrixBlock.BARS, bars);
        }
        if (s.hasProperty(RegeneratorCoilBlock.HEAT)) {
            want = want.setValue(RegeneratorCoilBlock.HEAT, heat);
        }
        if (want != s) {
            level.setBlock(p, want, Block.UPDATE_CLIENTS);
            arm = true;
        }
        if (arm && block.restingState(want) != want && !level.getBlockTicks().hasScheduledTick(p, block)) {
            level.scheduleTick(p, block, BulwarkModuleBlock.WATCH_TICKS);
        }
    }

    private static void rest(ServerLevel level, BlockPos p, BlockPos core) {
        if (!level.isLoaded(p)) {
            return;
        }
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof BulwarkModuleBlock block && level.getBlockEntity(p) instanceof BulwarkModule be
                && (be.bulwark$core() == null || be.bulwark$core().equals(core))) {
            BlockState r = block.restingState(s);
            if (r != s) {
                level.setBlock(p, r, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void scan(ServerLevel level, BlockPos core, List<BlockPos> out) {
        out.clear();
        int maxBus = BulwarkConfig.get(BulwarkConfig.MAX_BUS);
        int maxModules = BulwarkConfig.get(BulwarkConfig.MAX_MODULES);
        AssemblyTopology.Result topology = AssemblyTopology.scan(level, core, maxBus);
        int modules = 0;
        for (AssemblyTopology.Visit visit : topology.visits()) {
            if (visit.kind() == AssemblyTopology.Kind.BUS) {
                continue;
            }
            BlockPos n = visit.pos();
            BlockState s = level.getBlockState(n);
            if (!(s.getBlock() instanceof BulwarkModuleBlock block) || modules >= maxModules) {
                continue;
            }
            if (level.getBlockEntity(n) instanceof BulwarkModule be && core.equals(be.bulwark$core())) {
                modules++;
                if (block.restingState(s) != s || hasDisplay(s)) {
                    out.add(n.immutable());
                }
            }
        }
    }

    private static boolean hasDisplay(BlockState s) {
        return s.hasProperty(LampModuleBlock.STATUS) || s.hasProperty(RegeneratorCoilBlock.HEAT);
    }
}
