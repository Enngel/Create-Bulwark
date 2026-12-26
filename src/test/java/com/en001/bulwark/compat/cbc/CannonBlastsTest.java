package com.en001.bulwark.compat.cbc;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CannonBlastsTest {
    private static final String LEVEL = "net.minecraft.world.level.Level";
    private static final String SERVER_LEVEL = "net.minecraft.server.level.ServerLevel";

    private static String caller(CannonBlasts.Frame... outer) {
        List<CannonBlasts.Frame> stack = new ArrayList<>(List.of(
                new CannonBlasts.Frame("com.en001.bulwark.compat.cbc.CannonBlasts", "fromCannon"),
                new CannonBlasts.Frame("net.minecraft.world.level.block.state.BlockBehaviour", "onExplosionHit"),
                new CannonBlasts.Frame("net.minecraft.world.level.Explosion", "finalizeExplosion")));
        stack.addAll(List.of(outer));
        return CannonBlasts.explodeCaller(stack.iterator());
    }

    @Test
    void anAddOnsPlainExplosionIsKnownByWhoAskedForIt() {
        String who = caller(new CannonBlasts.Frame(LEVEL, "explode"), new CannonBlasts.Frame(SERVER_LEVEL, "explode"),
                new CannonBlasts.Frame("com.example.cbcenhancedshells.rack.MissileWarheads", "blast"));
        assertEquals("com.example.cbcenhancedshells.rack.MissileWarheads", who);
        assertTrue(CannonBlasts.cannonClass(who));
    }

    @Test
    void anotherModsBlastStaysItsOwnEvenWithACannonFurtherDown() {
        String who = caller(new CannonBlasts.Frame(LEVEL, "explode"), new CannonBlasts.Frame(SERVER_LEVEL, "explode"),
                new CannonBlasts.Frame("net.minecraft.world.entity.item.PrimedTnt", "explode"),
                new CannonBlasts.Frame("rbasamoyai.createbigcannons.CreateBigCannons", "tick"));
        assertEquals("net.minecraft.world.entity.item.PrimedTnt", who);
        assertFalse(CannonBlasts.cannonClass(who));
    }

    @Test
    void noExplodeCallMeansNoCaller() {
        assertEquals(null, caller(new CannonBlasts.Frame("rbasamoyai.createbigcannons.CreateBigCannons", "tick")));
        assertFalse(CannonBlasts.cannonClass(null));
    }

    @Test
    void cannonModsAndOnlyThey() {
        for (String yes : new String[]{"rbasamoyai.createbigcannons.munitions.ShellExplosion",
                "com.dsvv.cbcat.cannon.rocketpod.contraption.MountedRocketPodContraption",
                "org.hectoris919.CBCGoingBallistic.Anything",
                "net.arsenalists.createenergycannons.content.cannons.laser.MountedLaserCannonContraption"}) {
            assertTrue(CannonBlasts.cannonClass(yes), yes);
        }
        for (String no : new String[]{"net.minecraft.world.level.Explosion", "rbasamoyai.ritchiesprojectilelib.Anything",
                "com.simibubi.create.content.kinetics.Anything"}) {
            assertFalse(CannonBlasts.cannonClass(no), no);
        }
    }

    @Test
    void theGameStillAsksOnceWhetherABlownUpBlockDrops() throws Exception {
        ClassNode n = new ClassNode();
        try (InputStream in = CannonBlastsTest.class.getClassLoader()
                .getResourceAsStream("net/minecraft/world/level/block/state/BlockBehaviour.class")) {
            assertNotNull(in);
            new ClassReader(in).accept(n, 0);
        }
        MethodNode hit = n.methods.stream().filter(m -> m.name.equals("onExplosionHit")).findFirst().orElseThrow();
        long checks = StreamSupport.stream(hit.instructions.spliterator(), false)
                .filter(i -> i instanceof MethodInsnNode c && c.name.equals("canDropFromExplosion")
                        && c.owner.equals("net/minecraft/world/level/block/state/BlockState")
                        && c.desc.equals("(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/Explosion;)Z"))
                .count();
        assertEquals(1, checks, "the call ExplosionDropMixin wraps");
    }
}
