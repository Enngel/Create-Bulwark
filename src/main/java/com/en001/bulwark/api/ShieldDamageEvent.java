package com.en001.bulwark.api;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

public class ShieldDamageEvent extends Event implements ICancellableEvent {
    private final ShieldAssemblyView field;
    private final String damageType;
    private final Entity source;
    private final Vec3 local;
    private final int sector;
    private final double originalDamage;
    private double damage;

    public ShieldDamageEvent(ShieldAssemblyView field, String damageType, double damage, Entity source, Vec3 local, int sector) {
        this.field = field;
        this.damageType = damageType;
        this.originalDamage = damage;
        this.damage = damage;
        this.source = source;
        this.local = local;
        this.sector = sector;
    }

    public ShieldAssemblyView field() {
        return field;
    }

    public String damageType() {
        return damageType;
    }

    public Entity source() {
        return source;
    }

    public Vec3 localHit() {
        return local;
    }

    public int sector() {
        return sector;
    }

    public double originalDamage() {
        return originalDamage;
    }

    public double damage() {
        return damage;
    }

    public void setDamage(double damage) {
        this.damage = Double.isFinite(damage) ? Math.max(0.0, damage) : this.damage;
    }
}
