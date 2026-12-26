package com.en001.bulwark.compat.create;

import com.en001.bulwark.field.PassageHooks;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.PassageMath;
import com.en001.bulwark.core.PassageRules;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.field.FieldShell;
import com.en001.bulwark.field.Fields;
import com.en001.bulwark.field.ShellHit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

public final class CreateAddons {
    private static final String ROBO = "de.theidler.create_mobile_packages.entities.robo_entity.RoboEntity";
    private static final ClassValue<Boolean> IS_ROBO = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
                if (ROBO.equals(c.getName())) {
                    return true;
                }
            }
            return false;
        }
    };
    private static Method roboItem;
    private static boolean roboBroken;
    private static boolean trainsMissing;

    private CreateAddons() {
    }

    public static boolean isPackageDrone(Entity e) {
        return e != null && IS_ROBO.get(e.getClass());
    }

    public static ItemStack carried(Entity e) {
        if (!isPackageDrone(e) || roboBroken) {
            return ItemStack.EMPTY;
        }
        try {
            if (roboItem == null) {
                roboItem = e.getClass().getMethod("getItemStack");
            }
            Object o = roboItem.invoke(e);
            return o instanceof ItemStack s ? s : ItemStack.EMPTY;
        } catch (Throwable t) {
            roboBroken = true;
            return ItemStack.EMPTY;
        }
    }

    public static boolean isTrain(Entity e) {
        if (trainsMissing) {
            return false;
        }
        try {
            return e instanceof com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
        } catch (LinkageError err) {
            trainsMissing = true;
            return false;
        }
    }

    public static boolean stopTrain(Entity e) {
        try {
            if (e instanceof com.simibubi.create.content.trains.entity.CarriageContraptionEntity cce && cce.getCarriage() != null
                    && cce.getCarriage().train != null) {
                com.simibubi.create.content.trains.entity.Train t = cce.getCarriage().train;
                t.speed = 0;
                t.targetSpeed = 0;
                return true;
            }
        } catch (LinkageError err) {
            trainsMissing = true;
        }
        return false;
    }

    public static Vec3 lookAhead(Entity e, Vec3 centre, Vec3 move) {
        double len = move.length();
        if (len < 1.0e-4) {
            return centre;
        }
        Vec3 dir = move.scale(1.0 / len);
        AABB b = e.getBoundingBox();
        double half = Math.abs(dir.x) * b.getXsize() / 2 + Math.abs(dir.y) * b.getYsize() / 2 + Math.abs(dir.z) * b.getZsize() / 2;
        return centre.add(dir.scale(half + len * 3 + 1.5));
    }

    private static final ThreadLocal<BlockPos> STOP_AT = new ThreadLocal<>();

    public static void opticalStep(Level level, BlockPos from, BlockPos to) {
        STOP_AT.remove();
        try {
            if (level != null && opticalStops(level, Vec3.atCenterOf(from), Vec3.atCenterOf(to))) {
                STOP_AT.set(to.immutable());
            }
        } catch (Throwable t) {
            com.en001.bulwark.field.ImpactHooks.warnOnce(t);
        }
    }

    public static boolean opticalBlocked(BlockPos pos) {
        BlockPos p = STOP_AT.get();
        return p != null && p.equals(pos);
    }

    private static boolean opticalStops(Level level, Vec3 from, Vec3 to) {
        if (!com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.INTERCEPT_OPTICAL_BEAMS)) {
            return false;
        }
        if (!(level instanceof ServerLevel sl)) {
            return level.isClientSide() && com.en001.bulwark.client.ClientBeamShields.stop(level, from, to) != null;
        }
        List<FieldShell> shells = Fields.in(sl);
        if (shells.isEmpty()) {
            return false;
        }
        Vec3 dir = to.subtract(from);
        AABB seg = new AABB(from, to).inflate(0.5);
        for (FieldShell shell : shells) {
            AABB box = shell.bounds();
            if (box == null || !box.intersects(seg)) {
                continue;
            }
            Optional<ShellHit> hit = shell.clipInstant(from, to);
            if (hit.isEmpty()) {
                continue;
            }
            Vec3 n = hit.get().normal();
            if (n == null || !PassageMath.incoming(dir.x, dir.y, dir.z, n.x, n.y, n.z)) {
                continue;
            }
            BlockEntity be = sl.getBlockEntity(shell.generator());
            if (!(be instanceof BulwarkCoreHolder h && h.bulwark$assembly().linked())) {
                continue;
            }
            CoreAssembly a = h.bulwark$assembly();
            if (!PassageHooks.fieldUp(a)) {
                continue;
            }
            PassageRules r = PassageStore.get(be);
            if (r != null && r.effectiveGate(PassageRules.Category.PROJECTILES).allowsIn()) {
                continue;
            }
            return true;
        }
        return false;
    }
}
