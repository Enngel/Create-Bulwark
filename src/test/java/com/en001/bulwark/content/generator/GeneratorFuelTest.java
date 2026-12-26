package com.en001.bulwark.content.generator;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class GeneratorFuelTest {
    @Test
    void aCachedPipeCanConnectBeforeLoadAndSurviveControllerReplacement() {
        var route = new AtomicReference<IItemHandler>();
        IItemHandler pipe = GeneratorFuel.access(route::get);
        assertEquals(1, pipe.getSlots());
        assertEquals(0, pipe.getSlotLimit(0));
        assertFalse(pipe.isItemValid(0, null));

        var first = new Slot();
        route.set(first);
        assertTrue(pipe.isItemValid(0, null));
        assertEquals(64, pipe.getSlotLimit(0));
        pipe.insertItem(0, null, true);
        assertEquals(1, first.simulations);
        assertEquals(0, first.transfers);

        route.set(null);
        pipe.insertItem(0, null, false);
        assertEquals(0, first.transfers, "unloaded inventory");
        assertEquals(0, pipe.getSlotLimit(0));

        var second = new Slot();
        route.set(second);
        pipe.insertItem(0, null, false);
        assertEquals(1, second.transfers);
        assertEquals(0, first.transfers);
    }

    private static final class Slot implements IItemHandler {
        int simulations, transfers;

        public int getSlots() { return 1; }
        public int getSlotLimit(int slot) { return 64; }
        public boolean isItemValid(int slot, ItemStack stack) { return true; }
        public ItemStack getStackInSlot(int slot) { throw new AssertionError("unexpected read"); }
        public ItemStack extractItem(int slot, int amount, boolean simulate) { throw new AssertionError("unexpected extraction"); }

        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            assertEquals(0, slot);
            if (simulate) {
                simulations++;
            } else {
                transfers++;
            }
            return stack;
        }
    }
}
