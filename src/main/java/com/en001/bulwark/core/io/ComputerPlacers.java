package com.en001.bulwark.core.io;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public final class ComputerPlacers extends SavedData {
    private static final String FILE = "create_bulwark_computers";
    private final Map<Integer, UUID> placers = new TreeMap<>();

    static ComputerPlacers of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(ComputerPlacers::new, ComputerPlacers::load), FILE);
    }

    public static void placed(ServerLevel level, int computer, UUID player) {
        of(level).put(computer, player == null ? new UUID(0, 0) : player);
    }

    void put(int computer, UUID player) {
        if (computer >= 0 && !player.equals(placers.put(computer, player))) {
            setDirty();
        }
    }

    void forget(int computer) {
        if (placers.remove(computer) != null) {
            setDirty();
        }
    }

    UUID get(int computer) {
        return placers.get(computer);
    }

    static ComputerPlacers load(CompoundTag tag, HolderLookup.Provider registries) {
        ComputerPlacers p = new ComputerPlacers();
        for (String key : tag.getAllKeys()) {
            try {
                if (tag.hasUUID(key)) {
                    p.placers.put(Integer.parseInt(key), tag.getUUID(key));
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return p;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        placers.forEach((computer, player) -> tag.putUUID(Integer.toString(computer), player));
        return tag;
    }
}
