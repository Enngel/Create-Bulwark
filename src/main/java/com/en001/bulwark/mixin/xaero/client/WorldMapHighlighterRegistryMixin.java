package com.en001.bulwark.mixin.xaero.client;

import com.en001.bulwark.client.map.WorldMapFields;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.map.highlight.HighlighterRegistry;

@Mixin(value = HighlighterRegistry.class, remap = false)
public abstract class WorldMapHighlighterRegistryMixin {
    @Inject(method = "end", at = @At("HEAD"))
    private void bulwark$addFields(CallbackInfo ci) {
        WorldMapFields.addTo((HighlighterRegistry) (Object) this);
    }
}
