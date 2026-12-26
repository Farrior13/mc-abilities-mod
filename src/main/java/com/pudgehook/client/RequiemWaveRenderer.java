package com.pudgehook.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pudgehook.PudgeHookMod;
import com.pudgehook.entity.RequiemWaveEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class RequiemWaveRenderer extends EntityRenderer<RequiemWaveEntity, RequiemWaveRenderState> {
    private static final Identifier SHADOW_COMET_TEX =
            Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "textures/entity/requiem_shadow_comet.png");
    private static final Identifier SOUL_LINE_TEX =
            Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "textures/entity/requiem_soul_line.png");

    private static final RenderType SHADOW_COMET_TYPE = RenderTypes.entityTranslucent(SHADOW_COMET_TEX);
    private static final RenderType SOUL_LINE_TYPE = RenderTypes.entityTranslucentEmissive(SOUL_LINE_TEX);

    private static final int SEGMENTS = 8;

    public RequiemWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected boolean affectedByCulling(RequiemWaveEntity entity) {
        return false;
    }

    @Override
    public RequiemWaveRenderState createRenderState() {
        return new RequiemWaveRenderState();
    }

    @Override
    public void extractRenderState(RequiemWaveEntity entity, RequiemWaveRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        float dx = entity.getDirX();
        float dz = entity.getDirZ();
        state.yRot = (float) (Mth.atan2(dx, dz) * (180.0D / Math.PI));
        state.waveScale = entity.getWaveScale();
        state.empowered = entity.isEmpowered();
        state.returning = entity.isReturning();
        state.animTime = entity.tickCount + partialTick;
    }

    @Override
    public void submit(
            RequiemWaveRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera
    ) {
        float sc = state.waveScale * (state.returning ? 0.85F : 1.0F);
        float length = 4.8F * sc;
        float headZ = 0.9F * sc;
        float tailZ = headZ - length;
        float baseRadius = 0.58F * sc;
        float anim = state.animTime;

        int shadowColor = ((state.returning ? 185 : 230) << 24) | 0xFFFFFF;
        int coreColor;
        if (state.empowered) {
            coreColor = ((state.returning ? 205 : 250) << 24) | (state.returning ? 0xFF7058 : 0xFFFFFF);
        } else {
            coreColor = ((state.returning ? 180 : 225) << 24) | 0xE84868;
        }

        // Precompute smooth serpentine spine points (head locked straight, tail whips gracefully!)
        Vec3[] spine = new Vec3[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++) {
            float t = (float) i / SEGMENTS;
            float z = Mth.lerp(t, tailZ, headZ);
            float tailWeight = (1.0F - t) * (1.0F - t);
            float swayX = Mth.sin(t * 5.5F - anim * 0.55F) * tailWeight * 0.24F * sc;
            float swayY = Mth.cos(t * 4.2F - anim * 0.45F) * tailWeight * 0.12F * sc;
            spine[i] = new Vec3(swayX, swayY, z);
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yRot));

        // Layer 1: Outer smoky obsidian shadow comet silhouette (4 angled crossed planes)
        float shadowR = baseRadius * 1.25F;
        collector.submitCustomGeometry(poseStack, SHADOW_COMET_TYPE, (pose, consumer) -> {
            drawCometRibbon(consumer, pose, spine, shadowR, 0.0F, shadowColor);
            drawCometRibbon(consumer, pose, spine, shadowR, 90.0F, shadowColor);
            drawCometRibbon(consumer, pose, spine, shadowR * 0.92F, 45.0F, shadowColor);
            drawCometRibbon(consumer, pose, spine, shadowR * 0.92F, -45.0F, shadowColor);
        });

        // Layer 2: Blazing incandescent Shadow Fiend soul comet core (locked 0..1 UVs, zero cut seams!)
        float coreR = baseRadius * 0.92F;
        collector.submitCustomGeometry(poseStack, SOUL_LINE_TYPE, (pose, consumer) -> {
            drawCometRibbon(consumer, pose, spine, coreR, 0.0F, coreColor);
            drawCometRibbon(consumer, pose, spine, coreR, 90.0F, coreColor);
        });

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static void drawCometRibbon(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            Vec3[] spine,
            float halfWidth,
            float angleDeg,
            int color
    ) {
        float rad = angleDeg * (float) (Math.PI / 180.0D);
        float sx = Mth.cos(rad) * halfWidth;
        float sy = Mth.sin(rad) * halfWidth;
        float nx = -Mth.sin(rad);
        float ny = Mth.cos(rad);

        for (int i = 0; i < SEGMENTS; i++) {
            float u0 = (float) i / SEGMENTS;
            float u1 = (float) (i + 1) / SEGMENTS;
            Vec3 a = spine[i];
            Vec3 b = spine[i + 1];

            float ax = (float) a.x, ay = (float) a.y, az = (float) a.z;
            float bx = (float) b.x, by = (float) b.y, bz = (float) b.z;

            // Front face
            addVert(consumer, pose, ax - sx, ay - sy, az, u0, 1.0F, nx, ny, 0.0F, color);
            addVert(consumer, pose, bx - sx, by - sy, bz, u1, 1.0F, nx, ny, 0.0F, color);
            addVert(consumer, pose, bx + sx, by + sy, bz, u1, 0.0F, nx, ny, 0.0F, color);
            addVert(consumer, pose, ax + sx, ay + sy, az, u0, 0.0F, nx, ny, 0.0F, color);

            // Back face
            addVert(consumer, pose, ax + sx, ay + sy, az, u0, 0.0F, -nx, -ny, 0.0F, color);
            addVert(consumer, pose, bx + sx, by + sy, bz, u1, 0.0F, -nx, -ny, 0.0F, color);
            addVert(consumer, pose, bx - sx, by - sy, bz, u1, 1.0F, -nx, -ny, 0.0F, color);
            addVert(consumer, pose, ax - sx, ay - sy, az, u0, 1.0F, -nx, -ny, 0.0F, color);
        }
    }

    private static void addVert(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            float x,
            float y,
            float z,
            float u,
            float v,
            float nx,
            float ny,
            float nz,
            int color
    ) {
        consumer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
    }
}
