package com.en001.bulwark.content.personal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record UnitState(int charge, UnitProtocol protocol, long hitAt, long openUntil, long restUntil, double taken) {
    public static final UnitState EMPTY = new UnitState(0, UnitProtocol.RESERVE, 0, 0, 0, 0);

    public static final Codec<UnitState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.lenientOptionalFieldOf("charge", 0).forGetter(UnitState::charge),
            UnitProtocol.CODEC.lenientOptionalFieldOf("protocol", UnitProtocol.RESERVE).forGetter(UnitState::protocol),
            Codec.LONG.lenientOptionalFieldOf("hit_at", 0L).forGetter(UnitState::hitAt),
            Codec.LONG.lenientOptionalFieldOf("open_until", 0L).forGetter(UnitState::openUntil),
            Codec.LONG.lenientOptionalFieldOf("rest_until", 0L).forGetter(UnitState::restUntil),
            Codec.DOUBLE.lenientOptionalFieldOf("taken", 0.0).forGetter(UnitState::taken)).apply(i, UnitState::new));

    public static final StreamCodec<ByteBuf, UnitState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, UnitState::charge, UnitProtocol.STREAM_CODEC, UnitState::protocol,
            ByteBufCodecs.VAR_LONG, UnitState::hitAt, ByteBufCodecs.VAR_LONG, UnitState::openUntil,
            ByteBufCodecs.VAR_LONG, UnitState::restUntil, ByteBufCodecs.DOUBLE, UnitState::taken, UnitState::new);

    public UnitState {
        charge = Math.clamp(charge, 0, UnitRules.CAPACITY);
        protocol = protocol == null ? UnitProtocol.RESERVE : protocol;
        taken = Double.isFinite(taken) && taken > 0 ? taken : 0;
    }

    public UnitState withCharge(int pulse) {
        return new UnitState(pulse, protocol, hitAt, openUntil, restUntil, taken);
    }

    public UnitState withProtocol(UnitProtocol p) {
        return new UnitState(charge, p, hitAt, openUntil, restUntil, taken);
    }
}
