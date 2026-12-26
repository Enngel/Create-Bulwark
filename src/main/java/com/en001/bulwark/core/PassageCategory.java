package com.en001.bulwark.core;

import com.en001.bulwark.core.PassageRules.Category;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.VehicleEntity;

public final class PassageCategory {
    private static volatile boolean createMissing;

    private PassageCategory() {
    }

    public static Category of(Entity e) {
        if (e instanceof Projectile) {
            return Category.PROJECTILES;
        }
        if (e instanceof Player) {
            return Category.PLAYERS;
        }
        if (com.en001.bulwark.compat.create.CreateAddons.isPackageDrone(e)) {
            return Category.ITEMS;
        }
        if (e instanceof AbstractVillager) {
            return Category.VILLAGERS;
        }
        if (e instanceof Enemy) {
            return Category.HOSTILE;
        }
        if (e instanceof LivingEntity) {
            return Category.PASSIVE;
        }
        if (e instanceof ItemEntity) {
            return Category.ITEMS;
        }
        if (e instanceof ExperienceOrb) {
            return Category.XP;
        }
        if (e instanceof PrimedTnt) {
            return Category.TNT;
        }
        if (e instanceof FallingBlockEntity) {
            return Category.FALLING_BLOCKS;
        }
        if (isContraption(e)) {
            return Category.CONTRAPTIONS;
        }
        if (e instanceof VehicleEntity || !e.getPassengers().isEmpty()) {
            return Category.VEHICLES;
        }
        return null;
    }

    private static boolean isContraption(Entity e) {
        if (createMissing) {
            return false;
        }
        try {
            return e instanceof com.simibubi.create.content.contraptions.AbstractContraptionEntity;
        } catch (LinkageError err) {
            createMissing = true;
            return false;
        }
    }
}
