package com.en001.bulwark.test;

import com.en001.bulwark.field.ShellHit;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.PassageRules;
import com.en001.bulwark.core.PassageStore;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

final class BlastAutoTest {
    private BlastAutoTest() {
    }

    static void run(ServerLevel level, BlockPos core, CoreAssembly assembly, ShellHit contact) {
        if (contact == null) {
            AutoTest.check("blast fixture finds the west shield face", false, "no shell at the test height");
            return;
        }
        Vec3 side = contact.world();
        Vec3 inside = side.add(1.5, 0, 0);
        Vec3 outside = side.add(-1.5, 0, 0);
        int gate = assembly.sectorAt(contact.local());
        var be = level.getBlockEntity(core);
        PassageRules original = PassageStore.get(be);
        try {
            PassageStore.set(be, null);
            assembly.setIntegrityFraction(1);
            Result inward = blast(level, assembly, outside, inside, outside);
            AutoTest.check("external blast still protects blocks and entities behind the shell",
                    inward.protectedTargets() && inward.cost() > 0, inward.toString());

            assembly.setIntegrityFraction(1);
            long counted = com.en001.bulwark.core.FieldMetrics.get("blast:contained");
            Result held = blast(level, assembly, inside, outside, inside);
            AutoTest.check("a blast from inside is always contained: outside blocks and entities safe, one integrity deduction",
                    held.protectedTargets() && held.cost() > inward.cost() && com.en001.bulwark.core.FieldMetrics.get("blast:contained") == counted + 1,
                    held.toString());

            assembly.setIntegrityFraction(0.1);
            Result weak = blast(level, assembly, inside, outside, inside);
            AutoTest.check("an internal blast vents when integrity cannot pay for containment",
                    weak.allExposed() && weak.cost() == 0, weak.toString());

            assembly.setIntegrityFraction(1);
            assembly.setGate(gate, true);
            Result open = blast(level, assembly, inside, outside, inside);
            AutoTest.check("an open gate vents internal blasts",
                    open.allExposed() && open.cost() == 0, open.toString());
        } finally {
            assembly.setGate(gate, false);
            assembly.setIntegrityFraction(1);
            PassageStore.set(be, original);
        }
    }

    private static Result blast(ServerLevel level, CoreAssembly assembly, Vec3 source, Vec3 far, Vec3 near) {
        Explosion blast = new Explosion(level, null, source.x, source.y, source.z, 4, false, Explosion.BlockInteraction.DESTROY);
        BlockPos farBlock = BlockPos.containing(far);
        BlockPos nearBlock = BlockPos.containing(near);
        Arrow farEntity = new Arrow(level, far.x, far.y, far.z, new ItemStack(Items.ARROW), null);
        Arrow nearEntity = new Arrow(level, near.x, near.y, near.z, new ItemStack(Items.ARROW), null);
        List<BlockPos> blocks = new ArrayList<>(List.of(farBlock, nearBlock));
        List<Entity> entities = new ArrayList<>(List.of(farEntity, nearEntity));
        double before = assembly.integrity();
        com.en001.bulwark.field.BlastFilter.apply(level, blast, blocks, entities);
        return new Result(blocks.contains(farBlock), entities.contains(farEntity), blocks.contains(nearBlock),
                entities.contains(nearEntity), before - assembly.integrity());
    }

    private record Result(boolean farBlock, boolean farEntity, boolean nearBlock, boolean nearEntity, double cost) {
        boolean protectedTargets() {
            return !farBlock && !farEntity && nearBlock && nearEntity;
        }

        boolean allExposed() {
            return farBlock && farEntity && nearBlock && nearEntity;
        }
    }
}
