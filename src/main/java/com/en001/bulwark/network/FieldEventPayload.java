package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record FieldEventPayload(BlockPos core, byte event, String damageType, float damage, float x, float y, float z,
                                float nx, float ny, float nz, byte flags) implements CustomPacketPayload {
    public static final byte HIT = 0, OVERFLOW = 1, FRIENDLY = 2, COLLAPSE = 3, ONLINE = 4, REFLECT = 5, LEAK = 6,
            LAYER_LOST = 7, RECHARGE_START = 8, RECHARGE_FULL = 9,
    UNDERSPEED = 10, STARVING = 11,
            DEFLECT = 12;
    public static final byte FLAG_WEAK_ZONE = 1;
    private static final String[] NAMES = {"hit", "overflow", "friendly_pass", "collapse", "online", "reflect", "leak",
            "layer_lost", "recharge_start", "recharge_full", "underspeed", "starving", "deflect"};

    public static final Type<FieldEventPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "field_event"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FieldEventPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeBlockPos(p.core);
                b.writeByte(p.event);
                WireText.write(b, p.damageType, 128);
                b.writeFloat(p.damage);
                b.writeFloat(p.x);
                b.writeFloat(p.y);
                b.writeFloat(p.z);
                b.writeFloat(p.nx);
                b.writeFloat(p.ny);
                b.writeFloat(p.nz);
                b.writeByte(p.flags);
            },
            b -> new FieldEventPayload(b.readBlockPos(), b.readByte(), b.readUtf(128), b.readFloat(), b.readFloat(), b.readFloat(),
                    b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readByte()));

    public boolean weakZone() {
        return (flags & FLAG_WEAK_ZONE) != 0;
    }

    public static String name(byte event) {
        return event >= 0 && event < NAMES.length ? NAMES[event] : "hit";
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
