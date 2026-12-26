package com.pudgehook.entity;

import com.pudgehook.registry.ModEntities;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class RequiemEffectEntity extends Entity {
    public static final int PHASE_CHANNEL = 0;
    public static final int PHASE_BLAST = 1;
    public static final int BLAST_DURATION_TICKS = 16;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(RequiemEffectEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(RequiemEffectEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(RequiemEffectEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SOULS =
            SynchedEntityData.defineId(RequiemEffectEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(RequiemEffectEntity.class, EntityDataSerializers.INT);

    private final InterpolationHandler interpolationHandler = new InterpolationHandler(this, 2);

    public RequiemEffectEntity(EntityType<? extends RequiemEffectEntity> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
    }

    public RequiemEffectEntity(Level level, Entity owner, int durationTicks, int souls) {
        this(ModEntities.REQUIEM_EFFECT.get(), level);
        this.entityData.set(DATA_PHASE, PHASE_CHANNEL);
        this.entityData.set(DATA_AGE, 0);
        this.entityData.set(DATA_DURATION, durationTicks);
        this.entityData.set(DATA_SOULS, souls);
        this.entityData.set(DATA_OWNER_ID, owner.getId());
        this.snapTo(owner.getX(), owner.getY(), owner.getZ(), 0.0F, 0.0F);
    }

    @Override
    public InterpolationHandler getInterpolation() {
        return this.interpolationHandler;
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    public int getEffectAge() {
        return this.entityData.get(DATA_AGE);
    }

    public int getDuration() {
        return Math.max(1, this.entityData.get(DATA_DURATION));
    }

    public int getSouls() {
        return this.entityData.get(DATA_SOULS);
    }

    public int getOwnerEntityId() {
        return this.entityData.get(DATA_OWNER_ID);
    }

    public void triggerBlast(int souls) {
        this.entityData.set(DATA_PHASE, PHASE_BLAST);
        this.entityData.set(DATA_AGE, 0);
        this.entityData.set(DATA_DURATION, BLAST_DURATION_TICKS);
        this.entityData.set(DATA_SOULS, souls);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_PHASE, PHASE_CHANNEL);
        builder.define(DATA_AGE, 0);
        builder.define(DATA_DURATION, 34);
        builder.define(DATA_SOULS, 0);
        builder.define(DATA_OWNER_ID, -1);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0D * 256.0D;
    }

    @Override
    public boolean hurtServer(ServerLevel serverLevel, DamageSource damageSource, float amount) {
        return false;
    }

    @Override
    public void tick() {
        this.getInterpolation().interpolate();
        super.tick();

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        int age = this.getEffectAge() + 1;
        this.entityData.set(DATA_AGE, age);

        if (this.getPhase() == PHASE_CHANNEL) {
            Entity owner = serverLevel.getEntity(this.getOwnerEntityId());
            if (owner == null || !owner.isAlive() || age > this.getDuration() + 10) {
                this.discard();
                return;
            }
            this.setPos(owner.getX(), owner.getY(), owner.getZ());
        } else {
            if (age >= this.getDuration()) {
                this.discard();
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Phase", this.getPhase());
        output.putInt("EffectAge", this.getEffectAge());
        output.putInt("Duration", this.getDuration());
        output.putInt("Souls", this.getSouls());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(DATA_PHASE, input.getIntOr("Phase", PHASE_BLAST));
        this.entityData.set(DATA_AGE, input.getIntOr("EffectAge", BLAST_DURATION_TICKS));
        this.entityData.set(DATA_DURATION, input.getIntOr("Duration", BLAST_DURATION_TICKS));
        this.entityData.set(DATA_SOULS, input.getIntOr("Souls", 0));
    }
}
