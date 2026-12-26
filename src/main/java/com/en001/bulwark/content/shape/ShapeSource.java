package com.en001.bulwark.content.shape;

import net.minecraft.core.Direction;

public interface ShapeSource {
    String shapeTypeId();

    Direction aim();

    void setShapeType(String id);

    double sizeScale();

    void setSizeScale(double size);

    static double clampSize(double s) {
        return com.en001.bulwark.shape.SizeRange.clamp(s);
    }
}
