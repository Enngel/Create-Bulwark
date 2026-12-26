package com.en001.bulwark.compat.cc;

import com.en001.bulwark.content.energy.EmergencyRackBlockEntity;
import com.en001.bulwark.content.energy.EmergencyRacks;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.SectorModel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

final class FieldReadings {
    private FieldReadings() {
    }

    static Map<String, Object> status(CoreAssembly a, ServerLevel level, BlockPos core, boolean mayControl) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("connected", a != null);
        m.put("canControl", mayControl);
        if (a == null) {
            m.put("state", "disconnected");
            m.put("online", false);
            return m;
        }
        long now = level.getGameTime();
        m.put("linked", a.linked());
        m.put("state", name(a.state()));
        m.put("online", a.state().projecting());
        m.put("integrity", a.integrity());
        m.put("maxIntegrity", a.maxIntegrity());
        m.put("integrityPercent", a.integrityFraction() * 100.0);
        m.put("lockout", a.lockoutRemaining() / 20.0);
        m.put("shieldType", a.shape().typeId());
        m.put("style", a.styleId());
        m.put("size", a.shape().sizeScale());
        m.put("perk", perk(a));
        m.put("perkLevel", a.perkShown(now));
        m.put("protocol", a.protocol().id());
        m.put("activeProtocol", a.protocolNow().id());
        m.put("temperature", a.temperature());
        m.put("heatBand", name(a.band()));
        m.put("pulse", a.fcStored());
        m.put("pulseCapacity", a.fcCapacity());
        m.put("pulseIncome", a.fcIncome() * 20.0);
        m.put("power", a.power());
        m.put("energy", a.feStored());
        m.put("energyCapacity", a.feCapacity());
        m.put("energyUse", a.drawPerTick());
        m.put("energyInput", a.intakeAvg());
        m.put("energyPaid", a.energyActualPaid());
        double reserve = a.reserveSeconds();
        if (Double.isFinite(reserve)) {
            m.put("energyReserve", reserve);
        }
        sight(m, "secondsToFall", a.secondsToFall());
        sight(m, "secondsToOverheat", a.secondsToOverheat());
        int[] cells = EmergencyRacks.cells(level, core, now);
        m.put("cells", cells[0]);
        m.put("cellSlots", cells[1]);
        m.put("hits", a.hits());
        m.put("collapses", a.totalCollapses());
        m.put("sinceHit", Math.max(0, a.ticksSinceHit(now)) / 20.0);
        boolean hostile = a.hostileDetected(level);
        m.put("hostile", hostile);
        double distance = hostile ? a.nearestHostileDistance(level) : -1;
        if (distance >= 0 && Double.isFinite(distance)) {
            m.put("hostileDistance", distance);
        }
        m.put("openSides", sides(openMask(a)));
        m.put("modules", a.moduleCount());
        return m;
    }

    private static void sight(Map<String, Object> m, String key, double seconds) {
        if (seconds >= 0 && Double.isFinite(seconds)) {
            m.put(key, seconds);
        }
    }

    static List<Map<String, Object>> cells(BlockPos core, ServerLevel level) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (EmergencyRackBlockEntity r : EmergencyRacks.of(level, core, level.getGameTime())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("mode", name(r.mode()));
            m.put("linked", r.remote());
            Map<Integer, Object> charge = new LinkedHashMap<>();
            for (int i = 0; i < EmergencyRackBlockEntity.SLOTS; i++) {
                if (r.has(i)) {
                    charge.put(i + 1, (double) r.fill(i));
                }
            }
            m.put("charge", charge);
            out.add(m);
        }
        return out;
    }

    static Map<String, Object> modules(CoreAssembly a) {
        Map<String, Object> out = new TreeMap<>();
        a.moduleCounts().forEach((type, n) -> out.put(name(type), n));
        return out;
    }

    static String name(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    static String perk(CoreAssembly a) {
        var perk = a.shape().perk();
        return perk == null ? "" : perk.id();
    }

    static int openMask(CoreAssembly a) {
        return a.gateMask() | (a.sectorMode() ? a.sectors().downMask() : 0);
    }

    static List<String> sides(int mask) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < SectorModel.COUNT; i++) {
            if ((mask & 1 << i) != 0) {
                out.add(side(i));
            }
        }
        return out;
    }

    static String side(int i) {
        return SectorModel.IDS[i];
    }

    static int side(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        for (int i = 0; i < SectorModel.COUNT; i++) {
            if (SectorModel.IDS[i].equals(n)) {
                return i;
            }
        }
        return n.equals("top") ? 4 : n.equals("bottom") ? 5 : -1;
    }
}
