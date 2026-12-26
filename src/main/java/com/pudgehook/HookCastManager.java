package com.pudgehook;

import com.pudgehook.entity.MeatHookEntity;
import com.pudgehook.network.HookCooldownPayload;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class HookCastManager {
    public static final int COOLDOWN_TICKS = 45;

    private static final DustParticleOptions BLOOD_PARTICLE = new DustParticleOptions(0xB81C22, 1.4F);

    private record HookedRecord(UUID casterUuid, long expireTick) {
    }

    private static final Map<UUID, Integer> ACTIVE_HOOKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COOLDOWN_END_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> FALL_IMMUNITY_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, HookedRecord> RECENTLY_HOOKED = new ConcurrentHashMap<>();

    private HookCastManager() {
    }

    public static void grantFallImmunity(UUID uuid, long untilTick) {
        FALL_IMMUNITY_UNTIL.put(uuid, untilTick);
    }

    public static void markRecentlyHooked(UUID targetUuid, UUID casterUuid, long expireTick) {
        RECENTLY_HOOKED.put(targetUuid, new HookedRecord(casterUuid, expireTick));
    }

    public static void clearRecentlyHooked(UUID targetUuid) {
        RECENTLY_HOOKED.remove(targetUuid);
    }

    public static void onLivingFall(LivingFallEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel serverLevel)) {
            return;
        }
        UUID uuid = event.getEntity().getUUID();
        Long until = FALL_IMMUNITY_UNTIL.get(uuid);
        if (until != null) {
            if (serverLevel.getGameTime() <= until) {
                event.setCanceled(true);
            } else {
                FALL_IMMUNITY_UNTIL.remove(uuid, until);
            }
        }
    }

    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel serverLevel)) {
            return;
        }
        HookedRecord record = RECENTLY_HOOKED.remove(event.getEntity().getUUID());
        if (record == null || serverLevel.getGameTime() > record.expireTick()) {
            return;
        }
        ServerPlayer caster = serverLevel.getServer().getPlayerList().getPlayer(record.casterUuid());
        Vec3 pos = event.getEntity().position().add(0.0D, event.getEntity().getBbHeight() * 0.5D, 0.0D);
        playHookKillSound(serverLevel, pos, caster);
        serverLevel.sendParticles(BLOOD_PARTICLE, pos.x, pos.y, pos.z, 16, 0.35D, 0.4D, 0.35D, 0.1D);
        serverLevel.sendParticles(ParticleTypes.SOUL, pos.x, pos.y, pos.z, 10, 0.3D, 0.35D, 0.3D, 0.06D);
        if (caster != null) {
            caster.displayClientMessage(
                    Component.translatable("message.pudgehook.hook_kill", event.getEntity().getDisplayName()),
                    true
            );
        }
    }

    public static void playHookHitSound(ServerLevel level, Vec3 hitPos, Entity owner) {
        level.playSound(null, hitPos.x, hitPos.y, hitPos.z, SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 1.1F, 0.75F);
        level.playSound(null, hitPos.x, hitPos.y, hitPos.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.95F, 0.65F);
        level.playSound(null, hitPos.x, hitPos.y, hitPos.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 0.75F);
        level.playSound(null, hitPos.x, hitPos.y, hitPos.z, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.95F, 0.85F);

        if (owner instanceof ServerPlayer sp && sp.position().distanceToSqr(hitPos) > 100.0D) {
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 0.65F, 0.75F);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.65F, 0.75F);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.55F, 0.65F);
        }
    }

    public static void playHookKillSound(ServerLevel level, Vec3 killPos, @Nullable Entity owner) {
        level.playSound(null, killPos.x, killPos.y, killPos.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.0F, 0.65F);
        level.playSound(null, killPos.x, killPos.y, killPos.z, SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.85F, 0.55F);
        level.playSound(null, killPos.x, killPos.y, killPos.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.7F, 0.55F);
        level.playSound(null, killPos.x, killPos.y, killPos.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 0.5F);

        if (owner instanceof ServerPlayer sp && sp.position().distanceToSqr(killPos) > 64.0D) {
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 0.7F, 0.65F);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.7F, 0.55F);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.7F, 0.55F);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.7F, 0.5F);
        }
    }

    public static void playGrappleLatchSound(ServerLevel level, Vec3 latchPos, Entity owner) {
        level.playSound(null, latchPos.x, latchPos.y, latchPos.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1.0F, 0.95F);
        level.playSound(null, latchPos.x, latchPos.y, latchPos.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.55F, 1.45F);
        level.playSound(null, latchPos.x, latchPos.y, latchPos.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 1.25F);

        if (owner instanceof ServerPlayer sp && sp.position().distanceToSqr(latchPos) > 100.0D) {
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 0.6F, 0.95F);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.6F, 1.25F);
        }
    }

    public static boolean tryCastOrRetract(ServerPlayer player, InteractionHand hand) {
        ServerLevel serverLevel = (ServerLevel) player.level();
        UUID uuid = player.getUUID();
        long now = serverLevel.getGameTime();

        Integer activeId = ACTIVE_HOOKS.get(uuid);
        if (activeId != null) {
            Entity existing = serverLevel.getEntity(activeId);
            if (existing instanceof MeatHookEntity hook && hook.isAlive()) {
                if (hook.isGrappling()) {
                    // Release grapple mid-air while preserving slingshot momentum!
                    grantFallImmunity(uuid, now + 60);
                    player.resetFallDistance();
                    player.swing(hand, true);
                    serverLevel.playSound(
                            null,
                            player.getX(),
                            player.getY(),
                            player.getZ(),
                            SoundEvents.CHAIN_BREAK,
                            SoundSource.PLAYERS,
                            0.85F,
                            1.3F
                    );
                    hook.discard();
                    return true;
                }
                if (!hook.isRetracting()) {
                    hook.startRetracting();
                    player.swing(hand, true);
                    serverLevel.playSound(
                            null,
                            player.getX(),
                            player.getY(),
                            player.getZ(),
                            SoundEvents.CHAIN_STEP,
                            SoundSource.PLAYERS,
                            0.9F,
                            1.35F
                    );
                    return true;
                }
                return false;
            } else {
                ACTIVE_HOOKS.remove(uuid, activeId);
            }
        }

        long endTick = COOLDOWN_END_TICK.getOrDefault(uuid, 0L);
        if (now < endTick) {
            int remaining = (int) Math.max(0L, endTick - now);
            PacketDistributor.sendToPlayer(player, new HookCooldownPayload(remaining, COOLDOWN_TICKS, -1));
            return false;
        }

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 upRef = Math.abs(look.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 rightVec = look.cross(upRef).normalize();
        Vec3 camUp = rightVec.cross(look).normalize();

        boolean mainHand = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();
        double side = arm == HumanoidArm.RIGHT ? 1.0D : -1.0D;

        Vec3 aimTarget = eyePos.add(look.scale(64.0D));
        Vec3 spawnPos = eyePos
                .add(look.scale(1.15D))
                .add(rightVec.scale(side * 0.28D))
                .add(camUp.scale(-0.22D));
        Vec3 launchDir = aimTarget.subtract(spawnPos).normalize();
        float yRot = (float) (Mth.atan2(launchDir.x, launchDir.z) * (180.0D / Math.PI));
        float xRot = (float) (Mth.atan2(launchDir.y, launchDir.horizontalDistance()) * (180.0D / Math.PI));

        MeatHookEntity hook = new MeatHookEntity(serverLevel, player, mainHand);
        hook.snapTo(spawnPos.x, spawnPos.y, spawnPos.z, yRot, xRot);
        hook.setOriginPos(spawnPos);
        hook.setDeltaMovement(launchDir.scale(MeatHookEntity.LAUNCH_SPEED));

        serverLevel.addFreshEntity(hook);
        ACTIVE_HOOKS.put(uuid, hook.getId());
        COOLDOWN_END_TICK.put(uuid, now + COOLDOWN_TICKS);

        player.swing(hand, true);

        serverLevel.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.TRIDENT_THROW.value(),
                SoundSource.PLAYERS,
                1.0F,
                0.85F
        );
        serverLevel.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.CHAIN_PLACE,
                SoundSource.PLAYERS,
                0.95F,
                1.1F
        );
        serverLevel.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.FISHING_BOBBER_THROW,
                SoundSource.PLAYERS,
                0.75F,
                0.75F
        );

        PacketDistributor.sendToPlayer(player, new HookCooldownPayload(COOLDOWN_TICKS, COOLDOWN_TICKS, hook.getId()));
        return true;
    }

    public static void onHookRemoved(UUID ownerUuid, int entityId, ServerLevel level) {
        ACTIVE_HOOKS.computeIfPresent(ownerUuid, (uuid, currentId) -> currentId == entityId ? null : currentId);
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(ownerUuid);
        if (player != null) {
            long now = level.getGameTime();
            long endTick = COOLDOWN_END_TICK.getOrDefault(ownerUuid, 0L);
            int remaining = (int) Math.max(0L, endTick - now);
            PacketDistributor.sendToPlayer(player, new HookCooldownPayload(remaining, COOLDOWN_TICKS, -1));
        }
    }
}
