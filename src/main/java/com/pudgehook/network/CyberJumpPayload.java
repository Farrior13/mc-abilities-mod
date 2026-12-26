package com.pudgehook.network;

import com.pudgehook.PudgeHookMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record CyberJumpPayload() implements CustomPacketPayload {
    public static final CyberJumpPayload INSTANCE = new CyberJumpPayload();
    public static final Type<CyberJumpPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "cyber_jump"));
    public static final StreamCodec<ByteBuf, CyberJumpPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
