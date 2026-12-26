package com.pudgehook.registry;

import com.pudgehook.PudgeHookMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, PudgeHookMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> CYBER_JUMP = SOUND_EVENTS.register(
            "cyber_jump",
            () -> SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "cyber_jump")
            )
    );

    public static final DeferredHolder<SoundEvent, SoundEvent> REQUIEM_CHARGE = SOUND_EVENTS.register(
            "requiem_charge",
            () -> SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "requiem_charge")
            )
    );

    public static final DeferredHolder<SoundEvent, SoundEvent> REQUIEM_RELEASE = SOUND_EVENTS.register(
            "requiem_release",
            () -> SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "requiem_release")
            )
    );

    private ModSounds() {
    }
}
