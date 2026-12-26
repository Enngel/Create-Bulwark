package com.en001.bulwark.api;

import net.neoforged.bus.api.Event;

public class BreachEvent extends Event {
    private final ShieldAssemblyView field;
    private final int sector;
    private final int panel;

    public BreachEvent(ShieldAssemblyView field, int sector) {
        this(field, sector, -1);
    }

    public BreachEvent(ShieldAssemblyView field, int sector, int panel) {
        this.field = field;
        this.sector = sector;
        this.panel = panel;
    }

    public int panel() {
        return panel;
    }

    public ShieldAssemblyView field() {
        return field;
    }

    public int sector() {
        return sector;
    }
}
