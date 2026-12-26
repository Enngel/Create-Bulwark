package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static com.en001.bulwark.core.ProjectilePolicy.OnShield.BOUNCE;
import static com.en001.bulwark.core.ProjectilePolicy.OnShield.DETONATE;
import static com.en001.bulwark.core.ProjectilePolicy.OnShield.PASS;
import static com.en001.bulwark.core.ProjectilePolicy.OnShield.STOP;
import static com.en001.bulwark.core.ProjectilePolicy.Outcome;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectilePolicyTest {
    private static final ProjectilePolicy.Shot ARROW = new ProjectilePolicy.Shot(BOUNCE, 3, false);
    private static final ProjectilePolicy.Shot AP = new ProjectilePolicy.Shot(DETONATE, 3, false);
    private static final ProjectilePolicy.Shot HE = new ProjectilePolicy.Shot(DETONATE, 3, true);
    private static final ProjectilePolicy.Shot MISSILE = new ProjectilePolicy.Shot(DETONATE, 3, true);
    private static final ProjectilePolicy.Shot BOMBLET = new ProjectilePolicy.Shot(DETONATE, 0, true);
    private static final ProjectilePolicy.Shot BULLET = new ProjectilePolicy.Shot(STOP, 0, false);

    private static Outcome normal(ProjectilePolicy.Shot s) {
        return ProjectilePolicy.afterBlocked(s, false, 0.35, 0.0, 0.5, 0, 3);
    }

    private static Outcome mirrorWithoutFe(ProjectilePolicy.Shot s) {
        return ProjectilePolicy.afterBlocked(s, true, 0.35, 0.0, 0.5, 0, 3);
    }

    @Test
    void m2NormalField() {
        assertEquals(Outcome.BOUNCE, normal(ARROW));
        assertEquals(Outcome.STOP, normal(AP), "a solid shot without a fuze stops");
        assertEquals(Outcome.DETONATE, normal(HE));
        assertEquals(Outcome.DETONATE, normal(MISSILE), "a rack missile detonates, it no longer bounces softly");
        assertEquals(Outcome.DETONATE, normal(BOMBLET));
        assertEquals(Outcome.STOP, normal(BULLET));
        assertEquals(Outcome.NONE, normal(new ProjectilePolicy.Shot(PASS, 3, false)));
    }

    @Test
    void m2MirrorWithoutFeFailsClosedWithoutARoll() {
        assertEquals(Outcome.DROP, mirrorWithoutFe(ARROW));
        assertEquals(Outcome.STOP, mirrorWithoutFe(AP));
        assertEquals(Outcome.DETONATE, mirrorWithoutFe(HE), "owner decision 2: no FE = it detonates at the shell");
        assertEquals(Outcome.DETONATE, mirrorWithoutFe(MISSILE));
        assertEquals(Outcome.DETONATE, ProjectilePolicy.afterBlocked(HE, true, 0.35, 1.0, 0.0, 0, 3));
    }

    @Test
    void whoMayBeReflected() {
        assertTrue(ProjectilePolicy.mayReflect(ARROW, 0, 0, 8));
        assertTrue(ProjectilePolicy.mayReflect(MISSILE, 2, 0, 8), "owner decision 2: at least missiles");
        assertFalse(ProjectilePolicy.mayReflect(MISSILE, 3, 0, 8), "n >= max: fail closed");
        assertFalse(ProjectilePolicy.mayReflect(BOMBLET, 0, 0, 8), "P6: submunitions are not reflected one by one");
        assertFalse(ProjectilePolicy.mayReflect(BULLET, 0, 0, 8), "P2: fast bullets are not reflected");
        assertFalse(ProjectilePolicy.mayReflect(ARROW, 0, 8, 8), "per-tick cap of the field");
    }

    @Test
    void bounceZeroDropsAtTheShellAndIsNeverDeleted() {
        assertEquals(Outcome.DROP, ProjectilePolicy.afterBlocked(ARROW, false, 0.0, 0.0, 0.5, 0, 3));
    }

    @Test
    void shellBounceChanceZeroAlwaysDetonatesAndTheRollDecidesOtherwise() {
        assertEquals(Outcome.DETONATE, ProjectilePolicy.afterBlocked(HE, false, 0.35, 0.0, 0.0, 0, 3));
        assertEquals(Outcome.BOUNCE, ProjectilePolicy.afterBlocked(HE, false, 0.35, 0.5, 0.2, 0, 3));
        assertEquals(Outcome.DETONATE, ProjectilePolicy.afterBlocked(HE, false, 0.35, 0.5, 0.7, 0, 3));
    }

    @Test
    void noOutcomeDeletesTheShot() {
        for (Outcome o : Outcome.values()) {
            assertFalse(o.name().contains("DISCARD") || o.name().contains("DELETE") || o.name().contains("REMOVE"), o.name());
        }
    }

    @Test
    void bouncesAreCapped() {
        assertEquals(Outcome.BOUNCE, ProjectilePolicy.afterBlocked(ARROW, false, 0.35, 0.0, 0.5, 2, 3));
        assertEquals(Outcome.DROP, ProjectilePolicy.afterBlocked(ARROW, false, 0.35, 0.0, 0.5, 3, 3));
        assertEquals(Outcome.DETONATE, ProjectilePolicy.afterBlocked(HE, false, 0.35, 1.0, 0.0, 3, 3));
    }

    @Test
    void shallowHitsKeepTheirTangentAndLeaveTheShell() {
        var normal = new net.minecraft.world.phys.Vec3(2, 0, 0);
        var incoming = new net.minecraft.world.phys.Vec3(-0.4, 0, 2);
        double lance = Math.cos(Math.toRadians(65));
        double dome = Math.cos(Math.toRadians(82));
        var out = ProjectilePolicy.glancingVelocity(incoming, normal, lance);
        assertNotNull(out);
        assertEquals(0.1, out.x, 1e-9);
        assertEquals(incoming.z, out.z, 1e-9);
        assertNull(ProjectilePolicy.glancingVelocity(incoming, normal, dome));
        assertNull(ProjectilePolicy.glancingVelocity(incoming, normal, 0));
        assertNull(ProjectilePolicy.glancingVelocity(incoming, null, lance));
        assertNull(ProjectilePolicy.glancingVelocity(incoming.reverse(), normal, lance));
        assertNull(ProjectilePolicy.glancingVelocity(new net.minecraft.world.phys.Vec3(-1, 0, 0), normal, lance));
    }

    @Test
    void dataValues() {
        assertEquals(DETONATE, ProjectilePolicy.OnShield.parse("detonate"));
        assertEquals(STOP, ProjectilePolicy.OnShield.parse(" STOP "));
        assertEquals(BOUNCE, ProjectilePolicy.OnShield.parse("reflect"));
        assertEquals(PASS, ProjectilePolicy.OnShield.parse("pass"));
        assertNull(ProjectilePolicy.OnShield.parse("explode"));
        assertEquals(DETONATE, ProjectilePolicy.defaultFor(true));
        assertEquals(BOUNCE, ProjectilePolicy.defaultFor(false));
        assertEquals(BOUNCE, new ProjectilePolicy.Shot(null, -4, false).onShield(), "no policy: a class default, never nothing");
        assertEquals(0, new ProjectilePolicy.Shot(null, -4, false).maxReflections());
    }

    @Test
    void impactShotsLandAtTheShell() {
        ProjectilePolicy.Shot fireball = new ProjectilePolicy.Shot(ProjectilePolicy.OnShield.IMPACT, 3, true);
        assertEquals(ProjectilePolicy.OnShield.IMPACT, ProjectilePolicy.OnShield.parse("impact"));
        assertEquals(Outcome.IMPACT, normal(fireball));
        assertEquals(Outcome.IMPACT, mirrorWithoutFe(fireball), "a Mirror without Pulse lets it land at the shell");
        assertEquals(Outcome.IMPACT, ProjectilePolicy.failClosed(fireball));
        assertTrue(ProjectilePolicy.mayReflect(fireball, 0, 0, 4), "a Mirror may still throw it back");
        assertEquals(Outcome.BOUNCE, ProjectilePolicy.afterBlocked(fireball, false, 0.35, 1.0, 0.5, 0, 3));
    }
}
