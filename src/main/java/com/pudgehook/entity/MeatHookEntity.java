package com.pudgehook.entity;

import com.pudgehook.HookCastManager;
import com.pudgehook.registry.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

public class MeatHookEntity extends Projectile {
    public static final int STATE_EXTENDING = 0;
    public static final int STATE_RETRACTING = 1;
    public static final int STATE_GRAPPLING = 2;

    public static final double LAUNCH_SPEED = 0.95D;
    public static final double RETRACT_SPEED = 1.15D;
    public static final double GRAPPLE_SPEED = 1.25D;
    public static final double MAX_RANGE = 128.0D;
    public static final float HOOK_DAMAGE = 8.0F;
    private static final int MAX_LIFETIME_TICKS = 260;
    private static final int MAX_GRAPPLE_TICKS = 90;

    private static final DustParticleOptions BLOOD_PARTICLE = new DustParticleOptions(0xB81C22, 1.4F);
    private static final DustParticleOptions BLOOD_TRAIL_PARTICLE = new DustParticleOptions(0xB81C22, 0.7F);

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(MeatHookEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HOOKED_ENTITY_ID =
            SynchedEntityData.defineId(MeatHookEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(MeatHookEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_MAIN_HAND =
            SynchedEntityData.defineId(MeatHookEntity.class, EntityDataSerializers.BOOLEAN);

    private final InterpolationHandler interpolationHandler = new InterpolationHandler(this, 2);

    private Vec3 originPos = Vec3.ZERO;
    private int lifeTicks = 0;
    private int grappleTicks = 0;
    private double lastGrappleDist = Double.MAX_VALUE;
    private int stuckTicks = 0;
    @Nullable
    private UUID cachedOwnerUuid;

    public MeatHookEntity(EntityType<? extends MeatHookEntity> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
    }

    public MeatHookEntity(Level level, LivingEntity owner, boolean mainHand) {
        this(ModEntities.MEAT_HOOK.get(), level);
        this.setOwner(owner);
        this.cachedOwnerUuid = owner.getUUID();
        this.entityData.set(DATA_OWNER_ID, owner.getId());
        this.entityData.set(DATA_MAIN_HAND, mainHand);
        this.originPos = owner.getEyePosition();
    }

    @Override
    public InterpolationHandler getInterpolation() {
        return this.interpolationHandler;
    }

    public void setOriginPos(Vec3 originPos) {
        this.originPos = originPos;
    }

    public int getHookState() {
        return this.entityData.get(DATA_STATE);
    }

    public boolean isRetracting() {
        return this.getHookState() == STATE_RETRACTING;
    }

    public boolean isGrappling() {
        return this.getHookState() == STATE_GRAPPLING;
    }

    public void startRetracting() {
        this.entityData.set(DATA_STATE, STATE_RETRACTING);
    }

    public void startGrappling() {
        this.entityData.set(DATA_STATE, STATE_GRAPPLING);
        this.grappleTicks = 0;
        this.stuckTicks = 0;
        this.lastGrappleDist = Double.MAX_VALUE;
    }

    public int getOwnerEntityId() {
        return this.entityData.get(DATA_OWNER_ID);
    }

    public boolean isMainHand() {
        return this.entityData.get(DATA_MAIN_HAND);
    }

    public int getHookedEntityId() {
        return this.entityData.get(DATA_HOOKED_ENTITY_ID);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STATE, STATE_EXTENDING);
        builder.define(DATA_HOOKED_ENTITY_ID, -1);
        builder.define(DATA_OWNER_ID, -1);
        builder.define(DATA_MAIN_HAND, true);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0D * 256.0D;
    }

    public void updateRotationFromVelocity() {
        Vec3 vel = this.getDeltaMovement();
        if (vel.lengthSqr() > 1.0E-5D) {
            double horizontal = vel.horizontalDistance();
            this.setYRot((float) (Mth.atan2(vel.x, vel.z) * (180.0D / Math.PI)));
            this.setXRot((float) (Mth.atan2(vel.y, horizontal) * (180.0D / Math.PI)));
            this.yRotO = this.getYRot();
            this.xRotO = this.getXRot();
        }
    }

    @Override
    public void tick() {
        this.getInterpolation().interpolate();
        super.tick();

        if (this.level().isClientSide()) {
            return;
        }

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        this.lifeTicks++;
        Entity owner = this.getOwner();
        if (owner == null || !owner.isAlive() || owner.level() != this.level() || this.lifeTicks > MAX_LIFETIME_TICKS) {
            this.discard();
            return;
        }

        if (this.getOwnerEntityId() != owner.getId()) {
            this.entityData.set(DATA_OWNER_ID, owner.getId());
        }
        if (this.cachedOwnerUuid == null) {
            this.cachedOwnerUuid = owner.getUUID();
        }

        switch (this.getHookState()) {
            case STATE_EXTENDING -> tickExtending(serverLevel, owner);
            case STATE_RETRACTING -> tickRetracting(serverLevel, owner);
            case STATE_GRAPPLING -> tickGrappling(serverLevel, owner);
            default -> this.discard();
        }
    }

    private void tickExtending(ServerLevel serverLevel, Entity owner) {
        Vec3 currentPos = this.position();
        Vec3 velocity = this.getDeltaMovement();
        Vec3 nextPos = currentPos.add(velocity);

        // Subtle trail sparks only once far enough from the player's camera
        if (this.tickCount % 2 == 0 && this.originPos.distanceToSqr(currentPos) > 2.5D * 2.5D) {
            serverLevel.sendParticles(BLOOD_TRAIL_PARTICLE, currentPos.x, currentPos.y, currentPos.z, 1, 0.03D, 0.03D, 0.03D, 0.0D);
            serverLevel.sendParticles(ParticleTypes.CRIT, currentPos.x, currentPos.y, currentPos.z, 1, 0.03D, 0.03D, 0.03D, 0.01D);
        }

        BlockHitResult blockHit = serverLevel.clip(new ClipContext(
                currentPos,
                nextPos,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                this
        ));

        Vec3 entitySearchEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : nextPos;

        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                serverLevel,
                this,
                currentPos,
                entitySearchEnd,
                this.getBoundingBox().expandTowards(velocity).inflate(0.45D),
                candidate -> candidate.isAlive()
                        && !candidate.isSpectator()
                        && candidate != owner
                        && !candidate.isPassengerOfSameVehicle(owner)
                        && !(candidate instanceof Projectile),
                0.45F
        );

        if (entityHit != null) {
            Entity hitEntity = entityHit.getEntity();
            Vec3 hitPos = entityHit.getLocation();
            this.setPos(hitPos.x, hitPos.y, hitPos.z);

            if (hitEntity instanceof LivingEntity target) {
                serverLevel.sendParticles(BLOOD_PARTICLE, hitPos.x, hitPos.y + 0.2D, hitPos.z, 18, 0.3D, 0.35D, 0.3D, 0.08D);
                serverLevel.sendParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 14, 0.25D, 0.25D, 0.25D, 0.18D);
                serverLevel.sendParticles(ParticleTypes.DAMAGE_INDICATOR, hitPos.x, hitPos.y + 0.4D, hitPos.z, 6, 0.2D, 0.2D, 0.2D, 0.05D);

                if (!target.isAlliedTo(owner)) {
                    target.hurtServer(serverLevel, this.damageSources().thrown(this, owner), HOOK_DAMAGE);
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 2));
                }

                if (!target.isAlive() || target.isDeadOrDying()) {
                    HookCastManager.clearRecentlyHooked(target.getUUID());
                    HookCastManager.playHookKillSound(serverLevel, hitPos, owner);
                    serverLevel.sendParticles(BLOOD_PARTICLE, hitPos.x, hitPos.y + 0.3D, hitPos.z, 16, 0.35D, 0.4D, 0.35D, 0.1D);
                    serverLevel.sendParticles(ParticleTypes.SOUL, hitPos.x, hitPos.y + 0.3D, hitPos.z, 10, 0.3D, 0.35D, 0.3D, 0.06D);
                    if (owner instanceof ServerPlayer sp) {
                        sp.displayClientMessage(Component.translatable("message.pudgehook.hook_kill", target.getDisplayName()), true);
                    }
                    this.entityData.set(DATA_HOOKED_ENTITY_ID, -1);
                } else {
                    HookCastManager.playHookHitSound(serverLevel, hitPos, owner);
                    HookCastManager.markRecentlyHooked(target.getUUID(), owner.getUUID(), serverLevel.getGameTime() + 60);
                    this.entityData.set(DATA_HOOKED_ENTITY_ID, target.getId());
                    if (owner instanceof ServerPlayer sp) {
                        sp.displayClientMessage(Component.translatable("message.pudgehook.hook_hit", target.getDisplayName()), true);
                    }
                }
                this.startRetracting();
                return;
            }

