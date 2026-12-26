package com.en001.bulwark.content.module;

import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.SectorModel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Locale;

public class SectorDistributorBlockEntity extends BulwarkModuleBlockEntity {
    private final int[] shares = new int[SectorModel.COUNT];
    private final String[] styles = {"", "", "", "", "", ""};
    private int lastFaces;

    public SectorDistributorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public double[] weights() {
        boolean any = false;
        double[] w = new double[SectorModel.COUNT];
        for (int i = 0; i < SectorModel.COUNT; i++) {
            w[i] = shares[i];
            any |= shares[i] > 0;
        }
        return any ? w : null;
    }

    public int[] shares() {
        return shares.clone();
    }

    public String[] styles() {
        return styles.clone();
    }

    public void apply(int[] newShares, List<String> newStyles) {
        for (int i = 0; i < SectorModel.COUNT; i++) {
            shares[i] = newShares != null && i < newShares.length ? Math.max(0, Math.min(100, newShares[i])) : 0;
            String st = newStyles != null && i < newStyles.size() && newStyles.get(i) != null ? newStyles.get(i).trim() : "";
            styles[i] = st.length() > 96 ? "" : st.toLowerCase(Locale.ROOT).replace(",", "");
        }
        setChanged();
        if (level instanceof ServerLevel sl) {
            sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            CoreAssembly a = assembly(sl);
            if (a != null) {
                a.forceSync();
            }
        }
    }

    public void redstone(ServerLevel level) {
        int faces = 0;
        for (Direction d : Direction.values()) {
            if (level.getSignal(worldPosition.relative(d), d) > 0) {
                faces |= 1 << d.ordinal();
            }
        }
        int rising = faces & ~lastFaces;
        lastFaces = faces;
        if (rising == 0) {
            return;
        }
        CoreAssembly a = assembly(level);
        if (a == null) {
            return;
        }
        for (Direction d : Direction.values()) {
            if ((rising & (1 << d.ordinal())) != 0) {
                int sector = a.sectorToward(d.getStepX(), d.getStepY(), d.getStepZ());
                if (a.boostSector(sector)) {
                    level.playSound(null, worldPosition, com.en001.bulwark.registry.BulwarkSounds.FIELD_REDISTRIBUTE.get(),
                            SoundSource.BLOCKS, 0.9f, 1.0f);
                }
                break;
            }
        }
    }

    private CoreAssembly assembly(ServerLevel level) {
        BlockPos core = bulwark$core();
        if (core == null || !level.isLoaded(core) || !(level.getBlockEntity(core) instanceof BulwarkCoreHolder h)) {
            return null;
        }
        return h.bulwark$assembly();
    }

    private void write(CompoundTag tag) {
        tag.putIntArray("Shares", shares);
        ListTag list = new ListTag();
        for (String s : styles) {
            list.add(StringTag.valueOf(s));
        }
        tag.put("Styles", list);
    }

    private void read(CompoundTag tag) {
        int[] s = tag.getIntArray("Shares");
        for (int i = 0; i < SectorModel.COUNT; i++) {
            shares[i] = i < s.length ? Math.max(0, Math.min(100, s[i])) : 0;
        }
        ListTag list = tag.getList("Styles", 8);
        for (int i = 0; i < SectorModel.COUNT; i++) {
            styles[i] = i < list.size() ? list.getString(i) : "";
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag);
        tag.putInt("Faces", lastFaces);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        read(tag);
        lastFaces = tag.getInt("Faces");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        write(tag);
        return tag;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        double[] w = SectorModel.normalized(weights());
        for (int i = 0; i < SectorModel.COUNT; i++) {
            Component line = Component.literal("    ")
                    .append(Component.translatable("create_bulwark.sector." + SectorModel.IDS[i]))
                    .append(Component.literal(String.format(Locale.ROOT, ": %.0f %%", w[i] * 100)).withStyle(ChatFormatting.AQUA));
            if (!styles[i].isEmpty()) {
                line = line.copy().append(Component.literal("  " + styles[i].replaceFirst("^.*:", "")).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            tooltip.add(line);
        }
        return true;
    }
}
