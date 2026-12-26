package com.en001.bulwark.content.reactor;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

import java.util.Locale;

public enum ReactorControl implements INamedIconOptions {
    SCRAM(AllIcons.I_STOP),
    RUN(AllIcons.I_PLAY),
    THROTTLE(AllIcons.I_MOVE_GAUGE);

    private final AllIcons icon;

    ReactorControl(AllIcons icon) {
        this.icon = icon;
    }

    @Override
    public AllIcons getIcon() {
        return icon;
    }

    @Override
    public String getTranslationKey() {
        return "create_bulwark.reactor.control." + name().toLowerCase(Locale.ROOT);
    }

    public boolean run(int signal) {
        return this == SCRAM ? signal <= 0 : signal > 0;
    }

    public double limit(double set, int signal) {
        return this == THROTTLE ? set * Math.max(0, Math.min(15, signal)) / 15.0 : set;
    }
}
