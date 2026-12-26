package com.en001.bulwark.field;

import com.en001.bulwark.BulwarkConfig;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.Set;

public final class ShieldStops {
    public static final List<String> DEFAULTS = List.of(
            "com.bobmowzie.mowziesmobs.server.entity.effects.EntityIceBall",
            "com.bobmowzie.mowziesmobs.server.entity.effects.EntityPoisonBall",
            "com.bobmowzie.mowziesmobs.server.entity.effects.geomancy.EntityBoulderProjectile",
            "net.sweenus.simplyswords.entity.DawnquiverArrowEntity",
            "net.sweenus.simplyswords.entity.GloampiercerSpearEntity",
            "net.sweenus.simplyswords.entity.RunicSlashProjectileEntity",
            "com.drmangotea.tfmg.content.items.weapons.explosives.napalm.NapalmBombEntity");

    private static volatile List<? extends String> lastList;
    private static volatile Set<String> names = Set.copyOf(DEFAULTS);

    private ShieldStops() {
    }

    public static boolean matches(Entity e) {
        return e != null && names().contains(e.getClass().getName());
    }

    static Set<String> names() {
        List<? extends String> cfg = configured();
        if (cfg != lastList) {
            lastList = cfg;
            names = cfg == null ? Set.copyOf(DEFAULTS) : Set.copyOf(normalise(cfg));
        }
        return names;
    }

    static List<String> normalise(List<? extends String> raw) {
        return raw.stream().filter(s -> s != null && !s.isBlank()).map(String::trim).toList();
    }

    private static List<? extends String> configured() {
        try {
            return BulwarkConfig.SHIELD_STOPS_CLASSES.get();
        } catch (IllegalStateException e) {
            return null;
        }
    }
}
