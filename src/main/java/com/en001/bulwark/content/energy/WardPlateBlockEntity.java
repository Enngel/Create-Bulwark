package com.en001.bulwark.content.energy;

import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.module.ModuleLink;
import com.en001.bulwark.content.module.ModuleLinks;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.FieldReport;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class WardPlateBlockEntity extends SmartBlockEntity implements BulwarkModule, IHaveGoggleInformation {
    private final ModuleLink link = new ModuleLink();
    private boolean spare;
    private int signal;
    private FieldReport.Ward posed;
    public float shown;

    public WardPlateBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public void pose(FieldReport.Ward ward) {
        posed = ward;
    }

    public int comparator() {
        return signal;
    }

    public FieldReport.Ward ward() {
        if (posed != null) {
            return posed;
        }
        CoreStatusPayload p = bulwark$field() == null || spare ? null : com.en001.bulwark.client.ClientCoreCache.get(bulwark$field());
        return p == null || !p.bulwark() || p.report() == null ? null : p.report().ward();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl) || Math.floorMod(sl.getGameTime() + worldPosition.asLong(), 20) != 0) {
            return;
        }
        long now = sl.getGameTime();
        CoreAssembly a = link.live(now) && sl.isLoaded(link.core()) ? CoreAssembly.of(sl, link.core()) : null;
        boolean mine = a != null && a.linked() && a.wardAt(worldPosition, link.core(), now);
        if (spare != (a != null && !mine)) {
            spare = !spare;
            sendData();
        }
        int s = mine ? (int) Math.ceil(a.wardFill() * 15 - 1e-6) : 0;
        if (s != signal) {
            signal = s;
            setChanged();
            sl.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    @Override
    public ModuleType bulwark$type() {
        return ModuleType.WARD_PLATE;
    }

    @Override
    public ModuleLink bulwark$link() {
        return link;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ModuleLinks.loaded(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        link.writeLong(tag, "Core");
        tag.putByte("Signal", (byte) signal);
        if (clientPacket) {
            tag.putBoolean("Spare", spare);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        link.read(tag, "Core");
        signal = Math.max(0, Math.min(15, tag.getByte("Signal")));
        if (clientPacket) {
            spare = tag.getBoolean("Spare");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        line(tooltip, Component.translatable("block.create_bulwark.ward_plate"), ChatFormatting.WHITE);
        FieldReport.Ward w = ward();
        if (spare) {
            line(tooltip, Component.translatable("create_bulwark.ward.spare"), ChatFormatting.RED);
        } else if (w == null || !w.present()) {
            line(tooltip, Component.translatable("create_bulwark.energy_port.goggles_unlinked"), ChatFormatting.RED);
        } else if (w.holding()) {
            line(tooltip, Component.translatable("create_bulwark.ward.holding", Math.round(w.fill() * 100)), ChatFormatting.GOLD);
        } else {
            line(tooltip, Component.translatable("create_bulwark.ward.radius", Math.round(w.radius())), ChatFormatting.AQUA);
            boolean ready = w.fill() >= 0.5f;
            line(tooltip, Component.translatable(ready ? "create_bulwark.ward.ready" : "create_bulwark.ward.charging", Math.round(w.fill() * 100)),
                    ready ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        }
        return true;
    }

    private static void line(List<Component> tooltip, MutableComponent c, ChatFormatting colour) {
        tooltip.add(Component.literal("    ").append(c.withStyle(colour)));
    }
}
