package com.pudgehook.network;

import com.pudgehook.CyberJumpManager;
import com.pudgehook.HookCastManager;
import com.pudgehook.RequiemManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworking {
    private ModNetworking() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                CastHookPayload.TYPE,
                CastHookPayload.STREAM_CODEC,
                ModNetworking::handleCastHookServer
        );
        registrar.playToServer(
                CyberJumpPayload.TYPE,
                CyberJumpPayload.STREAM_CODEC,
                ModNetworking::handleCyberJumpServer
        );
        registrar.playToServer(
                CastRequiemPayload.TYPE,
                CastRequiemPayload.STREAM_CODEC,
                ModNetworking::handleCastRequiemServer
        );
        registrar.playToClient(
                HookCooldownPayload.TYPE,
                HookCooldownPayload.STREAM_CODEC
        );
        registrar.playToClient(
                RequiemStatePayload.TYPE,
                RequiemStatePayload.STREAM_CODEC
        );
    }

    private static void handleCastHookServer(CastHookPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer
                    && serverPlayer.isAlive()
                    && !serverPlayer.isSpectator()) {
                HookCastManager.tryCastOrRetract(serverPlayer, InteractionHand.MAIN_HAND);
            }
        });
    }

    private static void handleCyberJumpServer(CyberJumpPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer
                    && serverPlayer.isAlive()
                    && !serverPlayer.isSpectator()) {
                CyberJumpManager.tryPerformCyberJump(serverPlayer);
            }
        });
    }

    private static void handleCastRequiemServer(CastRequiemPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer
                    && serverPlayer.isAlive()
                    && !serverPlayer.isSpectator()) {
                RequiemManager.tryStartChannel(serverPlayer);
            }
        });
    }
}
