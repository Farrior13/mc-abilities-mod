package com.pudgehook.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pudgehook.PudgeHookMod;
import com.pudgehook.entity.RequiemEffectEntity;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public class RequiemEffectRenderer extends EntityRenderer<RequiemEffectEntity, RequiemEffectRenderState> {
    private static final Identifier SHADOW_DISC_TEX =
            Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "textures/entity/requiem_shadow_disc.png");
    private static final Identifier RUNE_TEX =
            Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "textures/entity/requiem_rune.png");
    private static final Identifier BEAM_TEX =
            Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "textures/entity/requiem_beam.png");
    private static final Identifier SHOCKRING_TEX =
            Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "textures/entity/requiem_shockring.png");

    private static final RenderType SHADOW_DISC_TYPE = RenderTypes.entityTranslucent(SHADOW_DISC_TEX);
    private static final RenderType RUNE_TYPE = RenderTypes.entityTranslucentEmissive(RUNE_TEX);
    private static final RenderType BEAM_TYPE = RenderTypes.entityTranslucentEmissive(BEAM_TEX);
    private static final RenderType SHOCKRING_TYPE = RenderTypes.entityTranslucentEmissive(SHOCKRING_TEX);

    private static final int TENDRIL_COUNT = 8;
    private static final int TENDRIL_SEGMENTS = 10;

    public RequiemEffectRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected boolean affectedByCulling(RequiemEffectEntity entity) {
        return false;
    }

    @Override
    public RequiemEffectRenderState createRenderState() {
        return new RequiemEffectRenderState();
    }

    @Override
    public void extractRenderState(RequiemEffectEntity entity, RequiemEffectRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.phase = entity.getPhase();
        float smoothAge = entity.getEffectAge() + partialTick;
        state.progress = Mth.clamp(smoothAge / entity.getDuration(), 0.0F, 1.0F);
        state.animTime = entity.tickCount + partialTick;
        state.souls = entity.getSouls();

        if (state.phase == RequiemEffectEntity.PHASE_CHANNEL) {
            Entity owner = entity.level().getEntity(entity.getOwnerEntityId());
            if (owner != null) {
                state.ownerOffset = owner.getPosition(partialTick).subtract(entity.getPosition(partialTick));
            } else {
                state.ownerOffset = Vec3.ZERO;
            }
        } else {
            state.ownerOffset = Vec3.ZERO;
        }
    }

    @Override
    public void submit(
            RequiemEffectRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera
    ) {
        boolean powered = state.souls >= 20;
        float powerBoost = powered ? Math.min(1.55F, 1.0F + (state.souls - 20) * 0.011F) : 0.72F;

        poseStack.pushPose();
        if (state.phase == RequiemEffectEntity.PHASE_CHANNEL) {
            // Smooth interpolated lock onto caster — zero 20 FPS stutter!
            poseStack.translate(state.ownerOffset.x, state.ownerOffset.y, state.ownerOffset.z);
            renderChannel(state, poseStack, collector, powerBoost, powered);
        } else {
            renderBlast(state, poseStack, collector, powerBoost, powered);
        }
        poseStack.popPose();

        super.submit(state, poseStack, collector, camera);
    }

    private void renderChannel(
            RequiemEffectRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            float powerBoost,
            boolean powered
    ) {
        float p = state.progress;
        float anim = state.animTime;
        float ease = p * p;

        // 1. Dark obsidian shadow pool on the ground beneath the caster
        float shadowRadius = Mth.lerp(p, 1.2F, 4.2F) * powerBoost;
        int shadowAlpha = (int) Mth.clamp((0.35F + p * 0.55F) * 230.0F, 0.0F, 255.0F);
        int shadowColor = (shadowAlpha << 24) | 0xFFFFFF;
        collector.submitCustomGeometry(poseStack, SHADOW_DISC_TYPE, (pose, consumer) ->
                drawGroundDisc(consumer, pose, shadowRadius, 0.04F, 0.0F, shadowColor));

        // 2. Smoothly accelerating rotating arcane rune disc
        float runeRadius = Mth.lerp(p, 1.5F, 4.0F) * powerBoost;
        float rotRad = anim * 0.035F + ease * 2.8F;
        int runeAlpha = (int) Mth.clamp((0.40F + p * 0.60F) * 240.0F, 0.0F, 255.0F);
        int runeColor = (runeAlpha << 24) | (powered ? 0xFF4430 : 0xD82040);
        collector.submitCustomGeometry(poseStack, RUNE_TYPE, (pose, consumer) ->
                drawGroundDisc(consumer, pose, runeRadius, 0.08F, rotRad, runeColor));

        // 3. 8 smooth volumetric 3D crossed soul tendrils converging from outer ring into chest
        int tendrilAlpha = (int) Mth.clamp((0.45F + p * 0.55F) * 235.0F, 0.0F, 255.0F);
        int tendrilColor = (tendrilAlpha << 24) | (powered ? 0xFFA060 : 0xE83858);
        float chestY = 1.15F;

        collector.submitCustomGeometry(poseStack, BEAM_TYPE, (pose, consumer) -> {
            for (int arm = 0; arm < TENDRIL_COUNT; arm++) {
                float armBase = (float) (Math.PI * 2.0D * arm / TENDRIL_COUNT) + anim * 0.045F + ease * 2.1F;
                Vec3 prev = null;
                float prevW = 0.0F;
                float prevU = 0.0F;

                for (int s = 0; s <= TENDRIL_SEGMENTS; s++) {
                    float t = (float) s / TENDRIL_SEGMENTS;
                    float r = Mth.lerp(t, runeRadius * 0.88F, 0.16F);
                    float twist = t * (1.85F + p * 1.1F);
                    float a = armBase + twist;
                    float x = Mth.cos(a) * r;
                    float z = Mth.sin(a) * r;
                    float y = Mth.lerp(t, 0.14F, chestY) + Mth.sin(t * (float) Math.PI) * (0.75F + p * 0.45F);
                    // Smooth taper: 0 at outer rim -> thick smooth arc -> 0 at chest core
                    float taper = Mth.sin(t * (float) Math.PI);
                    float width = (0.04F + taper * 0.24F) * powerBoost * (0.75F + p * 0.35F);
                    Vec3 curr = new Vec3(x, y, z);

                    if (prev != null) {
                        drawCrossedBeamSegment(consumer, pose, prev, curr, prevW, width, prevU, t, tendrilColor);
                    }
                    prev = curr;
                    prevW = width;
                    prevU = t;
                }
            }

            // 4. Compact glowing soul core pulsing at caster chest
            float coreSize = (0.30F + p * 0.55F) * powerBoost * (1.0F + Mth.sin(anim * 0.75F) * 0.14F);
            int coreColor = ((int) Mth.clamp((0.55F + p * 0.45F) * 255.0F, 0.0F, 255.0F) << 24) | 0xFFD8B8;
            drawCrossedCore(consumer, pose, chestY, coreSize, anim * 0.12F, coreColor);
        });
    }

    private void renderBlast(
            RequiemEffectRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            float powerBoost,
            boolean powered
    ) {
        float p = state.progress;
        float easeOut = 1.0F - (1.0F - p) * (1.0F - p);
        float fade = (1.0F - p) * (1.0F - p);
        int alpha = (int) Mth.clamp(fade * 255.0F, 0.0F, 255.0F);
        if (alpha <= 4) {
            return;
        }

        // Expanding dark shadow ground wave
        float shadowR = Mth.lerp(easeOut, 1.5F, 12.5F * powerBoost);
        int shadowColor = ((int) Mth.clamp(fade * 210.0F, 0.0F, 255.0F) << 24) | 0xFFFFFF;
        collector.submitCustomGeometry(poseStack, SHADOW_DISC_TYPE, (pose, consumer) ->
                drawGroundDisc(consumer, pose, shadowR, 0.06F, 0.0F, shadowColor));

        // Razor-sharp dual expanding shockwave rings (ZERO stretched cylinders!)
        float rOuter = Mth.lerp(easeOut, 1.0F, 14.0F * powerBoost);
        float rInner = Mth.lerp(easeOut, 0.6F, 10.5F * powerBoost);
        float rot = state.animTime * 0.08F;
        int outerColor = (alpha << 24) | (powered ? 0xFF4A28 : 0xE02040);
        int innerColor = ((int) Mth.clamp(fade * 200.0F, 0.0F, 255.0F) << 24) | 0xFF9048;

        collector.submitCustomGeometry(poseStack, SHOCKRING_TYPE, (pose, consumer) -> {
            drawGroundDisc(consumer, pose, rOuter, 0.14F, rot, outerColor);
            drawGroundDisc(consumer, pose, rInner, 0.42F, -rot * 1.4F, innerColor);
        });
    }

    private static void drawGroundDisc(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            float radius,
            float y,
            float rotRad,
            int color
    ) {
        float c = Mth.cos(rotRad) * radius;
        float s = Mth.sin(rotRad) * radius;
        float x0 = -c + s, z0 = -s - c;
        float x1 = c + s, z1 = s - c;
        float x2 = c - s, z2 = s + c;
        float x3 = -c - s, z3 = -s + c;

        addVert(consumer, pose, x0, y, z0, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, color);
        addVert(consumer, pose, x3, y, z3, 0.0F, 1.0F, 0.0F, 1.0F, 0.0F, color);
        addVert(consumer, pose, x2, y, z2, 1.0F, 1.0F, 0.0F, 1.0F, 0.0F, color);
        addVert(consumer, pose, x1, y, z1, 1.0F, 0.0F, 0.0F, 1.0F, 0.0F, color);

        addVert(consumer, pose, x1, y, z1, 1.0F, 0.0F, 0.0F, -1.0F, 0.0F, color);
        addVert(consumer, pose, x2, y, z2, 1.0F, 1.0F, 0.0F, -1.0F, 0.0F, color);
        addVert(consumer, pose, x3, y, z3, 0.0F, 1.0F, 0.0F, -1.0F, 0.0F, color);
        addVert(consumer, pose, x0, y, z0, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, color);
    }

    private static void drawCrossedBeamSegment(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            Vec3 a,
            Vec3 b,
            float halfWa,
            float halfWb,
            float u0,
            float u1,
            int color
    ) {
        Vec3 dir = b.subtract(a);
        double len = dir.length();
        if (len < 1.0E-4D) {
            return;
        }
        dir = dir.scale(1.0D / len);
        Vec3 refUp = Math.abs(dir.y) > 0.92D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = dir.cross(refUp).normalize();
        Vec3 up = dir.cross(right).normalize();

        drawDoubleQuad(consumer, pose, a, b, right, up, halfWa, halfWb, u0, u1, color);
        drawDoubleQuad(consumer, pose, a, b, up, right, halfWa, halfWb, u0, u1, color);
    }

    private static void drawDoubleQuad(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            Vec3 a,
            Vec3 b,
            Vec3 side,
            Vec3 normal,
            float halfWa,
            float halfWb,
            float u0,
            float u1,
            int color
    ) {
        float ax = (float) a.x, ay = (float) a.y, az = (float) a.z;
        float bx = (float) b.x, by = (float) b.y, bz = (float) b.z;
        float sx = (float) side.x, sy = (float) side.y, sz = (float) side.z;
        float nx = (float) normal.x, ny = (float) normal.y, nz = (float) normal.z;

        addVert(consumer, pose, ax - sx * halfWa, ay - sy * halfWa, az - sz * halfWa, u0, 1.0F, nx, ny, nz, color);
        addVert(consumer, pose, bx - sx * halfWb, by - sy * halfWb, bz - sz * halfWb, u1, 1.0F, nx, ny, nz, color);
        addVert(consumer, pose, bx + sx * halfWb, by + sy * halfWb, bz + sz * halfWb, u1, 0.0F, nx, ny, nz, color);
        addVert(consumer, pose, ax + sx * halfWa, ay + sy * halfWa, az + sz * halfWa, u0, 0.0F, nx, ny, nz, color);

        addVert(consumer, pose, ax + sx * halfWa, ay + sy * halfWa, az + sz * halfWa, u0, 0.0F, -nx, -ny, -nz, color);
        addVert(consumer, pose, bx + sx * halfWb, by + sy * halfWb, bz + sz * halfWb, u1, 0.0F, -nx, -ny, -nz, color);
        addVert(consumer, pose, bx - sx * halfWb, by - sy * halfWb, bz - sz * halfWb, u1, 1.0F, -nx, -ny, -nz, color);
        addVert(consumer, pose, ax - sx * halfWa, ay - sy * halfWa, az - sz * halfWa, u0, 1.0F, -nx, -ny, -nz, color);
    }

    private static void drawCrossedCore(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            float cy,
            float half,
            float rot,
            int color
    ) {
        for (int i = 0; i < 3; i++) {
            float a = rot + i * (float) (Math.PI / 3.0D);
            float dx = Mth.cos(a) * half;
            float dz = Mth.sin(a) * half;
            addVert(consumer, pose, -dx, cy - half, -dz, 0.0F, 1.0F, 0.0F, 1.0F, 0.0F, color);
            addVert(consumer, pose, dx, cy - half, dz, 1.0F, 1.0F, 0.0F, 1.0F, 0.0F, color);
            addVert(consumer, pose, dx, cy + half, dz, 1.0F, 0.0F, 0.0F, 1.0F, 0.0F, color);
            addVert(consumer, pose, -dx, cy + half, -dz, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, color);

            addVert(consumer, pose, -dx, cy + half, -dz, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, color);
            addVert(consumer, pose, dx, cy + half, dz, 1.0F, 0.0F, 0.0F, -1.0F, 0.0F, color);
            addVert(consumer, pose, dx, cy - half, dz, 1.0F, 1.0F, 0.0F, -1.0F, 0.0F, color);
            addVert(consumer, pose, -dx, cy - half, -dz, 0.0F, 1.0F, 0.0F, -1.0F, 0.0F, color);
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
