package com.en001.bulwark.content.module;

import com.en001.bulwark.client.GoggleText;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.FieldAccessService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class PatternProjectorBlockEntity extends BulwarkModuleBlockEntity {
    private String styleId = "";
    private int color = -1;
    private float opacity = 1f, speed = 1f, scale = 1f;
    private ItemStack card = ItemStack.EMPTY;

    public PatternProjectorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public String styleId() {
        return styleId;
    }

    public int color() {
        return color;
    }

    public float opacity() {
        return opacity;
    }

    public float speed() {
        return speed;
    }

    public float scale() {
        return scale;
    }

    public ItemStack card() {
        return card;
    }

    public String cardStyle() {
        String s = card.isEmpty() ? null : StyleCardItem.style(card);
        return s == null ? "" : s;
    }

    public ItemStack swapCard(ItemStack in) {
        ItemStack old = card;
        card = in.isEmpty() ? ItemStack.EMPTY : in.copyWithCount(1);
        String s = StyleCardItem.style(card);
        if (s != null) {
            styleId = s;
        }
        changed();
        BulwarkCoreHolder h = holder();
        if (h != null && s != null) {
            h.bulwark$assembly().writeStyleId(s);
        }
        return old;
    }

    public void apply(String style, int color, float opacity, float speed, float scale) {
        String card = cardStyle();
        this.styleId = !card.isEmpty() ? card : style == null || style.length() > 120 ? "" : style;
        this.color = com.en001.bulwark.core.StyleLimits.color(color);
        this.opacity = com.en001.bulwark.core.StyleLimits.opacity(opacity);
        this.speed = com.en001.bulwark.core.StyleLimits.speed(speed);
        this.scale = com.en001.bulwark.core.StyleLimits.scale(scale);
        changed();
        writeToCore();
    }

    public void mirror(String style, int color, float opacity, float speed, float scale) {
        String sid = style == null ? "" : style;
        int c = com.en001.bulwark.core.StyleLimits.color(color);
        float o = com.en001.bulwark.core.StyleLimits.opacity(opacity);
        float sp = com.en001.bulwark.core.StyleLimits.speed(speed);
        float sc = com.en001.bulwark.core.StyleLimits.scale(scale);
        if (sid.equals(styleId) && c == this.color && o == this.opacity && sp == this.speed && sc == this.scale) {
            return;
        }
        styleId = sid;
        this.color = c;
        this.opacity = o;
        this.speed = sp;
        this.scale = sc;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private BulwarkCoreHolder holder() {
        return level instanceof ServerLevel server
                && FieldAccessService.loaded(server, bulwark$core()) instanceof BulwarkCoreHolder h
                && worldPosition.equals(h.bulwark$assembly().projectorPos()) ? h : null;
    }

    protected void writeToCore() {
        BulwarkCoreHolder h = holder();
        if (h != null) {
            h.bulwark$assembly().writeStyleId(styleId);
            h.bulwark$assembly().writeLook(color, opacity, speed, scale);
        }
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            BulwarkCoreHolder h = holder();
            if (h != null) {
                h.bulwark$assembly().forceSync();
            }
        }
    }

    private void write(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("Style", styleId);
        tag.putInt("Color", color);
        tag.putFloat("Opacity", opacity);
        tag.putFloat("Speed", speed);
        tag.putFloat("Scale", scale);
        if (!card.isEmpty()) {
            tag.put("Card", card.save(registries));
        }
    }

    private void read(CompoundTag tag, HolderLookup.Provider registries) {
        styleId = com.en001.bulwark.visual.StyleIds.canonical(tag.getString("Style"));
        color = tag.contains("Color") ? com.en001.bulwark.core.StyleLimits.color(tag.getInt("Color")) : -1;
        opacity = tag.contains("Opacity") ? com.en001.bulwark.core.StyleLimits.opacity(tag.getFloat("Opacity")) : 1f;
        speed = tag.contains("Speed") ? com.en001.bulwark.core.StyleLimits.speed(tag.getFloat("Speed")) : 1f;
        scale = tag.contains("Scale") ? com.en001.bulwark.core.StyleLimits.scale(tag.getFloat("Scale")) : 1f;
        card = tag.contains("Card") ? ItemStack.parseOptional(registries, tag.getCompound("Card")) : ItemStack.EMPTY;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        read(tag, registries);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        write(tag, registries);
        return tag;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        GoggleText.style(styleId, color, opacity, speed, scale, tooltip);
        return true;
    }
}
