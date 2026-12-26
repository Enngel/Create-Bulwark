package com.en001.bulwark.content.link;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class FieldLinkSlots {
    private static final double FACE_Z = 15.05;

    private FieldLinkSlots() {
    }

    static Direction facing(BlockState state) {
        return state.hasProperty(FieldLinkBlock.FACING) ? state.getValue(FieldLinkBlock.FACING) : Direction.SOUTH;
    }

    static Vec3 onFront(BlockState state, double x, double y) {
        return VecHelper.rotateCentered(VecHelper.voxelSpace(x, y, FACE_Z), AngleHelper.horizontalAngle(facing(state)), Direction.Axis.Y);
    }

    static void faceFront(BlockState state, PoseStack ms) {
        ms.mulPose(Axis.YP.rotationDegrees(AngleHelper.horizontalAngle(facing(state)) + 180f));
    }

    public static class Frequency extends ValueBoxTransform.Dual {
        public Frequency(boolean first) {
            super(first);
        }

        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            return onFront(state, isFirst() ? 5.5 : 10.5, 10.5);
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            faceFront(state, ms);
        }

        @Override
        public float getScale() {
            return 0.4975f;
        }
    }

    public static class Mode extends ValueBoxTransform {
        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            return onFront(state, 8, 4.5);
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            faceFront(state, ms);
        }
    }
}
