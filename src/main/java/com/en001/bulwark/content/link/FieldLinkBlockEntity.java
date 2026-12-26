package com.en001.bulwark.content.link;

import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.content.module.SmartModuleBlockEntity;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.io.FieldLinks;
import com.en001.bulwark.core.io.IoChannel;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.commons.lang3.tuple.Pair;

import java.util.List;

public class FieldLinkBlockEntity extends SmartModuleBlockEntity {
    private static final int SYNC_GAP_TICKS = 5;

    private ChannelBox mode;
    private LinkBehaviour link;
    private boolean linkInput = true;
    private final InputPort port;
    private int strength;
    private long lastSync = Long.MIN_VALUE / 2;
    private int syncedStrength = -1;

    public FieldLinkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(ModuleType.FIELD_LINK, type, pos, state);
        port = new InputPort(pos);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        mode = ChannelBox.any(this, new FieldLinkSlots.Mode());
        behaviours.add(mode);
    }

    @Override
    public void addBehavioursDeferred(List<BlockEntityBehaviour> behaviours) {
        createLink();
        behaviours.add(link);
    }

    @Override
    public void initialize() {
        super.initialize();
        if (link == null) {
            linkInput = channel().input();
            createLink();
            attachBehaviourLate(link);
        }
    }

    public boolean hasLink() {
        return link != null;
    }

    private void createLink() {
        Pair<ValueBoxTransform, ValueBoxTransform> slots = ValueBoxTransform.Dual.makeSlots(FieldLinkSlots.Frequency::new);
        link = linkInput ? LinkBehaviour.receiver(this, slots, this::onReceived)
                : LinkBehaviour.transmitter(this, slots, this::transmitted);
    }

    private void swapLink(boolean input) {
        LinkBehaviour prev = link;
        removeBehaviour(LinkBehaviour.TYPE);
        linkInput = input;
        createLink();
        if (prev != null) {
            link.copyItemsFrom(prev);
        }
        attachBehaviourLate(link);
    }

    public IoChannel channel() {
        return mode == null ? IoChannel.STANDBY : mode.get().channel();
    }

    public int strength() {
        return strength;
    }

    private void onReceived(int value) {
        if (level == null || level.isClientSide || !channel().input()) {
            return;
        }
        if (value != strength) {
            strength = value;
            setChanged();
        }
    }

    private int transmitted() {
        return channel().input() ? 0 : strength;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl && core() != null && channel().input() && mayCommand(sl, sl.getGameTime())) {
            port.publish(sl, core(), channel(), strength, true);
        }
    }

    @Override
    public void tick() {
        super.tick();
        boolean input = channel().input();
        if (link != null && input != linkInput) {
            swapLink(input);
        }
        if (!(level instanceof ServerLevel sl)) {
            return;
        }
        long now = sl.getGameTime();
        boolean serves = bulwark$connected(now) && mayCommand(sl, now);
        if (serves && input) {
            port.publish(sl, core(), channel(), strength, false);
        } else {
            port.withdraw(sl);
        }
        if (!input) {
            CoreAssembly a = serves ? CoreAssembly.of(sl, core()) : null;
            send(a == null ? 0 : a.ports().get(sl, core(), channel()));
        }
        showStrength(sl, now);
    }

    private void send(int value) {
        if (value != strength) {
            strength = value;
            setChanged();
            if (link != null) {
                link.notifySignalChange();
            }
        }
    }

    private void showStrength(ServerLevel sl, long now) {
        BlockState state = getBlockState();
        boolean lit = strength > 0;
        if (state.hasProperty(FieldLinkBlock.LIT) && state.getValue(FieldLinkBlock.LIT) != lit) {
            sl.setBlock(worldPosition, state.setValue(FieldLinkBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
        if (strength != syncedStrength && now - lastSync >= SYNC_GAP_TICKS) {
            syncedStrength = strength;
            lastSync = now;
            sendData();
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level instanceof ServerLevel sl) {
            port.forget(sl);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        if (link == null && tag.contains(ChannelBox.CREATE_KEY)) {
            linkInput = LinkMode.byId(tag.getInt(ChannelBox.CREATE_KEY)).channel().input();
        }
        super.read(tag, registries, clientPacket);
        strength = tag.getInt("Strength");
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Strength", strength);
    }

    @Override
    public List<Component> brief() {
        return List.of(ChannelText.brief(channel(), strength));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        ChannelText.add(tooltip, channel(), strength);
        return true;
    }
}
