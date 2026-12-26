package com.en001.bulwark.client.visual;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.visual.VisualDefs.LayerDef;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public final class ProceduralTextures {
    public record Tex(ResourceLocation id, float aspect) {
    }

    private static final Map<String, Tex> CACHE = new HashMap<>();

    private ProceduralTextures() {
    }

    public static synchronized void clear() {
        Minecraft mc = Minecraft.getInstance();
        for (Tex t : CACHE.values()) {
            mc.execute(() -> mc.getTextureManager().release(t.id()));
        }
        CACHE.clear();
    }

    public static synchronized Tex get(LayerDef layer) {
        if (layer.texture() != null) {
            ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(layer.texture().getNamespace(),
                    "textures/" + layer.texture().getPath() + ".png");
            return new Tex(rl, 1f);
        }
        String key = TexturePixels.key(layer);
        Tex t = CACHE.get(key);
        if (t != null) {
            return t;
        }
        TexturePixels.Pixels px = TexturePixels.generate(layer);
        NativeImage img = new NativeImage(px.w(), px.h(), false);
        for (int y = 0; y < px.h(); y++) {
            for (int x = 0; x < px.w(); x++) {
                int c = px.a()[y * px.w() + x] & 255;
                img.setPixelRGBA(x, y, (c << 24) | (c << 16) | (c << 8) | c);
            }
        }
        String type = TexturePixels.family(layer);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "dynamic/" + type + "_" + Integer.toHexString(key.hashCode()));
        DynamicTexture dt = new DynamicTexture(img);
        Minecraft.getInstance().getTextureManager().register(id, dt);
        t = new Tex(id, px.aspect());
        CACHE.put(key, t);
        return t;
    }
}
