package com.en001.bulwark.shape;

import java.util.Locale;

public enum ShapeKind {
    SPHERE(true),
    DOME(true),
    CAPSULE(true),
    ROUNDED_BOX(true),
    BAND(false),
    CAP(false),
    WALL(false),
    HULL(true),
    CONE(false);

    private final boolean closed;

    ShapeKind(boolean closed) {
        this.closed = closed;
    }

    public boolean closed() {
        return closed;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static ShapeKind parse(String s) {
        return valueOf(s.trim().toUpperCase(Locale.ROOT));
    }
}
