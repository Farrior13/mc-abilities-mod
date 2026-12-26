package com.pudgehook.network;

import com.pudgehook.PudgeHookMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record CastHookPayload() implements CustomPacketPayload {
    public static final CastHookPayload INSTANCE = new CastHookPayload();
    public static final Type<CastHookPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "cast_hook"));
    public static final StreamCodec<ByteBuf, CastHookPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
