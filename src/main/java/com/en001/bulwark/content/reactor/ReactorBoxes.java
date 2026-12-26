package com.en001.bulwark.content.reactor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

final class ReactorBoxes {
    private ReactorBoxes() {
    }

    static final class Front extends ValueBoxTransform {
        private final double x, y, depth;

        Front(double x, double y, double depth) {
            this.x = x;
            this.y = y;
            this.depth = depth;
        }

        private static float angle(BlockState state) {
            return AngleHelper.horizontalAngle(state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                    ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.SOUTH);
        }

        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            return VecHelper.rotateCentered(VecHelper.voxelSpace(x, y, depth), angle(state), Direction.Axis.Y);
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            ms.mulPose(Axis.YP.rotationDegrees(angle(state) + 180f));
        }

        @Override
        public float getScale() {
            return 0.4f;
        }
    }

    static final class Number extends ScrollValueBehaviour {
        private final Predicate<Player> may;

        Number(Component label, SmartBlockEntity be, ValueBoxTransform slot, Predicate<Player> may) {
            super(label, be, slot);
            this.may = may;
        }

        @Override
        public void setValueSettings(Player player, ValueSettings settings, boolean ctrl) {
            if (may.test(player)) {
                super.setValueSettings(player, settings, ctrl);
            }
        }
    }

    static final class Option<E extends Enum<E> & INamedIconOptions> extends ScrollOptionBehaviour<E> {
        static final BehaviourType<Option<?>> OPTION = new BehaviourType<>("bulwark_reactor_option");
        private final int modes;
        private final Predicate<Player> may;

        Option(Class<E> type, Component label, SmartBlockEntity be, ValueBoxTransform slot, Predicate<Player> may) {
            super(type, label, be, slot);
            this.may = may;
            this.modes = type.getEnumConstants().length;
        }

        @Override
        public BehaviourType<?> getType() {
            return OPTION;
        }

        @Override
        public int netId() {
            return 1;
        }

        @Override
        public void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
            CompoundTag own = new CompoundTag();
            super.write(own, registries, clientPacket);
            tag.put("Option", own);
        }

        @Override
        public void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
            super.read(tag.getCompound("Option"), registries, clientPacket);
            if (value < 0 || value >= modes) {
                value = 0;
            }
        }

        @Override
        public void setValueSettings(Player player, ValueSettings settings, boolean ctrl) {
            if (may.test(player)) {
                super.setValueSettings(player, settings, ctrl);
            }
        }
    }
}
