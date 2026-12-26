package com.en001.bulwark.content.shape;

import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.content.module.BulwarkModuleBlockEntity;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.shape.ShieldTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class ShapeLensBlockEntity extends BulwarkModuleBlockEntity implements ShapeSource {
    private String typeId = "";
    private ItemStack card = ItemStack.EMPTY;
    private ItemStack perkCard = ItemStack.EMPTY;
    private double size = 1.0;

    public ShapeLensBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public String typeId() {
        return typeId;
    }

    public ItemStack card() {
        return card;
    }

    public ItemStack perkCard() {
        return perkCard;
    }

    public String perkId() {
        return PerkCardItem.perkId(perkCard);
    }

    public ItemStack swapPerkCard(ItemStack in) {
        ItemStack previous = perkCard;
        perkCard = PerkCardItem.perkId(in).isEmpty() ? ItemStack.EMPTY : in.copyWithCount(1);
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            updateFieldPerk(perkId());
        }
        return previous;
    }

    void updateFieldPerk(String id) {
        BulwarkCoreHolder h = holder();
        if (h != null) {
            h.bulwark$assembly().shape().setPerk(id);
            h.bulwark$assembly().forceSync();
        }
    }

    @Override
    public String shapeTypeId() {
        return typeId;
    }

    @Override
    public net.minecraft.core.Direction aim() {
        return getBlockState().hasProperty(ShapeLensBlock.FACING) ? getBlockState().getValue(ShapeLensBlock.FACING)
                : net.minecraft.core.Direction.NORTH;
    }

    @Override
    public void setShapeType(String id) {
        setType(id);
    }

    @Override
    public double sizeScale() {
        return size;
    }

    @Override
    public void setSizeScale(double s) {
        size = ShapeSource.clampSize(s);
        changed();
        BulwarkCoreHolder h = holder();
        if (h != null) {
            h.bulwark$assembly().writeShapeSize(size);
        }
    }

    public void mirrorSize(double s) {
        double v = ShapeSource.clampSize(s);
        if (Math.abs(v - size) < 1.0e-4) {
            return;
        }
        size = v;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void setType(String id) {
        typeId = id == null ? "" : id;
        changed();
        writeType();
    }

    private BulwarkCoreHolder holder() {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        return FieldAccessService.loaded(server, bulwark$core()) instanceof BulwarkCoreHolder h
                && worldPosition.equals(h.bulwark$assembly().lensPos()) ? h : null;
    }

    private void writeType() {
        BulwarkCoreHolder h = holder();
        if (h != null) {
            h.bulwark$assembly().writeLensType(typeId);
        }
    }

    public ItemStack swapCard(ItemStack in) {
        ItemStack old = card;
        card = in.isEmpty() ? ItemStack.EMPTY : in.copyWithCount(1);
        String t = ShapeCardItem.type(card);
        typeId = t == null ? "" : t;
        changed();
        writeType();
        return old;
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            BulwarkCoreHolder h = holder();
            if (h != null) {
                h.bulwark$assembly().forceSync();
                h.bulwark$assembly().shape().invalidate();
            }
        }
    }

    private void write(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("ShieldType", typeId);
        tag.putDouble("Size", size);
        if (!card.isEmpty()) {
            tag.put("Card", card.save(registries));
        }
        if (!perkCard.isEmpty()) {
            tag.put("PerkCard", perkCard.save(registries));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        typeId = tag.getString("ShieldType");
        size = tag.contains("Size") ? ShapeSource.clampSize(tag.getDouble("Size")) : 1.0;
        card = tag.contains("Card") ? ItemStack.parseOptional(registries, tag.getCompound("Card")) : ItemStack.EMPTY;
        ItemStack storedPerk = ItemStack.parseOptional(registries, tag.getCompound("PerkCard"));
        perkCard = PerkCardItem.perkId(storedPerk).isEmpty() ? ItemStack.EMPTY : storedPerk.copyWithCount(1);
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
        String perk = perkId();
        tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.shape.lens_perk",
                perk.isEmpty() ? Component.translatable("create_bulwark.shape.lens_no_perk") : PerkCardItem.perkName(perk)))
                .withStyle(ChatFormatting.GOLD));
        if (typeId.isEmpty()) {
            tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.shape.lens_empty")).withStyle(ChatFormatting.GOLD));
            return true;
        }
        tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.shape.goggles_type", ShapeText.name(typeId)))
                .withStyle(ChatFormatting.AQUA));
        BlockPos core = bulwark$field();
        CoreStatusPayload p = core == null ? null : ClientCoreCache.get(core);
        if (p != null && p.coverage() >= 0) {
            tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.shape.goggles_coverage",
                    Math.round(p.coverage() * 1000) / 10.0 + "%")).withStyle(p.coverage() >= 0.9995 ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        }
        java.util.List<Component> lines = new java.util.ArrayList<>();
        ShapeText.describe(typeId, ShieldTypes.get(typeId), lines, isPlayerSneaking);
        for (Component c : lines) {
            tooltip.add(Component.literal("    ").append(c));
        }
        tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.shape.lens_hint")).withStyle(ChatFormatting.DARK_GRAY));
        return true;
    }
}
