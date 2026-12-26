package com.en001.bulwark.field;

public interface ShieldSizing {
    record Settings(boolean onShip, float size, float maximum) {}

    Settings bulwark$sizingSettings();

    void bulwark$setBaseSize(boolean onShip, float size);
}
