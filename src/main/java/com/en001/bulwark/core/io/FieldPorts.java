package com.en001.bulwark.core.io;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.energy.EmergencyRacks;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.HeatBand;
import com.en001.bulwark.core.SectorModel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.Arrays;

public final class FieldPorts {
    private static final int RESCAN_GAP_TICKS = 10;

    private final CoreAssembly field;
    private final int[] value = new int[IoChannel.values().length];
    private final long[] at = new long[value.length];
    private long lastRescan = Long.MIN_VALUE / 2;

    public FieldPorts(CoreAssembly field) {
        this.field = field;
        Arrays.fill(at, Long.MIN_VALUE);
    }

    public int get(ServerLevel level, BlockPos core, IoChannel channel) {
        long now = level.getGameTime();
        int i = channel.ordinal();
        if (at[i] != now) {
            at[i] = now;
            value[i] = channel.input() ? 0 : work(level, core, channel, now);
        }
        return value[i];
    }

    public void rescan(long now) {
        if (now - lastRescan >= RESCAN_GAP_TICKS || now < lastRescan) {
            lastRescan = now;
            field.forceRescan();
        }
    }

    private int work(ServerLevel level, BlockPos core, IoChannel channel, long now) {
        CoreAssembly a = field;
        return switch (channel) {
            case THREAT_DISTANCE -> FieldIo.threatDistance(a.nearestHostileDistance(level), BulwarkConfig.get(BulwarkConfig.THREAT_RANGE));
            case SECTORS_OPEN, WEAKEST_SECTOR, THREAT_SIDE -> sector(a, channel);
            case HOSTILE -> a.hostileDetected(level) ? 15 : 0;
            case ENERGY -> a.feCapacity() > 0 ? FieldIo.clamp15(a.feStored() / a.feCapacity() * 15.0) : 0;
            case STARVED -> a.energyRule() && a.state().projecting() && a.energyActualPaid() < 0.999 ? 15 : 0;
            case OVERHEAT -> a.band().ordinal() >= HeatBand.HOT.ordinal() ? 15 : 0;
            case PERK -> FieldIo.atLeastOne(a.perkShown(now));
            case CELLS -> {
                int[] c = EmergencyRacks.cells(level, core, now);
                yield c[1] == 0 ? 0 : FieldIo.atLeastOne((double) c[0] / c[1]);
            }
            case FALLING -> FieldIo.falling(a.secondsToFall());
            default -> FieldIo.output(channel, new FieldIo.Status(a.state(), a.hasPool(), a.integrityFraction(), a.temperature(),
                    BulwarkConfig.get(BulwarkConfig.AMBIENT_C), BulwarkConfig.get(BulwarkConfig.BAND_MELTDOWN), a.fcStored(), a.fcCapacity(),
                    false, a.ticksSinceHit(now) < FieldIo.HIT_HOLD_TICKS));
        };
    }

    private static int sector(CoreAssembly a, IoChannel channel) {
        int open = a.gateMask();
        double weakest = a.integrityFraction();
        if (a.sectorMode()) {
            SectorModel s = a.sectors();
            open |= s.downMask();
            weakest = 1;
            for (int i = 0; i < SectorModel.COUNT; i++) {
                if ((open & (1 << i)) == 0) {
                    weakest = Math.min(weakest, s.fill(i));
                }
            }
        }
        return FieldIo.sectorOutput(channel, Integer.bitCount(open), weakest, a.focusSector());
    }
}
