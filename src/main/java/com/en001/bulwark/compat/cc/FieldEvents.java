package com.en001.bulwark.compat.cc;

import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.HeatBand;
import com.en001.bulwark.core.SectorModel;
import com.en001.bulwark.core.io.ComputerAccess;
import com.en001.bulwark.core.io.FieldIo;
import com.en001.bulwark.core.io.FieldSignals;
import dan200.computercraft.api.peripheral.AttachedComputerSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

final class FieldEvents {
    private static final int HIT_GAP = 4;
    private static final int ACCESS_GAP = 20;

    private record Seen(CoreState state, HeatBand band, boolean hostile, boolean low, String perk, boolean perkOn, int open, int collapses) {
    }

    private static final class Hits {
        double damage;
        int count;
        int side = -1;
    }

    private final AttachedComputerSet computers;
    private final Map<String, Hits> hits = new LinkedHashMap<>();
    private final Map<Integer, Boolean> access = new HashMap<>();
    private Seen seen;
    private Boolean connected;
    private String reason = "";
    private long nextHits;
    private long nextAccess;

    FieldEvents(AttachedComputerSet computers) {
        this.computers = computers;
    }

    void hear(CoreAssembly a, FieldSignals.Signal s) {
        switch (s.kind()) {
            case HIT -> {
                Hits h = hits.computeIfAbsent(s.cause(), k -> new Hits());
                h.damage += s.amount();
                h.count += s.count();
                if (s.at() != null) {
                    h.side = a.sectorAt(s.at());
                }
            }
            case COLLAPSE -> reason = s.cause();
            case RESCUED -> send("bulwark_rescued", s.cause(), s.amount());
            case PROTOCOL -> send("bulwark_protocol", s.cause());
            default -> {
            }
        }
    }

    void poll(CoreAssembly a, BlockEntity core, ServerLevel level) {
        long now = level.getGameTime();
        boolean here = a != null;
        if (connected != null && connected != here) {
            send("bulwark_connected", here);
        }
        connected = here;
        if (!here) {
            seen = null;
            hits.clear();
            return;
        }
        if (!hits.isEmpty() && now >= nextHits) {
            nextHits = now + HIT_GAP;
            hits.forEach((type, h) -> send("bulwark_hit", type, h.damage, h.count, h.side < 0 || h.side >= SectorModel.COUNT ? null : FieldReadings.side(h.side)));
            hits.clear();
        }
        Seen was = seen;
        String perk = FieldReadings.perk(a);
        double store = a.feCapacity();
        Seen is = new Seen(a.state(), a.band(), a.hostileDetected(level),
                a.energyRule() && store > 0 && FieldIo.low(was != null && was.low(), a.feStored() / store), perk,
                !perk.isEmpty() && a.perkShown(now) > 0, FieldReadings.openMask(a), a.totalCollapses());
        seen = is;
        if (was != null && !was.equals(is)) {
            tell(a, was, is, store);
        }
        if (core != null && now >= nextAccess) {
            nextAccess = now + ACCESS_GAP;
            computers.forEach(c -> {
                boolean may = ComputerAccess.allowed(core, c.getID());
                Boolean before = access.put(c.getID(), may);
                if (before != null && before != may) {
                    c.queueEvent("bulwark_access", c.getAttachmentName(), may);
                }
            });
        }
    }

    private void tell(CoreAssembly a, Seen was, Seen is, double store) {
        if (is.state() != was.state()) {
            send("bulwark_state", FieldReadings.name(is.state()), FieldReadings.name(was.state()));
            if (is.state().projecting() != was.state().projecting()) {
                send("bulwark_online", is.state().projecting());
            }
        }
        if (is.collapses() > was.collapses()) {
            send("bulwark_collapse", is.collapses(), reason);
        }
        if (is.hostile() != was.hostile()) {
            send("bulwark_hostile", is.hostile());
        }
        if (is.band() != was.band()) {
            send("bulwark_heat", FieldReadings.name(is.band()), FieldReadings.name(was.band()));
        }
        if (is.low() != was.low()) {
            send("bulwark_low_energy", is.low(), a.feStored() / store * 100.0);
        }
        if (is.perkOn() != was.perkOn() || !is.perk().equals(was.perk())) {
            send("bulwark_perk", is.perk(), is.perkOn());
        }
        int changed = is.open() ^ was.open();
        for (int i = 0; i < SectorModel.COUNT; i++) {
            if ((changed & 1 << i) != 0) {
                send("bulwark_sector", FieldReadings.side(i), (is.open() & 1 << i) != 0);
            }
        }
    }

    private void send(String event, Object... values) {
        computers.forEach(c -> {
            Object[] all = new Object[values.length + 1];
            all[0] = c.getAttachmentName();
            System.arraycopy(values, 0, all, 1, values.length);
            c.queueEvent(event, all);
        });
    }
}
