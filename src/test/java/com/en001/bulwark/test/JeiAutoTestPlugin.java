package com.en001.bulwark.test;

import com.en001.bulwark.Bulwark;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

@JeiPlugin
public final class JeiAutoTestPlugin implements IModPlugin {
    private static volatile IJeiRuntime runtime;

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "autotest");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    static String filter(String text) {
        IJeiRuntime r = runtime;
        if (r == null) {
            return "runtime unavailable";
        }
        r.getIngredientFilter().setFilterText(text);
        if (text.isEmpty()) {
            return "cleared";
        }
        List<ItemStack> stacks = r.getIngredientFilter().getFilteredItemStacks();
        long ours = stacks.stream().filter(s -> Bulwark.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace())).count();
        return "filter='" + text + "' stacks=" + stacks.size() + " create_bulwark=" + ours;
    }
}
