package com.en001.bulwark.content.module;

import net.minecraft.core.BlockPos;

public interface BulwarkModule {
    default boolean bulwark$claim(BlockPos core, long gameTime, int depth) {
        ModuleLink link = bulwark$link();
        if (!link.canClaim(core, gameTime, depth)) {
            return false;
        }
        if (!core.equals(link.core())) {
            bulwark$moved();
        }
        ModuleLinks.claimed(this, link.claim(core, gameTime, depth));
        return true;
    }

    default void bulwark$moved() {
    }

    default boolean bulwark$canClaim(BlockPos core, long gameTime, int depth) {
        return bulwark$link().canClaim(core, gameTime, depth);
    }

    ModuleLink bulwark$link();

    default BlockPos bulwark$core() {
        return bulwark$link().core();
    }

    default BlockPos bulwark$field() {
        return bulwark$link().field();
    }

    ModuleType bulwark$type();

    default boolean bulwark$connected(long gameTime) {
        return bulwark$link().connected(gameTime);
    }

    default int bulwark$damage() {
        return 0;
    }

    default void bulwark$setDamage(int level) {
    }

    default double bulwark$health() {
        return ModuleDamage.health(bulwark$damage());
    }
}
