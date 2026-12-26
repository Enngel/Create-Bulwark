package com.en001.bulwark.api;

import net.neoforged.bus.api.Event;

public class ShieldStateChangeEvent extends Event {
    private final ShieldAssemblyView field;
    private final String from, to, cause;

    public ShieldStateChangeEvent(ShieldAssemblyView field, String from, String to, String cause) {
        this.field = field;
        this.from = from;
        this.to = to;
        this.cause = cause;
    }

    public ShieldAssemblyView field() {
        return field;
    }

    public String from() {
        return from;
    }

    public String to() {
        return to;
    }

    public String cause() {
        return cause;
    }
}
