package com.pudgehook.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.phys.Vec3;

public class MeatHookRenderState extends EntityRenderState {
    public Vec3 chainOffset = Vec3.ZERO;
    public float yRot;
    public float xRot;
    public boolean hasOwner;
    public boolean retracting;
    public boolean grappling;
    public boolean hasHookedTarget;
    public float animTime;
}
