package com.en001.bulwark.content.link;

import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.io.FieldLinks;
import com.en001.bulwark.core.io.IoChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public final class InputPort {
    private final BlockPos block;
    private IoChannel channel;
    private int strength = -1;
    private BlockPos core;

    public InputPort(BlockPos block) {
        this.block = block;
    }

    public void publish(ServerLevel level, BlockPos to, IoChannel ch, int value, boolean loading) {
        if (ch == channel && value == strength && to.equals(core)) {
            return;
        }
        boolean rescan = ch.reshapes() || channel != null && channel != ch && channel.reshapes();
        boolean rise = ch == channel && value > strength && to.equals(core);
        FieldLinks.publish(level, block, to, ch, value);
        channel = ch;
        strength = value;
        core = to;
        CoreAssembly a = loading || !level.isLoaded(to) ? null : CoreAssembly.of(level, to);
        if (a == null) {
            return;
        }
        if (ch == IoChannel.BOOST_SIDE && rise) {
            a.boostSector(Math.min(6, value) - 1);
        }
        if (rescan) {
            a.ports().rescan(level.getGameTime());
        }
    }

    public void withdraw(ServerLevel level) {
        if (channel == null) {
            return;
        }
        boolean rescan = channel.reshapes();
        BlockPos from = core;
        forget(level);
        if (rescan && level.isLoaded(from)) {
            CoreAssembly a = CoreAssembly.of(level, from);
            if (a != null) {
                a.ports().rescan(level.getGameTime());
            }
        }
    }

    public void forget(ServerLevel level) {
        if (channel != null) {
            FieldLinks.withdraw(level, block);
            channel = null;
            strength = -1;
            core = null;
        }
    }
}
