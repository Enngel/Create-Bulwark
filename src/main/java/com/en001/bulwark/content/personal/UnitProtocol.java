package com.en001.bulwark.content.personal;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

public enum UnitProtocol implements StringRepresentable {
    RESERVE(0.5, 8),
    GRID(0.3, 5),
    EMERGENCY(1.0, 20);

    public static final Codec<UnitProtocol> CODEC = StringRepresentable.fromEnum(UnitProtocol::values);
    public static final StreamCodec<ByteBuf, UnitProtocol> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(UnitProtocol::byId, Enum::ordinal);

    private final double share, most;

    UnitProtocol(double share, double most) {
        this.share = share;
        this.most = most;
    }

    public double share() {
        return share;
    }

    public double most() {
        return most;
    }

    public UnitProtocol next() {
        return byId((ordinal() + 1) % values().length);
    }

    public static UnitProtocol byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : RESERVE;
    }

    public String key() {
        return "create_bulwark.personal.protocol." + getSerializedName();
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
