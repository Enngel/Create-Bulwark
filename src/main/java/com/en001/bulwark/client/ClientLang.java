package com.en001.bulwark.client;

import net.minecraft.client.Minecraft;

import java.util.Locale;

public final class ClientLang {
    private ClientLang() {
    }

    public static Locale locale() {
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isDedicatedServer()) {
            return Locale.ROOT;
        }
        try {
            String code = Minecraft.getInstance().options.languageCode;
            if (code != null && code.contains("_")) {
                String[] p = code.split("_", 2);
                return Locale.of(p[0], p[1].toUpperCase(Locale.ROOT));
            }
        } catch (Throwable ignored) {
        }
        return Locale.ROOT;
    }
}
