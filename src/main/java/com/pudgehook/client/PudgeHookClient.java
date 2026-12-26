package com.pudgehook.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pudgehook.CyberJumpManager;
import com.pudgehook.PudgeHookMod;
import com.pudgehook.network.CastHookPayload;
import com.pudgehook.network.CastRequiemPayload;
import com.pudgehook.network.CyberJumpPayload;
import com.pudgehook.network.HookCooldownPayload;
import com.pudgehook.network.RequiemStatePayload;
import com.pudgehook.registry.ModEntities;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = PudgeHookMod.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = PudgeHookMod.MODID, value = Dist.CLIENT)
public class PudgeHookClient {
    private static final long DOUBLE_TAP_WINDOW_MS = 380L;

    public static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "category"));

    public static final KeyMapping KEY_CAST_HOOK = new KeyMapping(
            "key.pudgehook.cast_hook",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Q,
            CATEGORY
    );

    public static final KeyMapping KEY_CYBER_JUMP = new KeyMapping(
            "key.pudgehook.cyber_jump",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_ENTER,
            CATEGORY
    );

    public static final KeyMapping KEY_REQUIEM = new KeyMapping(
            "key.pudgehook.requiem",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            CATEGORY
    );

    private static long lastCyberJumpTapMs = 0L;
    private static boolean wasJumpKeyDown = false;
    private static boolean releasedJumpInAir = false;

    public PudgeHookClient(IEventBus modEventBus, ModContainer container) {
        NeoForge.EVENT_BUS.addListener(PudgeHookClient::onClientTickPre);
        NeoForge.EVENT_BUS.addListener(PudgeHookClient::onClientLogout);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.MEAT_HOOK.get(), MeatHookRenderer::new);
        event.registerEntityRenderer(ModEntities.REQUIEM_WAVE.get(), RequiemWaveRenderer::new);
        event.registerEntityRenderer(ModEntities.REQUIEM_EFFECT.get(), RequiemEffectRenderer::new);
    }

    @SubscribeEvent
    static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(MeatHookModel.LAYER_LOCATION, MeatHookModel::createLayer);
    }

    @SubscribeEvent
    static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(KEY_CAST_HOOK);
        event.register(KEY_CYBER_JUMP);
        event.register(KEY_REQUIEM);
    }

    @SubscribeEvent
    static void registerClientPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(HookCooldownPayload.TYPE, HookClientState::handleCooldownSync);
        event.register(RequiemStatePayload.TYPE, HookClientState::handleRequiemState);
    }

    @SubscribeEvent
    static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "meat_hook_hud"),
                MeatHookHudOverlay::render
        );
    }

    private static void onClientTickPre(ClientTickEvent.Pre event) {
        HookClientState.tick();

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            wasJumpKeyDown = false;
            return;
        }

        // --- 1. Meat Hook (Q) ---
        boolean sharesDropKey = KEY_CAST_HOOK.same(mc.options.keyDrop);
        boolean castPressed = false;
        while (KEY_CAST_HOOK.consumeClick()) {
            castPressed = true;
        }

        // Prevent Q from dropping the held item when bound to the same key as Drop
        if (sharesDropKey && (castPressed || KEY_CAST_HOOK.isDown())) {
            while (mc.options.keyDrop.consumeClick()) {
                // Drain drop clicks
            }
        }

        if (castPressed && !mc.player.isSpectator()) {
            if (HookClientState.canAttemptCast()) {
                mc.player.swing(InteractionHand.MAIN_HAND);
            }
            ClientPacketDistributor.sendToServer(CastHookPayload.INSTANCE);
        }

        // --- 2. Requiem of Souls (R) ---
        boolean requiemPressed = false;
        while (KEY_REQUIEM.consumeClick()) {
            requiemPressed = true;
        }
        if (requiemPressed && !mc.player.isSpectator()) {
            ClientPacketDistributor.sendToServer(CastRequiemPayload.INSTANCE);
        }

        // --- 3. Cyber Jump (Double-Tap Enter — works from ground or mid-air in any gamemode) ---
        while (KEY_CYBER_JUMP.consumeClick()) {
            long nowMs = System.currentTimeMillis();
            if (nowMs - lastCyberJumpTapMs <= DOUBLE_TAP_WINDOW_MS) {
                lastCyberJumpTapMs = 0L;
                triggerClientCyberJump(mc);
            } else {
                lastCyberJumpTapMs = nowMs;
            }
        }

        // --- 4. Cyber Jump (Mid-Air Double-Space in Survival/Adventure only) ---
        boolean jumpDown = mc.options.keyJump.isDown();
        if (!mc.player.getAbilities().mayfly && !mc.player.isInWater() && !mc.player.onClimbable()) {
            if (mc.player.onGround()) {
                releasedJumpInAir = false;
            } else if (!jumpDown) {
                releasedJumpInAir = true;
            } else if (releasedJumpInAir && !wasJumpKeyDown) {
                releasedJumpInAir = false;
                triggerClientCyberJump(mc);
            }
        } else {
            releasedJumpInAir = false;
        }
        wasJumpKeyDown = jumpDown;
    }

    private static void triggerClientCyberJump(Minecraft mc) {
        if (mc.player == null || mc.player.isSpectator() || !HookClientState.canCyberJump(mc.player)) {
            return;
        }

        Vec3 look = mc.player.getLookAngle();
        Vec3 flatLook = new Vec3(look.x, 0.0D, look.z);
        Vec3 boost = flatLook.lengthSqr() > 1.0E-4D
                ? flatLook.normalize().scale(CyberJumpManager.FORWARD_BOOST)
                : Vec3.ZERO;

        Vec3 current = mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(current.x + boost.x, CyberJumpManager.JUMP_Y_VELOCITY, current.z + boost.z);
        mc.player.resetFallDistance();

        HookClientState.markCyberJumpTriggered();
        ClientPacketDistributor.sendToServer(CyberJumpPayload.INSTANCE);
    }

    private static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        HookClientState.reset();
        lastCyberJumpTapMs = 0L;
        wasJumpKeyDown = false;
        releasedJumpInAir = false;
    }
}
