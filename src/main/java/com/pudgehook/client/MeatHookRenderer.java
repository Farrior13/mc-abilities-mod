package com.pudgehook.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pudgehook.PudgeHookMod;
import com.pudgehook.entity.MeatHookEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class MeatHookRenderer extends EntityRenderer<MeatHookEntity, MeatHookRenderState> {
    private static final Identifier CHAIN_TEXTURE =
            Identifier.fromNamespaceAndPath(PudgeHookMod.MODID, "textures/entity/hook_chain.png");
    private static final RenderType CHAIN_RENDER_TYPE = RenderTypes.entityCutoutNoCull(CHAIN_TEXTURE);
    private static final float CHAIN_HALF_WIDTH = 0.085F;
    private static final float CHAIN_UV_TILES_PER_BLOCK = 3.0F;
    private static final int CHAIN_SEGMENTS = 14;

    private final MeatHookModel model;

    public MeatHookRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new MeatHookModel(context.bakeLayer(MeatHookModel.LAYER_LOCATION));
    }

    @Override
    protected boolean affectedByCulling(MeatHookEntity entity) {
        return false;
    }

    @Override
    public MeatHookRenderState createRenderState() {
        return new MeatHookRenderState();
    }

    @Override
    public void extractRenderState(MeatHookEntity entity, MeatHookRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.retracting = entity.isRetracting();
        state.grappling = entity.isGrappling();
        state.hasHookedTarget = entity.getHookedEntityId() >= 0;
        state.animTime = entity.tickCount + partialTick;

        Entity owner = entity.getOwner();
        if (owner == null) {
            int ownerId = entity.getOwnerEntityId();
            if (ownerId >= 0) {
                owner = entity.level().getEntity(ownerId);
            }
        }

        if (owner != null) {
            Vec3 hookPos = entity.getPosition(partialTick);
            Vec3 handPos = getOwnerHandPos(owner, entity.isMainHand(), partialTick);
            state.chainOffset = handPos.subtract(hookPos);
            state.hasOwner = true;

            Vec3 forward = hookPos.subtract(handPos);
            if (forward.lengthSqr() > 1.0E-5D) {
                double horizontal = forward.horizontalDistance();
                state.yRot = (float) (Mth.atan2(forward.x, forward.z) * (180.0D / Math.PI));
                state.xRot = (float) (Mth.atan2(forward.y, horizontal) * (180.0D / Math.PI));
            } else {
                state.yRot = entity.getYRot(partialTick);
                state.xRot = entity.getXRot(partialTick);
            }
        } else {
            state.chainOffset = Vec3.ZERO;
            state.hasOwner = false;
            state.yRot = entity.getYRot(partialTick);
            state.xRot = entity.getXRot(partialTick);
        }
    }

    private Vec3 getOwnerHandPos(Entity owner, boolean mainHand, float partialTick) {
        if (owner instanceof Player player) {
            HumanoidArm arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();
            int side = arm == HumanoidArm.RIGHT ? 1 : -1;

            if (this.entityRenderDispatcher.options.getCameraType().isFirstPerson()
                    && player == Minecraft.getInstance().player) {
                // World-space view-basis offset placed well past the near clip plane (zero camera flashing!)
                Vec3 look = player.getViewVector(partialTick).normalize();
                Vec3 upRef = Math.abs(look.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
                Vec3 right = look.cross(upRef).normalize();
                Vec3 camUp = right.cross(look).normalize();
                return player.getEyePosition(partialTick)
                        .add(look.scale(0.65D))
                        .add(right.scale(side * 0.34D))
                        .add(camUp.scale(-0.32D));
            } else {
                float bodyYaw = Mth.lerp(partialTick, player.yBodyRotO, player.yBodyRot) * (float) (Math.PI / 180.0D);
                double sin = Mth.sin(bodyYaw);
                double cos = Mth.cos(bodyYaw);
                float scale = player.getScale();
                double lateral = side * 0.35D * scale;
                double forward = 0.75D * scale;
                float crouch = player.isCrouching() ? -0.1875F : 0.0F;
                return player.getEyePosition(partialTick).add(
                        -cos * lateral - sin * forward,
                        crouch - 0.45D * scale,
                        -sin * lateral + cos * forward
                );
            }
        }
        if (owner instanceof LivingEntity living) {
            return living.getEyePosition(partialTick).subtract(0.0D, 0.35D, 0.0D);
        }
        return owner.getPosition(partialTick).add(0.0D, owner.getBbHeight() * 0.5D, 0.0D);
    }

    @Override
    public void submit(
            MeatHookRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera
    ) {
        // 1. Chunky 3D Meat Hook Model oriented forward along travel direction
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yRot));
        poseStack.mulPose(Axis.XP.rotationDegrees(-state.xRot));
        float bankAngle;
        if (state.grappling) {
            bankAngle = -18.0F;
        } else if (state.retracting && state.hasHookedTarget) {
            bankAngle = -28.0F;
        } else {
            bankAngle = -18.0F + Mth.sin(state.animTime * 0.45F) * 5.0F;
        }
        poseStack.mulPose(Axis.ZP.rotationDegrees(bankAngle));
        poseStack.scale(1.15F, 1.15F, 1.15F);
        collector.submitModel(
                this.model,
                Unit.INSTANCE,
                poseStack,
                this.model.renderType(MeatHookModel.TEXTURE),
                state.lightCoords,
                OverlayTexture.NO_OVERLAY,
                -1,
                null,
                state.outlineColor,
                null
        );
        poseStack.popPose();

        // 2. Sleek 14-segment 3D Crossed Iron Chain starting at the rear shackle
        if (state.hasOwner) {
            double totalLength = state.chainOffset.length();
            if (totalLength > 0.6D) {
                Vec3 dir = state.chainOffset.scale(1.0D / totalLength);
                Vec3 startPos = dir.scale(0.45D);
                Vec3 span = state.chainOffset.subtract(startPos);
                double spanLength = span.length();

                Vec3 refUp = Math.abs(dir.y) > 0.92D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
                Vec3 rightUnit = dir.cross(refUp).normalize();
                Vec3 upUnit = dir.cross(rightUnit).normalize();
                Vec3 right = rightUnit.scale(CHAIN_HALF_WIDTH);
                Vec3 up = upUnit.scale(CHAIN_HALF_WIDTH);

                float totalV = (float) (spanLength * CHAIN_UV_TILES_PER_BLOCK);
                int light = state.lightCoords;
                boolean applyWave = !state.retracting && !state.grappling && totalLength > 2.2D;
                float animTime = state.animTime;

                collector.submitCustomGeometry(poseStack, CHAIN_RENDER_TYPE, (pose, consumer) -> {
                    Vec3 prev = startPos;
                    float prevV = 0.0F;
                    for (int i = 1; i <= CHAIN_SEGMENTS; i++) {
                        float t = (float) i / CHAIN_SEGMENTS;
                        Vec3 point = startPos.add(span.scale(t));

                        if (applyWave) {
                            float env = Mth.sin(t * (float) Math.PI);
                            float envSq = env * env;
                            double sag = -0.10D * envSq;
                            double ripple = Math.sin(t * Math.PI * 2.0D - animTime * 0.35D) * envSq * 0.08D;
                            point = point.add(0.0D, sag, 0.0D).add(upUnit.scale(ripple));
                        }

                        float v = t * totalV;
                        drawChainSegment(consumer, pose, prev, point, right, upUnit, prevV, v, light);
                        drawChainSegment(consumer, pose, prev, point, up, rightUnit, prevV, v, light);
                        prev = point;
                        prevV = v;
                    }
                });
            }
        }

        super.submit(state, poseStack, collector, camera);
    }

    private static void drawChainSegment(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            Vec3 start,
            Vec3 end,
            Vec3 halfWidth,
            Vec3 normal,
            float v0,
            float v1,
            int packedLight
    ) {
        float nx = (float) normal.x;
        float ny = (float) normal.y;
        float nz = (float) normal.z;

        float hwx = (float) halfWidth.x;
        float hwy = (float) halfWidth.y;
        float hwz = (float) halfWidth.z;

        float sx = (float) start.x;
        float sy = (float) start.y;
        float sz = (float) start.z;
        float ex = (float) end.x;
        float ey = (float) end.y;
        float ez = (float) end.z;

        consumer.addVertex(pose, sx - hwx, sy - hwy, sz - hwz)
                .setColor(-1).setUv(0.0F, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, sx + hwx, sy + hwy, sz + hwz)
                .setColor(-1).setUv(1.0F, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, ex + hwx, ey + hwy, ez + hwz)
                .setColor(-1).setUv(1.0F, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, ex - hwx, ey - hwy, ez - hwz)
                .setColor(-1).setUv(0.0F, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
    }
}
