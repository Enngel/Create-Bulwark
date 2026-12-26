package com.en001.bulwark.content.generator;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.function.Supplier;

public final class GeneratorFuel {
    private GeneratorFuel() {
    }

    public static int burnTicks(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        return Math.max(0, stack.getBurnTime(RecipeType.SMELTING));
    }

    public static IItemHandler access(Supplier<IItemHandler> route) {
        return new IItemHandler() {
            @Override
            public int getSlots() {
                return 1;
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                IItemHandler fuel = route.get();
                return fuel == null ? ItemStack.EMPTY : fuel.getStackInSlot(slot);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                IItemHandler fuel = route.get();
                return fuel == null ? stack : fuel.insertItem(slot, stack, simulate);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                IItemHandler fuel = route.get();
                if (fuel == null || amount <= 0) {
                    return ItemStack.EMPTY;
                }
                ItemStack in = fuel.getStackInSlot(slot);
                return in.isEmpty() || burnTicks(in) > 0 ? ItemStack.EMPTY : fuel.extractItem(slot, amount, simulate);
            }

            @Override
            public int getSlotLimit(int slot) {
                IItemHandler fuel = route.get();
                return fuel == null ? 0 : fuel.getSlotLimit(slot);
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                IItemHandler fuel = route.get();
                return fuel != null && fuel.isItemValid(slot, stack);
            }
        };
    }
}
