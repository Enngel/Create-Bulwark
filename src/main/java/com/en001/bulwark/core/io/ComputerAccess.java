package com.en001.bulwark.core.io;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.core.PassageStore;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public final class ComputerAccess {
    public static final int MAX = 32;

    private ComputerAccess() {
    }

    static boolean allowed(boolean approvalNeeded, UUID owner, Set<UUID> trusted, Set<Integer> approved, int computer, UUID placer) {
        return !approvalNeeded || owner == null
                || approved.contains(computer) && (placer == null || LinkAccess.accepted(owner, trusted, placer.toString()));
    }

    public static boolean allowed(BlockEntity core, int computer) {
        return core != null && core.getLevel() instanceof ServerLevel level
                && allowed(BulwarkConfig.get(BulwarkConfig.ACCESS_COMPUTER_APPROVAL), PassageStore.owner(core), PassageStore.trusted(core),
                approved(core), computer, ComputerPlacers.of(level).get(computer));
    }

    public static Set<Integer> approved(BlockEntity core) {
        return core.hasData(PassageStore.COMPUTERS) ? decode(core.getData(PassageStore.COMPUTERS)) : Set.of();
    }

    public static boolean approve(BlockEntity core, int computer) {
        Set<Integer> now = new TreeSet<>(approved(core));
        if (!now.contains(computer) && now.size() >= MAX) {
            return false;
        }
        now.add(computer);
        save(core, now);
        if (core.getLevel() instanceof ServerLevel level) {
            ComputerPlacers.of(level).forget(computer);
        }
        return true;
    }

    public static boolean revoke(BlockEntity core, int computer) {
        Set<Integer> now = new TreeSet<>(approved(core));
        boolean had = now.remove(computer);
        if (had) {
            save(core, now);
        }
        return had;
    }

    public static void clear(BlockEntity core) {
        if (core.hasData(PassageStore.COMPUTERS)) {
            core.removeData(PassageStore.COMPUTERS);
            core.setChanged();
        }
    }

    private static void save(BlockEntity core, Set<Integer> computers) {
        if (computers.isEmpty()) {
            clear(core);
            return;
        }
        core.setData(PassageStore.COMPUTERS, encode(computers));
        core.setChanged();
    }

    static String encode(Set<Integer> computers) {
        StringBuilder b = new StringBuilder();
        for (int c : new TreeSet<>(computers)) {
            b.append(b.isEmpty() ? "" : ",").append(c);
        }
        return b.toString();
    }

    static Set<Integer> decode(String text) {
        Set<Integer> out = new TreeSet<>();
        for (String part : text == null ? new String[0] : text.split(",")) {
            try {
                int id = Integer.parseInt(part.trim());
                if (id >= 0 && out.size() < MAX) {
                    out.add(id);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }
}
