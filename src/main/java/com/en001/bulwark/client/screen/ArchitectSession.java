package com.en001.bulwark.client.screen;

import com.en001.bulwark.content.architect.ArchitectTableBlockEntity;
import com.en001.bulwark.network.ArchitectApplyPayload;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class ArchitectSession {
    final BlockPos table, core;
    private final Supplier<BlockPos> linkedCore;
    private final Consumer<CustomPacketPayload> outgoing;
    boolean dirtyLook, dirtyShape;

    static ArchitectSession open(BlockPos table, BlockPos core) {
        Minecraft mc = Minecraft.getInstance();
        var level = mc.level;
        var original = level == null ? null : level.getBlockEntity(table);
        return new ArchitectSession(table, core, () -> {
            if (level == null || level != mc.level || mc.player == null
                    || !(original instanceof ArchitectTableBlockEntity be) || be.isRemoved()
                    || level.getBlockEntity(table) != be) {
                return null;
            }
            Vec3 player = WorldPos.of(level, mc.player.position());
            Vec3 target = WorldPos.of(level, Vec3.atCenterOf(table));
            return player.distanceToSqr(target) <= 8 * 8 ? be.bulwark$field() : null;
        }, PacketDistributor::sendToServer);
    }

    ArchitectSession(BlockPos table, BlockPos core, Supplier<BlockPos> linkedCore, Consumer<CustomPacketPayload> outgoing) {
        this.table = table.immutable();
        this.core = core.immutable();
        this.linkedCore = linkedCore;
        this.outgoing = outgoing;
    }

    boolean connected() {
        return core.equals(linkedCore.get());
    }

    boolean send(CustomPacketPayload payload) {
        if (!connected()) {
            return false;
        }
        outgoing.accept(payload);
        return true;
    }

    boolean apply(BiFunction<Boolean, Boolean, ArchitectApplyPayload> edit) {
        if (!(dirtyLook || dirtyShape) || !send(edit.apply(dirtyLook, dirtyShape))) {
            return false;
        }
        dirtyLook = dirtyShape = false;
        return true;
    }
}
