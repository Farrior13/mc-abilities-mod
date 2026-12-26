package com.pudgehook.entity;

import com.pudgehook.RequiemManager;
import com.pudgehook.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class RequiemWaveEntity extends Projectile {
    public static final double SPEED = 0.85D;
    public static final double RETURN_SPEED = 0.95D;
    private static final int PAUSE_TICKS = 3;
    private static final double HIT_RADIUS = 1.2D;
    private static final int MAX_LIFETIME_TICKS = 150;

    private static final EntityDataAccessor<Boolean> DATA_RETURNING =
            SynchedEntityData.defineId(RequiemWaveEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_DIR_X =
            SynchedEntityData.defineId(RequiemWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Z =
            SynchedEntityData.defineId(RequiemWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SCALE =
            SynchedEntityData.defineId(RequiemWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_EMPOWERED =
            SynchedEntityData.defineId(RequiemWaveEntity.class, EntityDataSerializers.BOOLEAN);

    private final InterpolationHandler interpolationHandler = new InterpolationHandler(this, 2);
    private final Set<UUID> hitTargetsThisPhase = new HashSet<>();

    @Nullable
    private UUID castId;
    private Vec3 startPos = Vec3.ZERO;
    private float outwardDamage = 5.0F;
    private double maxRange = 22.0D;
    private boolean allowReturn = true;
    private int maxHitsOutward = 8;
    private int maxHitsReturn = 5;
    private int lifeTicks = 0;
    private int pauseTimer = 0;

    public RequiemWaveEntity(EntityType<? extends RequiemWaveEntity> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
    }

    public RequiemWaveEntity(
            Level level,
            LivingEntity owner,
            UUID castId,
            float dirX,
            float dirZ,
            float outwardDamage,
            double maxRange,
            float waveScale,
            boolean allowReturn,
            boolean empowered,
            int maxHitsOutward,
            int maxHitsReturn
    ) {
        this(ModEntities.REQUIEM_WAVE.get(), level);
        this.setOwner(owner);
        this.castId = castId;
        this.startPos = new Vec3(owner.getX(), owner.getY() + 0.12D, owner.getZ());
        this.outwardDamage = outwardDamage;
        this.maxRange = maxRange;
        this.allowReturn = allowReturn;
        this.maxHitsOutward = maxHitsOutward;
        this.maxHitsReturn = maxHitsReturn;
        this.entityData.set(DATA_DIR_X, dirX);
        this.entityData.set(DATA_DIR_Z, dirZ);
        this.entityData.set(DATA_SCALE, waveScale);
        this.entityData.set(DATA_EMPOWERED, empowered);
        this.entityData.set(DATA_RETURNING, false);
    }

    @Override
    public InterpolationHandler getInterpolation() {
        return this.interpolationHandler;
    }

    public boolean isReturning() {
        return this.entityData.get(DATA_RETURNING);
    }

    public float getDirX() {
        return this.entityData.get(DATA_DIR_X);
    }

    public float getDirZ() {
        return this.entityData.get(DATA_DIR_Z);
    }

    public float getWaveScale() {
        return this.entityData.get(DATA_SCALE);
    }

    public boolean isEmpowered() {
        return this.entityData.get(DATA_EMPOWERED);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RETURNING, false);
        builder.define(DATA_DIR_X, 0.0F);
        builder.define(DATA_DIR_Z, 1.0F);
        builder.define(DATA_SCALE, 1.0F);
        builder.define(DATA_EMPOWERED, false);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 224.0D * 224.0D;
    }

    private double followGroundY(ServerLevel level, double x, double currentY, double z) {
        int baseX = Mth.floor(x);
        int baseZ = Mth.floor(z);
        int baseY = Mth.floor(currentY);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int dy = 3; dy >= -2; dy--) {
            int checkY = baseY + dy;
            pos.set(baseX, checkY, baseZ);
            BlockState below = level.getBlockState(pos);
            if (!below.isAir() && !below.getCollisionShape(level, pos).isEmpty()) {
                pos.set(baseX, checkY + 1, baseZ);
                if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                    return Mth.lerp(0.35D, currentY, checkY + 1.85D);
                }
            }
        }
        return currentY;
    }

    @Override
    public void tick() {
        this.getInterpolation().interpolate();
        super.tick();

        if (this.level().isClientSide() || !(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        this.lifeTicks++;
        Entity owner = this.getOwner();
        if (this.lifeTicks > MAX_LIFETIME_TICKS) {
            this.discard();
            return;
        }

        double px = this.getX();
        double py = this.getY();
        double pz = this.getZ();

        // Clean rising ember accents (no messy dust sphere spam!)
        if (this.tickCount % 3 == 0) {
            double sc = this.getWaveScale();
            if (this.isEmpowered()) {
                serverLevel.sendParticles(ParticleTypes.FLAME, px, py + 0.35D * sc, pz, 1, 0.18D * sc, 0.25D * sc, 0.18D * sc, 0.02D);
                serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, py + 0.2D * sc, pz, 1, 0.15D * sc, 0.15D * sc, 0.15D * sc, 0.01D);
            } else {
                serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, py + 0.2D, pz, 1, 0.12D, 0.12D, 0.12D, 0.01D);
            }
        }

        boolean returning = this.isReturning();
        if (!returning) {
            double dxTotal = px - this.startPos.x;
            double dzTotal = pz - this.startPos.z;
            if (dxTotal * dxTotal + dzTotal * dzTotal >= this.maxRange * this.maxRange) {
                if (!this.allowReturn) {
                    this.discard();
                    return;
                }
                this.setDeltaMovement(Vec3.ZERO);
                this.pauseTimer++;
                if (this.pauseTimer >= PAUSE_TICKS) {
                    this.entityData.set(DATA_RETURNING, true);
                    this.hitTargetsThisPhase.clear();
                }
            } else {
                float dx = this.getDirX();
                float dz = this.getDirZ();
                double nextX = px + dx * SPEED;
                double nextZ = pz + dz * SPEED;
                double nextY = followGroundY(serverLevel, nextX, py, nextZ);
                this.setDeltaMovement(dx * SPEED, nextY - py, dz * SPEED);
                this.setPos(nextX, nextY, nextZ);
                checkCollisions(serverLevel, owner, false);
            }
        } else {
            Vec3 returnTarget = owner != null && owner.isAlive() && owner.level() == this.level()
                    ? new Vec3(owner.getX(), owner.getY() + 0.15D, owner.getZ())
                    : this.startPos;

            double toX = returnTarget.x - px;
            double toZ = returnTarget.z - pz;
            double horizDist = Math.sqrt(toX * toX + toZ * toZ);
            if (horizDist <= 1.6D) {
                this.discard();
                return;
            }

            double dirX = toX / horizDist;
            double dirZ = toZ / horizDist;
            this.entityData.set(DATA_DIR_X, (float) dirX);
            this.entityData.set(DATA_DIR_Z, (float) dirZ);

            double step = Math.min(RETURN_SPEED, horizDist);
            double nextX = px + dirX * step;
            double nextZ = pz + dirZ * step;
            double nextY = followGroundY(serverLevel, nextX, py, nextZ);
            this.setDeltaMovement(dirX * step, nextY - py, dirZ * step);
            this.setPos(nextX, nextY, nextZ);
            checkCollisions(serverLevel, owner, true);
        }
    }

    private void checkCollisions(ServerLevel serverLevel, @Nullable Entity owner, boolean returning) {
        double radius = HIT_RADIUS * Math.min(1.8D, this.getWaveScale());
        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(radius, 1.8D, radius),
                candidate -> candidate.isAlive()
                        && !candidate.isSpectator()
                        && candidate != owner
                        && (owner == null || !candidate.isAlliedTo(owner))
                        && !this.hitTargetsThisPhase.contains(candidate.getUUID())
        );

        float damage = returning ? this.outwardDamage * 0.5F : this.outwardDamage;
        int maxHits = returning ? this.maxHitsReturn : this.maxHitsOutward;
        boolean powered = this.isEmpowered();

        for (LivingEntity target : targets) {
            this.hitTargetsThisPhase.add(target.getUUID());
            if (this.castId != null && !RequiemManager.tryConsumeHit(this.castId, target.getUUID(), returning, maxHits)) {
                continue;
            }

            // Reset i-frames briefly so multi-line point-blank Requiem deals full stacked damage!
            target.invulnerableTime = 0;
            target.hurtServer(serverLevel, this.damageSources().indirectMagic(this, owner), damage);

            if (powered) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 2));
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0));
            } else {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0));
            }

            Vec3 pushDir = new Vec3(this.getDirX(), 0.0D, this.getDirZ());
            if (pushDir.lengthSqr() > 1.0E-4D) {
                pushDir = pushDir.normalize();
                if (!returning) {
                    double kb = powered ? 0.65D : 0.30D;
                    target.setDeltaMovement(target.getDeltaMovement().add(pushDir.x * kb, powered ? 0.20D : 0.08D, pushDir.z * kb));
                } else {
                    target.setDeltaMovement(target.getDeltaMovement().add(pushDir.x * 0.32D, 0.10D, pushDir.z * 0.32D));
                    if (owner instanceof LivingEntity livingOwner && livingOwner.isAlive()) {
                        livingOwner.heal(damage * 0.5F);
                    }
                }
                target.hurtMarked = true;
            }

            serverLevel.sendParticles(
                    ParticleTypes.FLAME,
                    target.getX(),
                    target.getY() + target.getBbHeight() * 0.5D,
                    target.getZ(),
                    powered ? 6 : 3,
                    0.2D,
                    0.25D,
                    0.2D,
                    0.05D
            );
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Returning", this.isReturning());
        output.putFloat("DirX", this.getDirX());
        output.putFloat("DirZ", this.getDirZ());
        output.putFloat("WaveScale", this.getWaveScale());
        output.putBoolean("Empowered", this.isEmpowered());
        output.putInt("LifeTicks", this.lifeTicks);
        output.putDouble("StartX", this.startPos.x);
        output.putDouble("StartY", this.startPos.y);
        output.putDouble("StartZ", this.startPos.z);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_RETURNING, input.getBooleanOr("Returning", false));
        this.entityData.set(DATA_DIR_X, input.getFloatOr("DirX", 0.0F));
        this.entityData.set(DATA_DIR_Z, input.getFloatOr("DirZ", 1.0F));
        this.entityData.set(DATA_SCALE, input.getFloatOr("WaveScale", 1.0F));
        this.entityData.set(DATA_EMPOWERED, input.getBooleanOr("Empowered", false));
        this.lifeTicks = input.getIntOr("LifeTicks", 0);
        this.startPos = new Vec3(
                input.getDoubleOr("StartX", this.getX()),
                input.getDoubleOr("StartY", this.getY()),
                input.getDoubleOr("StartZ", this.getZ())
        );
    }
}
