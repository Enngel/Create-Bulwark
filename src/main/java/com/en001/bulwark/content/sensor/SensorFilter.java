package com.en001.bulwark.content.sensor;

import com.en001.bulwark.content.module.ModuleValueBox;
import com.google.common.collect.ImmutableList;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

final class SensorFilter extends ScrollValueBehaviour {
    private static final int STRENGTHS = 16;
    private final ImpactSensorBlockEntity sensor;

    SensorFilter(ImpactSensorBlockEntity sensor) {
        super(Component.translatable("create_bulwark.sensor.filter"), sensor, new ModuleValueBox(8, 6, 0.5f));
        this.sensor = sensor;
        between(0, ImpactClass.values().length * STRENGTHS - 1);
    }

    ImpactClass listens() {
        return ImpactClass.byId(value / STRENGTHS);
    }

    int minimum() {
        return Math.max(1, value % STRENGTHS);
    }

    @Override
    public String formatValue() {
        return minimum() + "+";
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
        ImmutableList.Builder<Component> rows = ImmutableList.builder();
        for (ImpactClass c : ImpactClass.values()) {
            rows.add(Component.translatable(c.key()));
        }
        return new ValueSettingsBoard(label, STRENGTHS - 1, 5, rows.build(),
                new ValueSettingsFormatter(v -> Component.literal(Math.max(1, v.value()) + "+")));
    }

    @Override
    public ValueSettings getValueSettings() {
        return new ValueSettings(listens().ordinal(), minimum());
    }

    @Override
    public void setValueSettings(Player player, ValueSettings settings, boolean ctrl) {
        if (!sensor.mayBeSetBy(player)) {
            return;
        }
        int next = Math.max(0, Math.min(ImpactClass.values().length - 1, settings.row())) * STRENGTHS
                + Math.max(1, Math.min(STRENGTHS - 1, settings.value()));
        if (next != value) {
            setValue(next);
            playFeedbackSound(this);
        }
    }

    @Override
    public void onShortInteract(Player player, InteractionHand hand, Direction side, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && sensor.mayBeSetBy(player) && player.getItemInHand(hand).isEmpty()
                && sensor.getBlockState().getBlock() instanceof ImpactSensorBlock b) {
            b.cycle(p.serverLevel(), getPos(), sensor.getBlockState(), p);
        }
    }
}
