package com.en001.bulwark.content.link;

import com.en001.bulwark.core.io.IoChannel;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

import java.util.Arrays;
import java.util.List;

public enum LinkMode implements INamedIconOptions {
    STANDBY(IoChannel.STANDBY, AllIcons.I_PAUSE),
    ENABLE(IoChannel.ENABLE, AllIcons.I_PLAY),
    SIZE(IoChannel.SIZE, AllIcons.I_3x3),
    STYLE(IoChannel.STYLE, AllIcons.I_FX_FIELD_ON),
    TYPE(IoChannel.TYPE, AllIcons.I_PLACEMENT_SETTINGS),
    INTEGRITY(IoChannel.INTEGRITY, AllIcons.I_FILL),
    ONLINE(IoChannel.ONLINE, AllIcons.I_ACTIVE),
    STRAINED(IoChannel.STRAINED, AllIcons.I_PRIORITY_LOW),
    CRITICAL(IoChannel.CRITICAL, AllIcons.I_PRIORITY_VERY_LOW),
    COLLAPSED(IoChannel.COLLAPSED, AllIcons.I_STOP),
    HIT(IoChannel.HIT, AllIcons.I_FX_SURFACE_ON),
    TEMPERATURE(IoChannel.TEMPERATURE, AllIcons.I_FX_BLEND),
    CHARGE(IoChannel.CHARGE, AllIcons.I_FULL_REQUESTS),
    HOSTILE(IoChannel.HOSTILE, AllIcons.I_TARGET),
    LANDING(IoChannel.LANDING, AllIcons.I_TOOL_MOVE_Y),
    GATE_FORE(IoChannel.GATE_FORE, AllIcons.I_CONFIG_NEXT),
    GATE_AFT(IoChannel.GATE_AFT, AllIcons.I_CONFIG_BACK),
    GATE_PORT(IoChannel.GATE_PORT, AllIcons.I_MTD_LEFT),
    GATE_STARBOARD(IoChannel.GATE_STARBOARD, AllIcons.I_MTD_RIGHT),
    GATE_TOP(IoChannel.GATE_TOP, AllIcons.I_PRIORITY_HIGH),
    SECTORS_OPEN(IoChannel.SECTORS_OPEN, AllIcons.I_OVERLAY),
    WEAKEST_SECTOR(IoChannel.WEAKEST_SECTOR, AllIcons.I_PARTIAL_REQUESTS),
    THREAT_SIDE(IoChannel.THREAT_SIDE, AllIcons.I_MTD_SCAN),
    THREAT_DISTANCE(IoChannel.THREAT_DISTANCE, AllIcons.I_MOVE_GAUGE),
    POWER(IoChannel.POWER, AllIcons.I_PRIORITY_VERY_HIGH),
    ENERGY(IoChannel.ENERGY, AllIcons.I_CART_ROTATE),
    STARVED(IoChannel.STARVED, AllIcons.I_DISABLE),
    OVERHEAT(IoChannel.OVERHEAT, AllIcons.I_CLEAR),
    PERK(IoChannel.PERK, AllIcons.I_DICE),
    BOOST_SIDE(IoChannel.BOOST_SIDE, AllIcons.I_ADD),
    PROTOCOL(IoChannel.PROTOCOL, AllIcons.I_VIEW_SCHEDULE),
    CELLS(IoChannel.CELLS, AllIcons.I_TOOLBOX),
    FALLING(IoChannel.FALLING, AllIcons.I_HOUR_HAND_FIRST);

    private final IoChannel channel;
    private final AllIcons icon;

    LinkMode(IoChannel channel, AllIcons icon) {
        this.channel = channel;
        this.icon = icon;
    }

    public IoChannel channel() {
        return channel;
    }

    @Override
    public AllIcons getIcon() {
        return icon;
    }

    @Override
    public String getTranslationKey() {
        return channel.key();
    }

    public static List<LinkMode> all(boolean input) {
        return Arrays.stream(values()).filter(m -> m.channel.input() == input).toList();
    }

    public static LinkMode byId(int ordinal) {
        LinkMode[] v = values();
        return ordinal >= 0 && ordinal < v.length ? v[ordinal] : STANDBY;
    }
}
