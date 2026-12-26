package com.pudgehook.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.phys.Vec3;

public class RequiemEffectRenderState extends EntityRenderState {
    public int phase;
    public float progress;
    public float animTime;
    public int souls;
    public Vec3 ownerOffset = Vec3.ZERO;
}
