import io
import os
import sys
import zipfile

K, P, E, S, T, N, A, F, I = ("kinetic", "piercing", "explosive", "shrapnel", "thermal", "energy", "arcane", "fluid", "impact")
ROWS = [
    ("com.dsvv.cbcat.cannon.rocketpod.munitions.AbstractRocket", E, 80, 0),
    ("com.dsvv.cbcat.cannon.rocketpod.munitions.ap_rocket.AP_Rocket", P, 120, 10),
    ("com.dsvv.cbcat.cannon.rocketpod.munitions.flak_rocket.Flak_Rocket", S, 60, 10),
    ("com.dsvv.cbcat.cannon.rocketpod.munitions.he_rocket.HE_Rocket", E, 90, 10),
    ("com.dsvv.cbcat.cannon.rocketpod.munitions.hei_rocket.HEI_Rocket", E, 100, 10),
    ("com.dsvv.cbcat.cannon.medium_rocketpod.munitions.AbstractMediumRocket", E, 160, 0),
    ("com.dsvv.cbcat.cannon.medium_rocketpod.munitions.medium_ap_rocket.MediumAPRocket", P, 240, 10),
    ("com.dsvv.cbcat.cannon.medium_rocketpod.munitions.medium_he_rocket.MediumHERocket", E, 180, 10),
    ("com.dsvv.cbcat.cannon.medium_rocketpod.munitions.medium_heat_rocket.MediumHEATRocket", P, 260, 10),
    ("com.dsvv.cbcat.cannon.medium_rocketpod.munitions.medium_hef_rocket.MediumHEFRocket", S, 140, 10),
    ("rbasamoyai.createbigcannons.munitions.big_cannon.grapeshot.GrapeshotBurst", K, 60, 10),
    ("rbasamoyai.createbigcannons.munitions.big_cannon.shrapnel.ShrapnelBurst", S, 60, 10),
    ("net.mcreator.createstuffadditions.entity.FlamethrowerPrEntity", T, 3, 0),
    ("net.mcreator.createstuffadditions.entity.FlamethrowerPr2Entity", T, 3, 0),
    ("net.mcreator.createatam.entity.BlazeBallonFireProjectileEntity", T, 8, 0),
    ("net.mcreator.createatam.entity.NeonTubeProjectileEntity", K, 3, 0),
    ("net.mcreator.createatam.entity.SpoutGunChocolateProjectileEntity", F, 1, 0),
    ("net.mcreator.createatam.entity.SpoutGunHoneyProjectileEntity", F, 1, 0),
    ("net.mcreator.createatam.entity.SpoutGunLavaProjectileEntity", T, 8, 0),
    ("net.mcreator.createatam.entity.SpoutGunSlimeProjectileEntity", F, 1, 0),
    ("net.mcreator.createatam.entity.StoupGunWaterProjectileEntity", F, 1, 0),
    ("create_blaze_burner_fuels.entity.DungBrickProjectileEntity", K, 2, 0),
    ("net.sprocketgames.create_aeronautics_throwable_rope_connector.entity.ThrowableRopeConnectorProjectile", K, 0.5, 0),
    ("com.nukateam.ntgl.common.foundation.entity.throwable.ThrowableGrenadeEntity", E, 50, 10),
    ("com.nukateam.ntgl.common.foundation.entity.StunGrenadeEntity", I, 10, 10),
    ("com.drmangotea.tfmg.content.items.weapons.explosives.thermite_grenades.ThermiteGrenade", T, 40, 0),
    ("net.sweenus.simplyswords.entity.ThrownSpearEntity", K, 10, 0),
    ("net.sweenus.simplyswords.entity.ThrownSwordEntity", K, 10, 0),
    ("net.sweenus.simplyswords.entity.ThrownRunicEntity", A, 10, 0),
    ("com.bobmowzie.mowziesmobs.server.entity.EntityDart", K, 3, 0),
    ("com.bobmowzie.mowziesmobs.server.entity.effects.EntityIceBall", I, 20, 10),
    ("com.bobmowzie.mowziesmobs.server.entity.effects.EntityPoisonBall", F, 8, 10),
    ("com.bobmowzie.mowziesmobs.server.entity.effects.geomancy.EntityBoulderProjectile", K, 40, 10),
    ("net.sweenus.simplyswords.entity.DawnquiverArrowEntity", K, 8, 10),
    ("net.sweenus.simplyswords.entity.GloampiercerSpearEntity", P, 12, 10),
    ("net.sweenus.simplyswords.entity.RunicSlashProjectileEntity", A, 10, 10),
    ("com.drmangotea.tfmg.content.items.weapons.explosives.napalm.NapalmBombEntity", T, 60, 10),
    ("org.violetmoon.quark.content.tools.entity.rang.Flamerang", T, 6, 10),
    ("org.violetmoon.quark.content.tools.entity.TorchArrow", K, 4, 0),
    ("com.teammetallurgy.aquaculture.entity.WaterArrowEntity", K, 4, 0),
    ("com.teammetallurgy.aquaculture.entity.SpectralWaterArrowEntity", K, 4, 10),
    ("net.mehvahdjukaar.amendments.common.entity.MediumFireball", E, 40, 0),
    ("net.mehvahdjukaar.amendments.common.entity.MediumDragonFireball", A, 50, 10),
    ("it.hurts.sskirillss.relics.entities.SolidSnowballEntity", K, 2, 0),
    ("netherskeletons.entity.BasaltSkeletonEntityProjectile", K, 5, 0),
    ("netherskeletons.entity.CryingObbySkeletonEntityProjectile", A, 6, 0),
    ("netherskeletons.entity.SkellyGhastDupeEntityProjectile", E, 40, 0),
    ("netherskeletons.entity.SoulSkeletonEntityProjectile", T, 6, 0),
    ("netherskeletons.entity.WarpedSkeletonEntityProjectile", K, 5, 0),
    ("net.sweety.unusualend.entity.LeechingChargeProjectileEntity", A, 10, 0),
    ("net.sweety.unusualend.entity.BenevolentLeechingChargeProjectileEntity", A, 6, 0),
    ("net.sweety.unusualend.entity.BondLeechingChargeProjectileEntity", A, 10, 0),
    ("net.sweety.unusualend.entity.PhantomArrowProjectileEntity", K, 6, 0),
    ("net.sweety.unusualend.entity.VoidArrowProjectileEntity", A, 8, 0),
    ("net.sweety.unusualend.entity.ShinyGrenadeProjectileEntity", E, 30, 0),
    ("net.sweety.unusualend.entity.WanderingPearlProjectileEntity", K, 1, 0),
    ("net.sweety.unusualend.entity.WarpedBalloonProjEntity", K, 1, 0),
]


def profiles():
    out = []
    for cls, typ, dmg, prio in ROWS:
        p = {"match": {"class": cls}, "damage_type": "create_bulwark:" + typ, "damage": dmg}
        if prio:
            p["priority"] = prio
        out.append(p)
    return out


def check(mods):
    names = set()
    for jar in os.listdir(mods):
        if not jar.endswith(".jar"):
            continue
        try:
            z = zipfile.ZipFile(os.path.join(mods, jar))
        except Exception:
            continue
        names.update(n[:-6].replace("/", ".") for n in z.namelist() if n.endswith(".class"))
        for inner in z.namelist():
            if inner.startswith("META-INF/jarjar/") and inner.endswith(".jar"):
                try:
                    zi = zipfile.ZipFile(io.BytesIO(z.read(inner)))
                    names.update(n[:-6].replace("/", ".") for n in zi.namelist() if n.endswith(".class"))
                except Exception:
                    pass
    return [r[0] for r in ROWS if r[0] not in names]


if __name__ == "__main__":
    missing = check(sys.argv[1])
    if missing:
        print("MISSING:")
        for name in missing:
            print("  " + name)
    else:
        print("all %d classes found" % len(ROWS))
    sys.exit(1 if missing else 0)
