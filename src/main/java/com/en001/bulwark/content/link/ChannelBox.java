package com.en001.bulwark.content.link;

import com.en001.bulwark.content.module.SmartModuleBlockEntity;
import com.google.common.collect.ImmutableList;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter.ScrollOptionSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.gui.AllIcons;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;
import java.util.function.Consumer;

public final class ChannelBox extends ScrollOptionBehaviour<LinkMode> {
    static final String CREATE_KEY = "ScrollValue";
    private static final List<LinkMode> INPUTS = LinkMode.all(true);
    private static final List<LinkMode> OUTPUTS = LinkMode.all(false);

    private record Row(String title, List<LinkMode> modes) {
    }

    private final SmartModuleBlockEntity owner;
    private final BehaviourType<?> type;
    private final int id;
    private final String key;
    private final LinkMode initial;
    private final List<Row> rows;
    private Consumer<Player> click = p -> {
    };

    private ChannelBox(SmartModuleBlockEntity owner, String label, ValueBoxTransform slot, BehaviourType<?> type, int id, String key,
                       LinkMode initial, List<Row> rows) {
        super(LinkMode.class, Component.translatable(label), owner, slot);
        this.owner = owner;
        this.type = type;
        this.id = id;
        this.key = key;
        this.initial = initial;
        this.rows = rows;
        this.value = initial.ordinal();
    }

    public static ChannelBox any(SmartModuleBlockEntity owner, ValueBoxTransform slot) {
        return new ChannelBox(owner, "create_bulwark.link.selector", slot, TYPE, 0, CREATE_KEY, LinkMode.STANDBY,
                List.of(new Row("create_bulwark.link.row.listens", INPUTS), new Row("create_bulwark.link.row.sends", OUTPUTS)));
    }

    public static ChannelBox input(SmartModuleBlockEntity owner, ValueBoxTransform slot, BehaviourType<ChannelBox> type) {
        return new ChannelBox(owner, "create_bulwark.signal.input", slot, type, 0, "InputChannel", LinkMode.STANDBY,
                List.of(new Row("create_bulwark.link.row.listens", INPUTS)));
    }

    public static ChannelBox output(SmartModuleBlockEntity owner, ValueBoxTransform slot, BehaviourType<ChannelBox> type) {
        return new ChannelBox(owner, "create_bulwark.signal.output", slot, type, 1, "OutputChannel", LinkMode.INTEGRITY,
                List.of(new Row("create_bulwark.link.row.sends", OUTPUTS)));
    }

    public ChannelBox onClick(Consumer<Player> click) {
        this.click = click;
        return this;
    }

    @Override
    public BehaviourType<?> getType() {
        return type;
    }

    @Override
    public int netId() {
        return id;
    }

    @Override
    public String getClipboardKey() {
        return CREATE_KEY.equals(key) ? super.getClipboardKey() : key;
    }

    @Override
    public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(nbt, registries, clientPacket);
        nbt.putInt(key, value);
    }

    @Override
    public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(nbt, registries, clientPacket);
        value = nbt.contains(key) ? LinkMode.byId(nbt.getInt(key)).ordinal() : initial.ordinal();
    }

    private LinkMode at(ValueSettings v) {
        List<LinkMode> row = rows.get(Math.max(0, Math.min(rows.size() - 1, v.row()))).modes();
        return row.get(Math.max(0, Math.min(row.size() - 1, v.value())));
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hit) {
        ImmutableList.Builder<Component> titles = ImmutableList.builder();
        int widest = 0;
        for (Row row : rows) {
            titles.add(Component.translatable(row.title()));
            widest = Math.max(widest, row.modes().size());
        }
        return new ValueSettingsBoard(label, widest - 1, 1, titles.build(), new ScrollOptionSettingsFormatter(LinkMode.values()) {
            @Override
            public MutableComponent format(ValueSettings v) {
                return Component.translatable(at(v).getTranslationKey());
            }

            @Override
            public AllIcons getIcon(ValueSettings v) {
                return at(v).getIcon();
            }
        });
    }

    @Override
    public ValueSettings getValueSettings() {
        for (int i = 0; i < rows.size(); i++) {
            int at = rows.get(i).modes().indexOf(get());
            if (at >= 0) {
                return new ValueSettings(i, at);
            }
        }
        return new ValueSettings(0, 0);
    }

    @Override
    public void setValueSettings(Player player, ValueSettings settings, boolean ctrl) {
        if (owner.mayBeUsedBy(player) && !settings.equals(getValueSettings())) {
            setValue(at(settings).ordinal());
            playFeedbackSound(this);
        }
    }

    @Override
    public void onShortInteract(Player player, InteractionHand hand, Direction side, BlockHitResult hit) {
        super.onShortInteract(player, hand, side, hit);
        if (player.getItemInHand(hand).isEmpty()) {
            click.accept(player);
        }
    }
}
