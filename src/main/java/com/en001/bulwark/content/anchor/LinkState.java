package com.en001.bulwark.content.anchor;

public enum LinkState {
    NONE,
    SUPPLIED,
    OTHER_DIMENSION,
    ASLEEP,
    GONE,
    NOT_ALLOWED,
    TOO_FAR,
    GENERATOR_DOWN,
    NO_SEAT,
    NO_SURPLUS;

    private static final LinkState[] ALL = values();

    public static LinkState byId(int id) {
        return id >= 0 && id < ALL.length ? ALL[id] : NONE;
    }

    public String key() {
        return "create_bulwark.anchor.link." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
