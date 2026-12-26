package com.pudgehook.client;

import com.pudgehook.CyberJumpManager;
import com.pudgehook.HookCastManager;
import com.pudgehook.RequiemManager;
import com.pudgehook.network.HookCooldownPayload;
import com.pudgehook.network.RequiemStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class HookClientState {
    private static int cooldownTicks = 0;
    private static int totalCooldownTicks = HookCastManager.COOLDOWN_TICKS;
    private static int activeHookId = -1;

    private static int cyberJumpCooldownTicks = 0;
    private static boolean cyberJumpAirUsed = false;
    private static int cyberJumpFlashTicks = 0;

    private static int requiemChannelTicks = 0;
    private static int requiemTotalChannelTicks = RequiemManager.CHANNEL_TICKS;
    private static int requiemCooldownTicks = 0;
    private static int requiemTotalCooldownTicks = RequiemManager.COOLDOWN_TICKS;
    private static int requiemSouls = 0;

    private HookClientState() {
    }

    public static void handleCooldownSync(HookCooldownPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            cooldownTicks = Math.max(0, payload.remainingTicks());
            totalCooldownTicks = Math.max(1, payload.totalTicks());
            activeHookId = payload.activeHookId();
        });
    }

    public static void handleRequiemState(RequiemStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            requiemChannelTicks = Math.max(0, payload.channelTicks());
            requiemTotalChannelTicks = Math.max(1, payload.totalChannelTicks());
            requiemCooldownTicks = Math.max(0, payload.cooldownTicks());
            requiemTotalCooldownTicks = Math.max(1, payload.totalCooldownTicks());
            requiemSouls = Math.max(0, payload.souls());
        });
    }

    public static void tick() {
        if (cooldownTicks > 0) {
            cooldownTicks--;
        }
        if (cyberJumpCooldownTicks > 0) {
            cyberJumpCooldownTicks--;
        }
        if (cyberJumpFlashTicks > 0) {
            cyberJumpFlashTicks--;
        }
        if (requiemChannelTicks > 0) {
            requiemChannelTicks--;
        }
        if (requiemCooldownTicks > 0) {
            requiemCooldownTicks--;
        }

        Minecraft mc = Minecraft.getInstance();
        if (activeHookId >= 0 && (mc.level == null || mc.level.getEntity(activeHookId) == null)) {
            activeHookId = -1;
        }
        if (mc.player != null && (mc.player.onGround() || mc.player.isInWater() || mc.player.onClimbable())) {
            cyberJumpAirUsed = false;
        }
    }

    public static void reset() {
        cooldownTicks = 0;
        totalCooldownTicks = HookCastManager.COOLDOWN_TICKS;
        activeHookId = -1;
        cyberJumpCooldownTicks = 0;
        cyberJumpAirUsed = false;
        cyberJumpFlashTicks = 0;
        requiemChannelTicks = 0;
        requiemTotalChannelTicks = RequiemManager.CHANNEL_TICKS;
        requiemCooldownTicks = 0;
        requiemTotalCooldownTicks = RequiemManager.COOLDOWN_TICKS;
        requiemSouls = 0;
    }

    public static int getCooldownTicks() {
        return cooldownTicks;
    }

    public static int getTotalCooldownTicks() {
        return totalCooldownTicks;
    }

    public static boolean isHookActive() {
        return activeHookId >= 0;
    }

    public static boolean canAttemptCast() {
        return activeHookId >= 0 || cooldownTicks <= 0;
    }

    public static boolean canCyberJump(LocalPlayer player) {
        if (cyberJumpCooldownTicks > 0) {
            return false;
        }
        return player.onGround() || !cyberJumpAirUsed;
    }

    public static void markCyberJumpTriggered() {
        cyberJumpAirUsed = true;
        cyberJumpCooldownTicks = CyberJumpManager.COOLDOWN_TICKS;
        cyberJumpFlashTicks = 10;
    }

    public static int getCyberJumpCooldownTicks() {
        return cyberJumpCooldownTicks;
    }

    public static boolean isCyberJumpAirUsed() {
        return cyberJumpAirUsed;
    }

    public static int getCyberJumpFlashTicks() {
        return cyberJumpFlashTicks;
    }

    public static int getRequiemChannelTicks() {
        return requiemChannelTicks;
    }

    public static int getRequiemTotalChannelTicks() {
        return requiemTotalChannelTicks;
    }

    public static int getRequiemCooldownTicks() {
        return requiemCooldownTicks;
    }

    public static int getRequiemTotalCooldownTicks() {
        return requiemTotalCooldownTicks;
    }

    public static int getRequiemSouls() {
        return requiemSouls;
    }
}
