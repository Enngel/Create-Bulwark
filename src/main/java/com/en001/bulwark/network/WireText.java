package com.en001.bulwark.network;

import net.minecraft.network.FriendlyByteBuf;

public final class WireText {
    private WireText() {
    }

    public static void write(FriendlyByteBuf buf, String text, int max) {
        buf.writeUtf(clip(text, max), max);
    }

    static String clip(String text, int max) {
        if (text == null) {
            return "";
        }
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, Character.isHighSurrogate(text.charAt(max - 1)) ? max - 1 : max);
    }
}
