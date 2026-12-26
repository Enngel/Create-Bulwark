package com.en001.bulwark.api;

import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;

public class ShieldPassEvent extends Event {
    private final ShieldAssemblyView field;
    private final Entity entity;

    public ShieldPassEvent(ShieldAssemblyView field, Entity entity) {
        this.field = field;
        this.entity = entity;
    }

    public ShieldAssemblyView field() {
        return field;
    }

    public Entity entity() {
        return entity;
    }
}
