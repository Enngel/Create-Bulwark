package com.en001.bulwark.content.anchor;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

public record AnchorLink(ResourceKey<Level> dimension, BlockPos pos, Optional<UUID> id) {
    public static final Codec<AnchorLink> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(AnchorLink::dimension),
            BlockPos.CODEC.fieldOf("pos").forGetter(AnchorLink::pos),
            UUIDUtil.CODEC.optionalFieldOf("id").forGetter(AnchorLink::id)).apply(i, AnchorLink::new));
    public static final StreamCodec<ByteBuf, AnchorLink> STREAM_CODEC = StreamCodec.composite(
            ResourceKey.streamCodec(Registries.DIMENSION), AnchorLink::dimension,
            BlockPos.STREAM_CODEC, AnchorLink::pos,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), AnchorLink::id, AnchorLink::new);

    public AnchorLink {
        pos = pos.immutable();
    }

    public static AnchorLink to(Level level, BulwarkGeneratorBlockEntity generator) {
        return new AnchorLink(level.dimension(), generator.getBlockPos(), Optional.of(generator.linkIdOrCreate()));
    }

    public String where() {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}