            // Non-living entity hit (boat, minecart, armor stand, dropped item, end crystal, etc.) -> GRAPPLE!
            this.entityData.set(DATA_HOOKED_ENTITY_ID, hitEntity.getId());
            this.setDeltaMovement(Vec3.ZERO);
            serverLevel.sendParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 12, 0.18D, 0.18D, 0.18D, 0.12D);
            serverLevel.sendParticles(ParticleTypes.FLAME, hitPos.x, hitPos.y, hitPos.z, 4, 0.1D, 0.1D, 0.1D, 0.04D);
            HookCastManager.playGrappleLatchSound(serverLevel, hitPos, owner);
            this.startGrappling();
            return;
        }

        if (blockHit.getType() != HitResult.Type.MISS) {
            Vec3 hitPos = blockHit.getLocation();
            this.setPos(hitPos.x, hitPos.y, hitPos.z);
            this.entityData.set(DATA_HOOKED_ENTITY_ID, -1);
            this.setDeltaMovement(Vec3.ZERO);
            serverLevel.sendParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 12, 0.18D, 0.18D, 0.18D, 0.12D);
            serverLevel.sendParticles(ParticleTypes.FLAME, hitPos.x, hitPos.y, hitPos.z, 4, 0.1D, 0.1D, 0.1D, 0.04D);
            HookCastManager.playGrappleLatchSound(serverLevel, hitPos, owner);
            this.startGrappling();
            return;
        }

        this.setPos(nextPos.x, nextPos.y, nextPos.z);
        this.updateRotationFromVelocity();

        if (this.originPos.distanceToSqr(nextPos) >= MAX_RANGE * MAX_RANGE) {
            this.startRetracting();
        }
    }

    private void tickGrappling(ServerLevel serverLevel, Entity owner) {
        this.grappleTicks++;

        int hookedId = this.getHookedEntityId();
        if (hookedId >= 0) {
            Entity anchorEntity = serverLevel.getEntity(hookedId);
            if (anchorEntity != null && anchorEntity.isAlive()) {
                this.setPos(
                        anchorEntity.getX(),
                        anchorEntity.getY() + anchorEntity.getBbHeight() * 0.5D,
                        anchorEntity.getZ()
                );
            }
        }
        this.setDeltaMovement(Vec3.ZERO);

        Vec3 ownerRef = owner.getEyePosition().subtract(0.0D, 0.3D, 0.0D);
        Vec3 toHook = this.position().subtract(ownerRef);
        double dist = toHook.length();

        HookCastManager.grantFallImmunity(owner.getUUID(), serverLevel.getGameTime() + 60);

        if (this.grappleTicks % 4 == 0) {
            serverLevel.playSound(
                    null,
                    owner.getX(),
                    owner.getY(),
                    owner.getZ(),
                    SoundEvents.CHAIN_STEP,
                    SoundSource.PLAYERS,
                    0.8F,
                    1.45F
            );
        }

        if (dist <= 2.3D) {
            Vec3 currentVel = owner.getDeltaMovement();
            if (this.getY() > owner.getY() + 0.5D) {
                owner.setDeltaMovement(currentVel.x * 0.3D, 0.38D, currentVel.z * 0.3D);
            } else {
                owner.setDeltaMovement(currentVel.scale(0.35D));
            }
            owner.resetFallDistance();
            owner.hurtMarked = true;
            serverLevel.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.CHAIN_FALL, SoundSource.PLAYERS, 0.9F, 1.0F);
            serverLevel.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.METAL_STEP, SoundSource.PLAYERS, 0.85F, 1.15F);
            this.discard();
            return;
        }

        if (dist < this.lastGrappleDist - 0.25D) {
            this.lastGrappleDist = dist;
            this.stuckTicks = 0;
        } else {
            this.stuckTicks++;
        }

        if (this.grappleTicks > MAX_GRAPPLE_TICKS || this.stuckTicks > 14) {
            owner.resetFallDistance();
            this.discard();
            return;
        }

        double speed = Math.min(GRAPPLE_SPEED, Math.max(0.55D, dist * 0.45D));
        Vec3 pullVel = toHook.normalize().scale(speed).add(0.0D, 0.10D, 0.0D);
        owner.setDeltaMovement(pullVel);
        owner.resetFallDistance();
        owner.hurtMarked = true;
    }

    private void tickRetracting(ServerLevel serverLevel, Entity owner) {
        Vec3 anchor = owner.getEyePosition().subtract(0.0D, 0.35D, 0.0D);
        Vec3 toOwner = anchor.subtract(this.position());
        double dist = toOwner.length();

        if (this.tickCount % 5 == 0) {
            serverLevel.playSound(
                    null,
                    this.getX(),
                    this.getY(),
                    this.getZ(),
                    SoundEvents.CHAIN_STEP,
                    SoundSource.PLAYERS,
                    0.75F,
                    1.15F
            );
        }

        int hookedId = this.getHookedEntityId();
        Entity hookedEntity = hookedId >= 0 ? serverLevel.getEntity(hookedId) : null;

        if (dist <= 1.8D) {
            if (hookedEntity instanceof LivingEntity target && target.isAlive()) {
                Vec3 look = owner.getLookAngle();
                Vec3 flatForward = new Vec3(look.x, 0.0D, look.z);
                if (flatForward.lengthSqr() < 1.0E-4D) {
                    flatForward = new Vec3(0.0D, 0.0D, 1.0D);
                } else {
                    flatForward = flatForward.normalize();
                }
                Vec3 landing = owner.position().add(flatForward.scale(1.4D));
                if (target instanceof ServerPlayer sp) {
                    sp.teleportTo(serverLevel, landing.x, owner.getY(), landing.z, Set.of(), sp.getYRot(), sp.getXRot(), false);
                } else {
                    target.setPos(landing.x, owner.getY(), landing.z);
                }
                target.setDeltaMovement(Vec3.ZERO);
                target.resetFallDistance();
                target.hurtMarked = true;
                serverLevel.sendParticles(ParticleTypes.CLOUD, landing.x, owner.getY() + 0.5D, landing.z, 8, 0.3D, 0.25D, 0.3D, 0.04D);
                serverLevel.sendParticles(BLOOD_PARTICLE, landing.x, owner.getY() + 0.8D, landing.z, 10, 0.25D, 0.3D, 0.25D, 0.06D);
                serverLevel.playSound(null, landing.x, owner.getY(), landing.z, SoundEvents.CHAIN_FALL, SoundSource.PLAYERS, 0.9F, 0.9F);
                serverLevel.playSound(null, landing.x, owner.getY(), landing.z, SoundEvents.IRON_GOLEM_HURT, SoundSource.PLAYERS, 0.7F, 0.85F);
            }
            this.discard();
            return;
        }

        Vec3 step = toOwner.normalize().scale(Math.min(RETRACT_SPEED, dist));
        Vec3 newPos = this.position().add(step);
        this.setDeltaMovement(step);
        this.setPos(newPos.x, newPos.y, newPos.z);

        if (hookedEntity instanceof LivingEntity target && target.isAlive()) {
            double pullY = newPos.y - target.getBbHeight() * 0.4D;
            if (target instanceof ServerPlayer sp) {
                Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
                if (targetCenter.distanceToSqr(newPos) > 16.0D) {
                    sp.teleportTo(serverLevel, newPos.x, pullY, newPos.z, Set.of(), sp.getYRot(), sp.getXRot(), false);
                } else {
                    sp.setDeltaMovement(newPos.subtract(targetCenter).scale(0.85D));
                }
                sp.resetFallDistance();
                sp.hurtMarked = true;
            } else {
                target.setPos(newPos.x, pullY, newPos.z);
                target.setDeltaMovement(Vec3.ZERO);
                target.resetFallDistance();
                target.hurtMarked = true;
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide() && this.cachedOwnerUuid != null && this.level() instanceof ServerLevel serverLevel) {
            HookCastManager.onHookRemoved(this.cachedOwnerUuid, this.getId(), serverLevel);
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("HookState", this.getHookState());
        output.putInt("LifeTicks", this.lifeTicks);
        output.putDouble("OriginX", this.originPos.x);
        output.putDouble("OriginY", this.originPos.y);
        output.putDouble("OriginZ", this.originPos.z);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_STATE, input.getIntOr("HookState", STATE_RETRACTING));
        this.lifeTicks = input.getIntOr("LifeTicks", 0);
        this.originPos = new Vec3(
                input.getDoubleOr("OriginX", this.getX()),
                input.getDoubleOr("OriginY", this.getY()),
                input.getDoubleOr("OriginZ", this.getZ())
        );
    }
}
