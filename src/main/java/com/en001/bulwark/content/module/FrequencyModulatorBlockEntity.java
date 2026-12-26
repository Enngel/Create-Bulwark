package com.en001.bulwark.content.module;

import com.en001.bulwark.client.GoggleText;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class FrequencyModulatorBlockEntity extends BulwarkModuleBlockEntity {
    private ItemStack first = ItemStack.EMPTY;
    private ItemStack second = ItemStack.EMPTY;

    public FrequencyModulatorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void setSlot(boolean firstSlot, ItemStack stack) {
        ItemStack one = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        if (firstSlot) {
            first = one;
        } else {
            second = one;
        }
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public String frequencyKey() {
        if (first.isEmpty() && second.isEmpty()) {
            return "";
        }
        return id(first) + "+" + id(second);
    }

    public int dialDetent(boolean firstSlot) {
        ItemStack s = firstSlot ? first : second;
        return s.isEmpty() ? -1 : MachineMotion.dialDetent(id(s));
    }

    private static String id(ItemStack s) {
        return s.isEmpty() ? "-" : BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!first.isEmpty()) {
            tag.put("FreqA", first.save(registries));
        }
        if (!second.isEmpty()) {
            tag.put("FreqB", second.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        first = tag.contains("FreqA") ? ItemStack.parseOptional(registries, tag.getCompound("FreqA")) : ItemStack.EMPTY;
        second = tag.contains("FreqB") ? ItemStack.parseOptional(registries, tag.getCompound("FreqB")) : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        if (!first.isEmpty()) {
            tag.put("FreqA", first.save(registries));
        }
        if (!second.isEmpty()) {
            tag.put("FreqB", second.save(registries));
        }
        return tag;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        GoggleText.frequency(first, second, tooltip);
        return true;
    }
}
