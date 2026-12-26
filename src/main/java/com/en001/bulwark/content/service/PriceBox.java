package com.en001.bulwark.content.service;

import com.google.common.collect.ImmutableList;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

final class PriceBox extends ScrollValueBehaviour {
    private final ServiceMeterBlockEntity meter;

    PriceBox(ServiceMeterBlockEntity meter, ValueBoxTransform slot) {
        super(Component.translatable("create_bulwark.meter.price"), meter, slot);
        this.meter = meter;
        between(1, MeterRules.MINUTES + MeterRules.HOURS);
        value = MeterRules.DEFAULT_PRICE;
        withFormatter(PriceBox::shortText);
    }

    private static String shortText(int price) {
        return price <= MeterRules.MINUTES ? price + "m" : price - MeterRules.MINUTES + "h";
    }

    static MutableComponent text(int price) {
        return price <= MeterRules.MINUTES ? Component.translatable("create_bulwark.meter.minutes", price)
                : Component.translatable("create_bulwark.meter.hours", price - MeterRules.MINUTES);
    }

    private static int price(ValueSettings v) {
        return v.row() == 0 ? Math.max(1, Math.min(MeterRules.MINUTES, v.value()))
                : MeterRules.MINUTES + Math.max(1, Math.min(MeterRules.HOURS, v.value()));
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
        return new ValueSettingsBoard(label, MeterRules.MINUTES, 10,
                ImmutableList.of(Component.translatable("create_bulwark.meter.row.minutes"), Component.translatable("create_bulwark.meter.row.hours")),
                new ValueSettingsFormatter(v -> text(price(v))));
    }

    @Override
    public ValueSettings getValueSettings() {
        return value <= MeterRules.MINUTES ? new ValueSettings(0, value) : new ValueSettings(1, value - MeterRules.MINUTES);
    }

    @Override
    public void setValueSettings(Player player, ValueSettings settings, boolean ctrl) {
        if (meter.mayBeUsedBy(player) && price(settings) != value) {
            setValue(price(settings));
            playFeedbackSound(this);
        }
    }
}
