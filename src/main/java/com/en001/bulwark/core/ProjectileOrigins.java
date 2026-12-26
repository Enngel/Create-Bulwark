package com.en001.bulwark.core;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.compat.ntgl.NtglCompat;
import com.en001.bulwark.util.WorldPos;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.lang.reflect.Field;

public final class ProjectileOrigins {
    private static final TagKey<Block> LAUNCHERS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "shot_launchers"));
    private static final String CANNONS = "createbigcannons";

    private record Origin(Vec3 at, boolean machine) {
    }

    private static final Map<Entity, Origin> ORIGINS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final ClassValue<Optional<Field>> RACK_OWNER = new ClassValue<>() {
        @Override
        protected Optional<Field> computeValue(Class<?> type) {
            if (!type.getName().equals("com.example.cbcenhancedshells.rack.SmallMissileEntity")) {
                return Optional.empty();
            }
            try {
                Field owner = type.getDeclaredField("ownerId");
                return owner.getType() == UUID.class && owner.trySetAccessible() ? Optional.of(owner) : Optional.empty();
            } catch (ReflectiveOperationException | SecurityException ignored) {
                return Optional.empty();
            }
        }
    };

    private ProjectileOrigins() {
    }

    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk()) {
            return;
        }
        Entity e = event.getEntity();
        if (e instanceof Projectile || NtglCompat.isBullet(e) || com.en001.bulwark.field.ShieldStops.matches(e)) {
            boolean ownerless = launchOwner(e) == null && !(e instanceof Projectile p && p.getOwner() != null);
            Vec3 at = WorldPos.of(event.getLevel(), e.position());
            ORIGINS.put(e, new Origin(at, ownerless && WorldPos.frames(event.getLevel(), at).stream().anyMatch(p -> besideMachine(event.getLevel(), p))));
        }
    }

    public static Vec3 origin(Entity e) {
        Origin o = ORIGINS.get(e);
        return o == null ? null : o.at();
    }

    static boolean fromMachine(Entity e) {
        Origin o = ORIGINS.get(e);
        return o != null && o.machine();
    }

    private static boolean besideMachine(Level level, Vec3 at) {
        BlockPos p = BlockPos.containing(at);
        if (level.isLoaded(p) && level.getBlockState(p).is(LAUNCHERS)) {
            return true;
        }
        for (Direction d : Direction.values()) {
            BlockPos n = p.relative(d);
            if (level.isLoaded(n) && level.getBlockState(n).is(LAUNCHERS)) {
                return true;
            }
        }
        return net.neoforged.fml.ModList.get().isLoaded(CANNONS) && !level.getEntitiesOfClass(AbstractContraptionEntity.class,
                new AABB(at, at).inflate(2), c -> BuiltInRegistries.ENTITY_TYPE.getKey(c.getType()).getNamespace().equals(CANNONS)).isEmpty();
    }

    static UUID launchOwner(Entity e) {
        if (e instanceof LaunchOwner owned) {
            return owned.bulwark$launchOwner();
        }
        Field field = RACK_OWNER.get(e.getClass()).orElse(null);
        if (field != null) {
            try {
                return (UUID) field.get(e);
            } catch (IllegalAccessException ignored) {
                return null;
            }
        }
        return null;
    }
}
