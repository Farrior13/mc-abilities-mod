package com.pudgehook.network;

import com.pudgehook.PudgeHookMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record HookCooldownPayload(int remainingTicks, int totalTicks, int activeHookId) implements CustomPacketPayload {
    public static final Type<HookCooldownPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "hook_cooldown"));

    public static final StreamCodec<ByteBuf, HookCooldownPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            HookCooldownPayload::remainingTicks,
            ByteBufCodecs.VAR_INT,
            HookCooldownPayload::totalTicks,
            ByteBufCodecs.VAR_INT,
            HookCooldownPayload::activeHookId,
            HookCooldownPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
