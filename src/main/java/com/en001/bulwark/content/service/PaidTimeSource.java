package com.en001.bulwark.content.service;

import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.SingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class PaidTimeSource extends SingleLineDisplaySource {
    @Override
    protected MutableComponent provideLine(DisplayLinkContext ctx, DisplayTargetStats stats) {
        return Component.literal(ctx.getSourceBlockEntity() instanceof ServiceMeterBlockEntity be ? MeterRules.clock(be.left()) : "--");
    }

    @Override
    protected boolean allowsLabeling(DisplayLinkContext ctx) {
        return true;
    }
}
