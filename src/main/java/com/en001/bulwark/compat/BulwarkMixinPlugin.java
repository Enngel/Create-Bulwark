package com.en001.bulwark.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class BulwarkMixinPlugin implements IMixinConfigPlugin {
    interface ClassSource {
        ClassNode node(String internalName) throws Exception;
    }

    static ClassSource classes = name -> MixinService.getService().getBytecodeProvider().getClassNode(name);

    private final Map<String, Boolean> mixinOk = new HashMap<>();

    boolean verdict(String shortName) {
        return mixinOk.getOrDefault(shortName, true);
    }

    @Override
    public void onLoad(String mixinPackage) {
        gate("riftborne.RiftJumpMixin", optional("com.hazel.create_riftborne.content.rift_engine.jump.JumpExecutor",
                "performJump", "(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/GlobalPos;)V"));
        gate("ntgl.NtglProjectileMixin", optional("com.nukateam.ntgl.common.foundation.entity.ProjectileEntity",
                "rayTraceTargets", "()V"));
        gate("cbc.MissileRackRecursionMixin", optional(
                "com.example.cbcenhancedshells.rack.MissileRackHeadBlock", "alignTubes",
                "(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)V"));
        gate("cbc.HeShellDetonationMixin", optional(
                "rbasamoyai.createbigcannons.munitions.big_cannon.he_shell.HEShellProjectile", "detonate",
                "(Lnet/minecraft/core/Position;)V"));
        gate("cec.CecLaserMixin", optional("net.arsenalists.createenergycannons.content.cannons.laser.MountedLaserCannonContraption",
                "fireShot", "(Lnet/minecraft/server/level/ServerLevel;Lrbasamoyai/createbigcannons/cannon_control/contraption/PitchOrientedContraptionEntity;)V"));
        gate("create.ContraptionShieldMixin", optional("com.simibubi.create.content.contraptions.ContraptionCollider", "collideBlocks",
                "(Lcom/simibubi/create/content/contraptions/AbstractContraptionEntity;)Z"));
        gate("optical.OpticalBeamMixin", optional("net.lpcamors.optical.blocks.optical_source.GenericOpticalSourceBlockEntity",
                "propagate", "(Lnet/lpcamors/optical/blocks/optical_source/BeamHelper$BeamProperties;Lnet/minecraft/core/BlockPos;I)V"));
        gate("mowzie.SunstrikeMixin", optional("com.bobmowzie.mowziesmobs.server.entity.effects.EntitySunstrike", "tick", "()V"));
        gate("mowzie.SolarBeamMixin", optional("com.bobmowzie.mowziesmobs.server.entity.effects.EntitySolarBeam",
                "raytraceEntities", "(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;ZZZ)"
                        + "Lcom/bobmowzie/mowziesmobs/server/entity/effects/EntitySolarBeam$SolarbeamHitResult;"));
        String key = "(Lnet/minecraft/resources/ResourceKey;II)";
        gate("xaero.client.WorldMapHighlighterRegistryMixin", xaeroHighlighter("xaero.map.highlight",
                "calculateRegionHash" + key + "I", "regionHasHighlights" + key + "Z", "chunkIsHighlit" + key + "Z",
                "getChunkHighlitColor" + key + "[I", "getBlockHighlightSubtleTooltip" + key + "Lnet/minecraft/network/chat/Component;",
                "getBlockHighlightBluntTooltip" + key + "Lnet/minecraft/network/chat/Component;",
                "addMinimapBlockHighlightTooltips(Ljava/util/List;Lnet/minecraft/resources/ResourceKey;III)V"));
        gate("xaero.client.MinimapHighlighterRegistryMixin", xaeroHighlighter("xaero.common.minimap.highlight",
                "regionHasHighlights" + key + "Z", "chunkIsHighlit" + key + "Z", "getChunkHighlitColor" + key + "[I",
                "addBlockHighlightTooltips(Lxaero/hud/minimap/info/render/compile/InfoDisplayCompiler;Lnet/minecraft/resources/ResourceKey;III)V"));
        SelfCheck.markRan();
        SelfCheck.logVerdict();
    }

    private void gate(String mixin, boolean ok) {
        mixinOk.put(mixin, ok);
        SelfCheck.record(mixin, ok);
    }

    static boolean xaeroHighlighter(String pkg, String... abstractMethods) {
        String registry = pkg + ".HighlighterRegistry", highlighter = pkg + ".AbstractHighlighter";
        String type = "L" + highlighter.replace('.', '/') + ";";
        if (!optional(registry, "end", "()V") || !optional(registry, "register", "(" + type + ")V")
                || !optional(registry, "getHighlighters", "()Ljava/util/List;") || !optional(highlighter, "<init>", "(Z)V")
                || !hasField(highlighter, "resultStore", "[I")) {
            return false;
        }
        Set<String> found = new HashSet<>();
        try {
            for (MethodNode mn : classes.node(highlighter.replace('.', '/')).methods) {
                if ((mn.access & Opcodes.ACC_ABSTRACT) != 0) {
                    found.add(mn.name + mn.desc);
                }
            }
        } catch (Throwable t) {
            return false;
        }
        if (!found.equals(Set.of(abstractMethods))) {
            org.slf4j.LoggerFactory.getLogger("create_bulwark").warn("[Bulwark] Optional hook skipped: {} changed", highlighter);
            return false;
        }
        return true;
    }

    private static boolean optional(String className, String method, String desc) {
        try {
            ClassNode node = classes.node(className.replace('.', '/'));
            for (MethodNode mn : node.methods) {
                if (mn.name.equals(method) && mn.desc.equals(desc)) {
                    return true;
                }
            }
            org.slf4j.LoggerFactory.getLogger("create_bulwark").warn("[Bulwark] Optional hook skipped: {}.{} changed", className, method);
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean hasField(String className, String field, String desc) {
        try {
            return classes.node(className.replace('.', '/')).fields.stream()
                    .anyMatch(fn -> fn.name.equals(field) && fn.desc.equals(desc));
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String shortName = mixinClassName.substring(mixinClassName.indexOf(".mixin.") + ".mixin.".length());
        return mixinOk.getOrDefault(shortName, true);
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
