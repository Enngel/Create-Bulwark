package com.en001.bulwark.client;

import com.en001.bulwark.core.PassageRules;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;

public final class ClientPassageCache {
    public record Entry(PassageRules own, PassageRules base, long receivedAt, net.minecraft.world.item.ItemStack filter) {
        public PassageRules effective() {
            return own != null ? own : base;
        }
    }

    private static final Map<BlockPos, Entry> BY_CORE = new HashMap<>();

    private ClientPassageCache() {
    }

    public static synchronized void put(BlockPos core, String own, String base) {
        put(core, own, base, net.minecraft.world.item.ItemStack.EMPTY);
    }

    public static synchronized void put(BlockPos core, String own, String base, net.minecraft.world.item.ItemStack filter) {
        PassageRules b = PassageRules.decode(base);
        PassageRules o = own == null || own.isBlank() ? null : b.with(own);
        BY_CORE.put(core.immutable(), new Entry(o, b, System.currentTimeMillis(),
                filter == null ? net.minecraft.world.item.ItemStack.EMPTY : filter));
    }

    public static synchronized Entry get(BlockPos core) {
        return core == null ? null : BY_CORE.get(core);
    }

    public static synchronized void remove(BlockPos core) {
        if (core != null) {
            BY_CORE.remove(core);
        }
    }

    public static synchronized void clear() {
        BY_CORE.clear();
    }
}
