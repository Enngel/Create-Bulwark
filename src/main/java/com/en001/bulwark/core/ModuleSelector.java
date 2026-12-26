package com.en001.bulwark.core;

import com.en001.bulwark.content.module.ModuleType;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class ModuleSelector {
    public enum Reason {
        DUPLICATE,
        OVER_LIMIT,
        FOREIGN,
        SURPLUS_COIL,
        SURPLUS_FIN
    }

    public record Candidate(ModuleType type, long key, boolean foreign) {
    }

    public record Ignored(ModuleType type, long key, Reason reason) {
    }

    public record Selection(List<Candidate> accepted, List<Ignored> ignored, int used, int limit) {
        public boolean overLimit() {
            return ignored.stream().anyMatch(i -> i.reason() == Reason.OVER_LIMIT);
        }
    }

    private ModuleSelector() {
    }

    public static Selection select(List<Candidate> inScanOrder, int limit, int maxCoils) {
        return select(inScanOrder, limit, maxCoils, Set.of());
    }

    public static Selection select(List<Candidate> inScanOrder, int limit, int maxCoils, Set<ModuleType> slotFree) {
        List<Candidate> accepted = new ArrayList<>();
        List<Ignored> ignored = new ArrayList<>();
        Set<ModuleType> seenUnique = EnumSet.noneOf(ModuleType.class);
        int used = 0;
        int coils = 0;
        int max = Math.max(0, limit);
        for (Candidate c : inScanOrder) {
            if (c == null || c.type() == null) {
                continue;
            }
            if (c.foreign()) {
                ignored.add(new Ignored(c.type(), c.key(), Reason.FOREIGN));
                continue;
            }
            if (SlotPolicy.unique(c.type()) && !seenUnique.add(c.type())) {
                ignored.add(new Ignored(c.type(), c.key(), Reason.DUPLICATE));
                continue;
            }
            if (c.type() == ModuleType.REGENERATOR_COIL && coils >= Math.max(0, maxCoils)) {
                ignored.add(new Ignored(c.type(), c.key(), Reason.SURPLUS_COIL));
                continue;
            }
            if (SlotPolicy.countsTowardTotal(c.type()) && !slotFree.contains(c.type())) {
                if (used >= max) {
                    ignored.add(new Ignored(c.type(), c.key(), Reason.OVER_LIMIT));
                    continue;
                }
                used++;
            }
            if (c.type() == ModuleType.REGENERATOR_COIL) {
                coils++;
            }
            accepted.add(c);
        }
        return new Selection(List.copyOf(accepted), List.copyOf(ignored), used, max);
    }
}
