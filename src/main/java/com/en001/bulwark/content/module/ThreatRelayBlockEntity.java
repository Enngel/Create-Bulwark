package com.en001.bulwark.content.module;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.client.GoggleText;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import java.util.List;

public class ThreatRelayBlockEntity extends BulwarkModuleBlockEntity {
    private boolean network;
    private int hostiles;
    private int friendlies;
    private double nearest = -1;
    private float bearing;
    private Vec3 nearestHostilePos;
    private long lastHostileTick = Long.MIN_VALUE / 2;
    private int lastSentHash;

    public ThreatRelayBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel sl) || sl.getGameTime() % 10 != 0) {
            return;
        }
        boolean radar = ModList.get().isLoaded("create_radar");
        Object pic = null;
        if (radar) {
            Vec3 origin = WorldPos.of(sl, Vec3.atCenterOf(worldPosition));
            pic = com.en001.bulwark.compat.radar.RadarCompat.scan(sl, worldPosition, origin,
                    BulwarkConfig.get(BulwarkConfig.THREAT_RANGE));
        }
        if (pic instanceof com.en001.bulwark.compat.radar.RadarCompat.Picture p) {
            network = true;
            hostiles = p.hostiles();
            friendlies = p.friendlies();
            nearest = p.nearestHostile();
            if (hostiles > 0) {
                lastHostileTick = sl.getGameTime();
                if (p.nearestHostilePos() != null) {
                    bearing = localBearing(sl, p.nearestHostilePos());
                }
                nearestHostilePos = p.nearestHostilePos();
            } else {
                nearestHostilePos = null;
            }
        } else {
            network = false;
            hostiles = 0;
            friendlies = 0;
            nearest = -1;
            nearestHostilePos = null;
        }
        int comparator = Math.min(15, hostiles);
        if (comparator != comparator()) {
            setComparator(comparator);
            sl.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        int h = java.util.Objects.hash(network, hostiles, friendlies, (int) nearest, Math.round(bearing / 5f));
        if (h != lastSentHash) {
            lastSentHash = h;
            sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private float localBearing(ServerLevel sl, Vec3 target) {
        Vec3 c = Vec3.atCenterOf(worldPosition);
        Vec3 o = WorldPos.of(sl, c);
        Vec3 ex = WorldPos.of(sl, c.add(1, 0, 0)).subtract(o);
        Vec3 ez = WorldPos.of(sl, c.add(0, 0, 1)).subtract(o);
        Vec3 d = target.subtract(o);
        return (float) MachineMotion.dishYaw(d.dot(ex), d.dot(ez));
    }

    public Vec3 nearestHostilePos() {
        return nearestHostilePos;
    }

    public double nearestHostileDistance() {
        return network && hostiles > 0 && nearest >= 0 ? nearest : -1;
    }

    public boolean tracking() {
        return network && hostiles > 0;
    }

    public float bearing() {
        return bearing;
    }

    public boolean hasNetwork() {
        return network;
    }

    public boolean wantsStandby(long now) {
        return network && hostiles == 0 && now - lastHostileTick > BulwarkConfig.get(BulwarkConfig.THREAT_QUIET_TICKS);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("Net", network);
        tag.putInt("Hostiles", hostiles);
        tag.putInt("Friendlies", friendlies);
        tag.putDouble("Nearest", nearest);
        tag.putFloat("Bearing", bearing);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        network = tag.getBoolean("Net");
        hostiles = tag.getInt("Hostiles");
        friendlies = tag.getInt("Friendlies");
        nearest = tag.getDouble("Nearest");
        bearing = tag.getFloat("Bearing");
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket pkt,
                             HolderLookup.Provider registries) {
        handleUpdateTag(pkt.getTag(), registries);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        GoggleText.threatRelay(network, hostiles, friendlies, nearest, tooltip);
        return true;
    }
}
