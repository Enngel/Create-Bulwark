package com.en001.bulwark.content.module;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

public final class ModuleLink {
    public static final int CLAIM_TICKS = 60;
    public static final int LOAD_TICKS = 100;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private BlockPos core;
    private long claimTick = NEVER;
    private int claimDepth = Integer.MAX_VALUE;
    private long loadTick = NEVER;
    private boolean cut;

    public BlockPos core() {
        return core;
    }

    public BlockPos field() {
        return cut ? null : core;
    }

    public boolean canClaim(BlockPos newCore, long now, int depth) {
        return core == null || core.equals(newCore) || now - claimTick >= CLAIM_TICKS || depth < claimDepth;
    }

    boolean claim(BlockPos newCore, long now, int depth) {
        claimTick = now;
        claimDepth = depth;
        if (newCore.equals(core) && !cut) {
            return false;
        }
        core = newCore.immutable();
        cut = false;
        return true;
    }

    public boolean live(long now) {
        return core != null && now - claimTick < CLAIM_TICKS;
    }

    public boolean connected(long now) {
        return core != null && !cut && (now - claimTick < CLAIM_TICKS || now - loadTick < LOAD_TICKS);
    }

    public long claimedAt() {
        return claimTick;
    }

    void loaded(long now) {
        loadTick = now;
    }

    boolean lapse(long now) {
        if (core == null || cut || connected(now)) {
            return false;
        }
        return cut = true;
    }

    public void write(CompoundTag tag, String key) {
        if (core != null) {
            tag.put(key, NbtUtils.writeBlockPos(core));
            writeCut(tag);
        }
    }

    public void writeLong(CompoundTag tag, String key) {
        if (core != null) {
            tag.putLong(key, core.asLong());
            writeCut(tag);
        }
    }

    private void writeCut(CompoundTag tag) {
        if (cut) {
            tag.putBoolean("Cut", true);
        }
    }

    public void read(CompoundTag tag, String key) {
        core = tag.contains(key, Tag.TAG_LONG) ? BlockPos.of(tag.getLong(key)) : NbtUtils.readBlockPos(tag, key).orElse(null);
        cut = core != null && tag.getBoolean("Cut");
    }
}
