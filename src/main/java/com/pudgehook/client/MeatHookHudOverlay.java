package com.pudgehook.client;

import com.pudgehook.CyberJumpManager;
import com.pudgehook.PudgeHookMod;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.Locale;

public final class MeatHookHudOverlay {
    private static final Identifier HOOK_ICON =
            Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "textures/item/meat_hook.png");
    private static final Identifier CYBER_JUMP_ICON =
            Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "textures/gui/cyber_jump.png");
    private static final Identifier REQUIEM_ICON =
            Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "textures/gui/requiem.png");
    private static final int SLOT_SIZE = 24;

    private MeatHookHudOverlay() {
    }

    public static void render(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) {
            return;
        }

        int screenWidth = guiGraphics.guiWidth();
        int screenHeight = guiGraphics.guiHeight();
        int x = screenWidth / 2 + 98;
        int y = screenHeight - 24;

        renderMeatHookSlot(guiGraphics, mc, x, y);
        renderCyberJumpSlot(guiGraphics, mc, x + 28, y);
        renderRequiemSlot(guiGraphics, mc, x + 56, y);
    }

    private static void renderMeatHookSlot(GuiGraphics guiGraphics, Minecraft mc, int x, int y) {
        int cooldown = HookClientState.getCooldownTicks();
        int total = Math.max(1, HookClientState.getTotalCooldownTicks());
        boolean active = HookClientState.isHookActive();

        guiGraphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, 0xC8141418);

        int borderColor;
        if (active) {
            boolean pulse = (mc.player.tickCount / 3) % 2 == 0;
            borderColor = pulse ? 0xFFFF3B30 : 0xFFFF9500;
        } else if (cooldown <= 0) {
            borderColor = 0xFFD4AF37;
        } else {
            borderColor = 0xFF555555;
        }
        drawBorder(guiGraphics, x, y, SLOT_SIZE, SLOT_SIZE, borderColor);

        guiGraphics.blit(
                RenderPipelines.GUI_TEXTURED,
                HOOK_ICON,
                x + 4,
                y + 4,
                0.0F,
                0.0F,
                16,
                16,
                16,
                16
        );

        if (cooldown > 0 && !active) {
            float fraction = Math.min(1.0F, (float) cooldown / total);
            int overlayHeight = (int) Math.ceil(SLOT_SIZE * fraction);
            guiGraphics.fill(x + 1, y + SLOT_SIZE - overlayHeight, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, 0xAA000000);

            String text = String.format(Locale.ROOT, "%.1f", cooldown / 20.0F);
            int textWidth = mc.font.width(text);
            guiGraphics.drawString(mc.font, text, x + (SLOT_SIZE - textWidth) / 2, y + 8, 0xFFFFFFFF, true);
        }

        String keyLabel = PudgeHookClient.KEY_CAST_HOOK.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        if (keyLabel.length() > 3) {
            keyLabel = keyLabel.substring(0, 3);
        }
        guiGraphics.drawString(mc.font, keyLabel, x + 2, y + 2, 0xFFFFE066, true);
    }

    private static void renderCyberJumpSlot(GuiGraphics guiGraphics, Minecraft mc, int x, int y) {
        int cooldown = HookClientState.getCyberJumpCooldownTicks();
        int total = Math.max(1, CyberJumpManager.COOLDOWN_TICKS);
        int flash = HookClientState.getCyberJumpFlashTicks();
        boolean ready = cooldown <= 0 && (!HookClientState.isCyberJumpAirUsed() || mc.player.onGround());

        int bgColor = flash > 0 ? 0xE01A3B4C : 0xC80D1620;
        guiGraphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, bgColor);

        int borderColor;
        if (flash > 0) {
            borderColor = (flash % 2 == 0) ? 0xFFFFE600 : 0xFFFFFFFF;
        } else if (ready) {
            borderColor = 0xFF00F0FF;
        } else {
            borderColor = 0xFF285566;
        }
        drawBorder(guiGraphics, x, y, SLOT_SIZE, SLOT_SIZE, borderColor);

        guiGraphics.blit(
                RenderPipelines.GUI_TEXTURED,
                CYBER_JUMP_ICON,
                x + 4,
                y + 4,
                0.0F,
                0.0F,
                16,
                16,
                16,
                16
        );

        if (cooldown > 0) {
            float fraction = Math.min(1.0F, (float) cooldown / total);
            int overlayHeight = (int) Math.ceil(SLOT_SIZE * fraction);
            guiGraphics.fill(x + 1, y + SLOT_SIZE - overlayHeight, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, 0xAA000000);

            String text = String.format(Locale.ROOT, "%.1f", cooldown / 20.0F);
            int textWidth = mc.font.width(text);
            guiGraphics.drawString(mc.font, text, x + (SLOT_SIZE - textWidth) / 2, y + 8, 0xFFFFFFFF, true);
        }

        guiGraphics.drawString(mc.font, "2↵", x + 2, y + 2, 0xFF00F0FF, true);
    }

    private static void renderRequiemSlot(GuiGraphics guiGraphics, Minecraft mc, int x, int y) {
        int channel = HookClientState.getRequiemChannelTicks();
        int channelTotal = Math.max(1, HookClientState.getRequiemTotalChannelTicks());
        int cooldown = HookClientState.getRequiemCooldownTicks();
        int cooldownTotal = Math.max(1, HookClientState.getRequiemTotalCooldownTicks());
        int souls = HookClientState.getRequiemSouls();
        boolean powered = souls >= 20;

        guiGraphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, 0xC81C080E);

        int borderColor;
        if (channel > 0) {
            boolean pulse = (mc.player.tickCount / 2) % 2 == 0;
            borderColor = pulse ? 0xFFFF2438 : 0xFFFFFFFF;
        } else if (cooldown <= 0) {
            borderColor = powered ? 0xFFFFAA00 : (souls > 0 ? 0xFFE62E3D : 0xFF66383E);
        } else {
            borderColor = 0xFF55262C;
        }
        drawBorder(guiGraphics, x, y, SLOT_SIZE, SLOT_SIZE, borderColor);

        guiGraphics.blit(
                RenderPipelines.GUI_TEXTURED,
                REQUIEM_ICON,
                x + 4,
                y + 4,
                0.0F,
                0.0F,
                16,
                16,
                16,
                16
        );

        if (channel > 0) {
            float progress = 1.0F - Math.min(1.0F, (float) channel / channelTotal);
            int fillHeight = (int) Math.ceil((SLOT_SIZE - 2) * progress);
            guiGraphics.fill(x + 1, y + SLOT_SIZE - 1 - fillHeight, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, 0x88FF1E32);
        } else if (cooldown > 0) {
            float fraction = Math.min(1.0F, (float) cooldown / cooldownTotal);
            int overlayHeight = (int) Math.ceil(SLOT_SIZE * fraction);
            guiGraphics.fill(x + 1, y + SLOT_SIZE - overlayHeight, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, 0xAA000000);

            String text = cooldown >= 200
                    ? String.format(Locale.ROOT, "%d", (cooldown + 19) / 20)
                    : String.format(Locale.ROOT, "%.1f", cooldown / 20.0F);
            int textWidth = mc.font.width(text);
            guiGraphics.drawString(mc.font, text, x + (SLOT_SIZE - textWidth) / 2, y + 6, 0xFFFFFFFF, true);
        }

        String keyLabel = PudgeHookClient.KEY_REQUIEM.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        if (keyLabel.length() > 3) {
            keyLabel = keyLabel.substring(0, 3);
        }
        guiGraphics.drawString(mc.font, keyLabel, x + 2, y + 2, 0xFFFF5A66, true);

        // Live Necromastery soul counter in bottom-right corner
        String soulsText = String.valueOf(souls);
        int soulsW = mc.font.width(soulsText);
        int soulsColor = powered ? 0xFFFFC840 : (souls > 0 ? 0xFFCCCCCC : 0xFF888888);
        guiGraphics.drawString(mc.font, soulsText, x + SLOT_SIZE - soulsW - 1, y + SLOT_SIZE - 9, soulsColor, true);
    }

    private static void drawBorder(GuiGraphics guiGraphics, int x, int y, int width, int height, int color) {
        guiGraphics.fill(x, y, x + width, y + 1, color);
        guiGraphics.fill(x, y + height - 1, x + width, y + height, color);
        guiGraphics.fill(x, y, x + 1, y + height, color);
        guiGraphics.fill(x + width - 1, y, x + width, y + height, color);
    }
}
