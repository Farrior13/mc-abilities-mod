package com.pudgehook.registry;

import com.pudgehook.PudgeHookMod;
import com.pudgehook.item.MeatHookItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PudgeHookMod.MODID);

    public static final DeferredItem<MeatHookItem> MEAT_HOOK = ITEMS.registerItem(
            "meat_hook",
            MeatHookItem::new,
            props -> props.stacksTo(1).durability(500)
    );

    private ModItems() {
    }
}
