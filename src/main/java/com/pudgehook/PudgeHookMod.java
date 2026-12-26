package com.pudgehook;

import com.mojang.logging.LogUtils;
import com.pudgehook.network.ModNetworking;
import com.pudgehook.registry.ModEntities;
import com.pudgehook.registry.ModItems;
import com.pudgehook.registry.ModSounds;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;

@Mod(PudgeHookMod.MODID)
public class PudgeHookMod {
    public static final String MODID = "pudgehook";
    public static final Logger LOGGER = LogUtils.getLogger();

    public PudgeHookMod(IEventBus modEventBus, ModContainer modContainer) {
        ModItems.ITEMS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModSounds.SOUND_EVENTS.register(modEventBus);
        modEventBus.addListener(ModNetworking::registerPayloads);
        modEventBus.addListener(this::addCreative);
        NeoForge.EVENT_BUS.addListener(HookCastManager::onLivingFall);
        NeoForge.EVENT_BUS.addListener(HookCastManager::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(CyberJumpManager::onPlayerTickPost);
        NeoForge.EVENT_BUS.addListener(RequiemManager::onPlayerTickPost);
        NeoForge.EVENT_BUS.addListener(RequiemManager::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(RequiemManager::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(RequiemManager::onPlayerClone);
        NeoForge.EVENT_BUS.addListener(RequiemManager::onRegisterCommands);
        LOGGER.info("Pudge's Meat Hook initialized!");
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(ModItems.MEAT_HOOK);
        }
    }
}
