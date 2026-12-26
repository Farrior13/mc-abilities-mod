package com.pudgehook.registry;

import com.pudgehook.PudgeHookMod;
import com.pudgehook.entity.MeatHookEntity;
import com.pudgehook.entity.RequiemEffectEntity;
import com.pudgehook.entity.RequiemWaveEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister.Entities ENTITY_TYPES = DeferredRegister.createEntities(PudgeHookMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<MeatHookEntity>> MEAT_HOOK =
            ENTITY_TYPES.registerEntityType(
                    "meat_hook",
                    MeatHookEntity::new,
                    MobCategory.MISC,
                    builder -> builder
                            .sized(0.5F, 0.5F)
                            .clientTrackingRange(128)
                            .updateInterval(1)
            );

    public static final DeferredHolder<EntityType<?>, EntityType<RequiemWaveEntity>> REQUIEM_WAVE =
            ENTITY_TYPES.registerEntityType(
                    "requiem_wave",
                    RequiemWaveEntity::new,
                    MobCategory.MISC,
                    builder -> builder
                            .sized(0.8F, 1.0F)
                            .clientTrackingRange(96)
                            .updateInterval(1)
            );

    public static final DeferredHolder<EntityType<?>, EntityType<RequiemEffectEntity>> REQUIEM_EFFECT =
            ENTITY_TYPES.registerEntityType(
                    "requiem_effect",
                    RequiemEffectEntity::new,
                    MobCategory.MISC,
                    builder -> builder
                            .sized(1.0F, 1.0F)
                            .clientTrackingRange(96)
                            .updateInterval(1)
            );

    private ModEntities() {
    }
}
