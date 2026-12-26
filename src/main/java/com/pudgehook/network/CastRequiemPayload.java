package com.pudgehook.network;

import com.pudgehook.PudgeHookMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record CastRequiemPayload() implements CustomPacketPayload {
    public static final CastRequiemPayload INSTANCE = new CastRequiemPayload();
    public static final Type<CastRequiemPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "cast_requiem"));
    public static final StreamCodec<ByteBuf, CastRequiemPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
