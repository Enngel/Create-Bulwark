package com.en001.bulwark.mixin.create;

import com.en001.bulwark.field.PassageHooks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.simibubi.create.content.contraptions.ContraptionCollider")
public abstract class ContraptionShieldMixin {
    @Inject(method = "collideBlocks", at = @At("RETURN"), cancellable = true, remap = false)
    private static void bulwark$shieldsStall(AbstractContraptionEntity e, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() || !(e.level() instanceof ServerLevel level)) {
            return;
        }
        try {
            Vec3 v = e.getDeltaMovement();
            if (v.lengthSqr() < 1.0e-8) {
                return;
            }
            AABB box = e.getBoundingBox();
            Vec3 dir = v.normalize();
            Vec3 half = new Vec3(box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2);
            double reach = Math.abs(dir.x) * half.x + Math.abs(dir.y) * half.y + Math.abs(dir.z) * half.z;
            Vec3 lead = box.getCenter().add(dir.scale(reach));
            if (PassageHooks.blocksContraption(level, lead.subtract(dir.scale(0.25)), lead.add(v).add(dir.scale(0.5)))) {
                cir.setReturnValue(true);
            }
        } catch (Throwable t) {
        }
    }
}
