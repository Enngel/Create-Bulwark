package com.en001.bulwark.mixin.xaero.client;

import com.en001.bulwark.client.map.MinimapFields;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.common.minimap.highlight.HighlighterRegistry;

@Mixin(value = HighlighterRegistry.class, remap = false)
public abstract class MinimapHighlighterRegistryMixin {
    @Inject(method = "end", at = @At("HEAD"))
    private void bulwark$addFields(CallbackInfo ci) {
        MinimapFields.addTo((HighlighterRegistry) (Object) this);
    }
}
