package com.pudgehook.network;

import com.pudgehook.PudgeHookMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record RequiemStatePayload(
        int channelTicks,
        int totalChannelTicks,
        int cooldownTicks,
        int totalCooldownTicks,
        int souls
) implements CustomPacketPayload {
    public static final Type<RequiemStatePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "requiem_state"));

    public static final StreamCodec<ByteBuf, RequiemStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            RequiemStatePayload::channelTicks,
            ByteBufCodecs.VAR_INT,
            RequiemStatePayload::totalChannelTicks,
            ByteBufCodecs.VAR_INT,
            RequiemStatePayload::cooldownTicks,
            ByteBufCodecs.VAR_INT,
            RequiemStatePayload::totalCooldownTicks,
            ByteBufCodecs.VAR_INT,
            RequiemStatePayload::souls,
            RequiemStatePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
