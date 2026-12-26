package com.en001.bulwark.client.sound;

import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.shape.ShapeKind;

public enum ShapeVoice {
    DOME("field.hum", "field.body_dome"),
    BUBBLE("field.hum_bubble", "field.body_bubble"),
    HULL("field.hum_hull", "field.body_hull");

    private static final int REST = 5;
    private final String hum, body;

    ShapeVoice(String hum, String body) {
        this.hum = SoundSetKeys.NAMESPACE + ":" + hum;
        this.body = SoundSetKeys.NAMESPACE + ":" + body;
    }

    public String hum() {
        return hum;
    }

    public String body() {
        return body;
    }

    public static ShapeVoice of(CoreStatusPayload p) {
        return p == null ? DOME : of(p.shapeKind());
    }

    public static ShapeVoice of(int kind) {
        return kind < 0 || kind == ShapeKind.HULL.ordinal() ? HULL : kind == ShapeKind.SPHERE.ordinal() ? BUBBLE : DOME;
    }

    public static float bodyVolume(String damageType, double share, double sinceLast) {
        boolean solid = switch (damageType) {
            case "create_bulwark:kinetic", "create_bulwark:explosive", "create_bulwark:impact" -> true;
            default -> false;
        };
        return !solid || share <= 0 || sinceLast < REST ? 0f : (float) Math.min(1.0, 0.35 + share * 8);
    }
}
