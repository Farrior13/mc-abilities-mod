package com.pudgehook;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.pudgehook.entity.RequiemEffectEntity;
import com.pudgehook.entity.RequiemWaveEntity;
import com.pudgehook.network.RequiemStatePayload;
import com.pudgehook.registry.ModSounds;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class RequiemManager {
    public static final int CHANNEL_TICKS = 34; // 1.70s iconic Shadow Fiend cast time
    public static final int COOLDOWN_TICKS = 300; // 15.0s demo cooldown
    public static final int POWER_SOUL_THRESHOLD = 20;
    private static final String SOULS_NBT_KEY = "pudgehook_souls";

    private static final class ActiveChannel {
        final UUID castId;
        final int effectEntityId;
        final int soulsSnapshot;
        int ticksRemaining;

        ActiveChannel(UUID castId, int effectEntityId, int soulsSnapshot, int ticksRemaining) {
            this.castId = castId;
            this.effectEntityId = effectEntityId;
            this.soulsSnapshot = soulsSnapshot;
            this.ticksRemaining = ticksRemaining;
        }
    }

    private static final Map<UUID, ActiveChannel> ACTIVE_CHANNELS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COOLDOWN_END_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<UUID, Integer>> OUTWARD_HITS = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<UUID, Integer>> RETURN_HITS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> HIT_CLEANUP_AT = new ConcurrentHashMap<>();

    private RequiemManager() {
    }

    // Hook point for binding Requiem to a specific player UUID/name when the server is ready
    public static boolean canUseRequiem(ServerPlayer player) {
        return true;
    }

    public static int getSouls(ServerPlayer player) {
        return Math.max(0, player.getPersistentData().getIntOr(SOULS_NBT_KEY, 0));
    }

    public static void setSouls(ServerPlayer player, int amount) {
        int clamped = Math.max(0, amount);
        player.getPersistentData().putInt(SOULS_NBT_KEY, clamped);
        syncState(player, 0);
    }

    public static void addSouls(ServerPlayer player, int delta) {
        if (delta <= 0) {
            return;
        }
        int next = Math.max(0, getSouls(player) + delta);
        player.getPersistentData().putInt(SOULS_NBT_KEY, next);
        syncState(player, 0);

        ServerLevel serverLevel = (ServerLevel) player.level();
        serverLevel.playSound(
                null,
                player.getX(),
                player.getY() + 1.0D,
                player.getZ(),
                SoundEvents.SOUL_ESCAPE,
                SoundSource.PLAYERS,
                0.85F,
                next >= POWER_SOUL_THRESHOLD ? 1.25F : 1.05F
        );
    }

    private static void syncState(ServerPlayer player, int channelTicks) {
        ServerLevel level = (ServerLevel) player.level();
        long now = level.getGameTime();
        long endTick = COOLDOWN_END_TICK.getOrDefault(player.getUUID(), 0L);
        int cdRemaining = (int) Math.max(0L, endTick - now);
        PacketDistributor.sendToPlayer(
                player,
                new RequiemStatePayload(channelTicks, CHANNEL_TICKS, cdRemaining, COOLDOWN_TICKS, getSouls(player))
        );
    }

    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel serverLevel)) {
            return;
        }
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (attacker == null && event.getSource().getDirectEntity() instanceof Projectile proj) {
            attacker = proj.getOwner();
        }
        if (!(attacker instanceof ServerPlayer killer) || killer == victim) {
            return;
        }

        int gained = (victim instanceof ServerPlayer || victim.getMaxHealth() >= 80.0F) ? 5 : 1;
        addSouls(killer, gained);

        // Subtle soul harvest sparks at kill location
        serverLevel.sendParticles(
                ParticleTypes.SOUL,
                victim.getX(),
                victim.getY() + victim.getBbHeight() * 0.5D,
                victim.getZ(),
                gained >= 5 ? 10 : 3,
                0.25D,
                0.3D,
                0.25D,
                0.08D
        );
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncState(player, 0);
        }
    }

    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.getEntity() instanceof ServerPlayer newPlayer
                && event.getOriginal() instanceof ServerPlayer oldPlayer) {
            int souls = oldPlayer.getPersistentData().getIntOr(SOULS_NBT_KEY, 0);
            newPlayer.getPersistentData().putInt(SOULS_NBT_KEY, Math.max(0, souls));
            syncState(newPlayer, 0);
        }
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("souls")
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            int count = getSouls(sp);
                            ctx.getSource().sendSuccess(
                                    () -> Component.literal("§cДуши Реквиема: §f" + count
                                            + (count >= POWER_SOUL_THRESHOLD ? " §6(СИЛА ПРОБУЖДЕНА!)" : " §7(до силы нужно " + (POWER_SOUL_THRESHOLD - count) + ")")),
                                    false
                            );
                            return count;
                        })
                        .then(Commands.literal("get").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            int count = getSouls(sp);
                            ctx.getSource().sendSuccess(() -> Component.literal("§cДуши Реквиема: §f" + count), false);
                            return count;
                        }))
                        .then(Commands.literal("set")
                                .then(Commands.argument("amount", IntegerArgumentType.integer(0, 100000))
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                            int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                            setSouls(sp, amount);
                                            ctx.getSource().sendSuccess(
                                                    () -> Component.literal("§cДуши установлены: §f" + amount
                                                            + (amount >= POWER_SOUL_THRESHOLD ? " §6(УСИЛЕННЫЙ РЕКВИЕМ!)" : "")),
                                                    false
                                            );
                                            return amount;
                                        })))
                        .then(Commands.literal("add")
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 100000))
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                            int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                            addSouls(sp, amount);
                                            int total = getSouls(sp);
                                            ctx.getSource().sendSuccess(
                                                    () -> Component.literal("§cДобавлено душ: §f+" + amount + " §7(всего: §f" + total + "§7)"),
                                                    false
                                            );
                                            return total;
                                        })))
        );
    }

    public static boolean tryConsumeHit(UUID castId, UUID targetUuid, boolean returning, int maxHits) {
        Map<UUID, Map<UUID, Integer>> table = returning ? RETURN_HITS : OUTWARD_HITS;
        Map<UUID, Integer> counts = table.computeIfAbsent(castId, k -> new ConcurrentHashMap<>());
        int current = counts.getOrDefault(targetUuid, 0);
        if (current >= maxHits) {
            return false;
        }
        counts.put(targetUuid, current + 1);
        return true;
    }

    public static boolean tryStartChannel(ServerPlayer player) {
        if (!canUseRequiem(player)) {
            return false;
        }
        ServerLevel serverLevel = (ServerLevel) player.level();
        UUID uuid = player.getUUID();
        long now = serverLevel.getGameTime();

        if (ACTIVE_CHANNELS.containsKey(uuid)) {
            return false;
        }

        int souls = getSouls(player);
        if (souls <= 0) {
            player.displayClientMessage(Component.translatable("message.pudgehook.requiem_no_souls"), true);
            syncState(player, 0);
            return false;
        }

        long endTick = COOLDOWN_END_TICK.getOrDefault(uuid, 0L);
        if (now < endTick) {
            syncState(player, 0);
            return false;
        }

        // Spawn 3D Arcane Rune + Converging Shadow-Flame Tendrils entity
        RequiemEffectEntity effect = new RequiemEffectEntity(serverLevel, player, CHANNEL_TICKS, souls);
        serverLevel.addFreshEntity(effect);

        ActiveChannel channel = new ActiveChannel(UUID.randomUUID(), effect.getId(), souls, CHANNEL_TICKS);
        ACTIVE_CHANNELS.put(uuid, channel);
        HookCastManager.grantFallImmunity(uuid, now + 120);

        float pitch = souls >= POWER_SOUL_THRESHOLD ? 0.92F : 1.12F;
        serverLevel.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                ModSounds.REQUIEM_CHARGE.get(),
                SoundSource.PLAYERS,
                souls >= POWER_SOUL_THRESHOLD ? 1.45F : 1.0F,
                pitch
        );

        syncState(player, CHANNEL_TICKS);
        player.displayClientMessage(Component.translatable("message.pudgehook.requiem_channel", souls), true);
        return true;
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel serverLevel = (ServerLevel) player.level();
        long now = serverLevel.getGameTime();

        if (now % 100 == 0 && !HIT_CLEANUP_AT.isEmpty()) {
            HIT_CLEANUP_AT.entrySet().removeIf(entry -> {
                if (now >= entry.getValue()) {
                    OUTWARD_HITS.remove(entry.getKey());
                    RETURN_HITS.remove(entry.getKey());
                    return true;
                }
                return false;
            });
        }

        UUID uuid = player.getUUID();
        ActiveChannel channel = ACTIVE_CHANNELS.get(uuid);
        if (channel == null) {
            return;
        }

        if (!player.isAlive() || player.isSpectator()) {
            ACTIVE_CHANNELS.remove(uuid);
            Entity eff = serverLevel.getEntity(channel.effectEntityId);
            if (eff != null) {
                eff.discard();
            }
            syncState(player, 0);
            return;
        }

        int elapsed = CHANNEL_TICKS - channel.ticksRemaining;
        Vec3 vel = player.getDeltaMovement();
        double liftY = elapsed < 20 ? 0.032D : 0.0D;
        player.setDeltaMovement(vel.x * 0.25D, liftY, vel.z * 0.25D);
        player.resetFallDistance();
        player.hurtMarked = true;

        // Clean subtle ambient accents (the 3D RequiemEffectRenderer carries the cinematic visuals!)
        if (elapsed % 3 == 0) {
            double px = player.getX();
            double py = player.getY() + 0.8D;
            double pz = player.getZ();
            serverLevel.sendParticles(ParticleTypes.SOUL, px, py, pz, 2, 0.5D, 0.5D, 0.5D, 0.03D);
            serverLevel.sendParticles(ParticleTypes.PORTAL, px, py, pz, 4, 0.7D, 0.5D, 0.7D, 0.35D);
        }

        channel.ticksRemaining--;
        if (channel.ticksRemaining <= 0) {
            ACTIVE_CHANNELS.remove(uuid);
            releaseRequiem(player, serverLevel, channel);
        }
    }

    private static void releaseRequiem(ServerPlayer player, ServerLevel serverLevel, ActiveChannel channel) {
        UUID uuid = player.getUUID();
        long now = serverLevel.getGameTime();
        int souls = Math.max(1, channel.soulsSnapshot);
        boolean powered = souls >= POWER_SOUL_THRESHOLD;

        // Unlimited Necromastery scaling — weak starter under 20, massive power spike at 20+
        int lineCount;
        float outwardDamage;
        double maxRange;
        float waveScale;
        boolean allowReturn;
        int maxHitsOut;
        int maxHitsRet;

        if (!powered) {
            lineCount = Math.max(3, souls / 2);
            outwardDamage = 3.0F + souls * 0.15F;
            maxRange = 10.0D + souls * 0.4D;
            waveScale = 0.65F + souls * 0.015F;
            allowReturn = false;
            maxHitsOut = 3;
            maxHitsRet = 0;
        } else {
            int extra = souls - POWER_SOUL_THRESHOLD;
            lineCount = Math.min(72, 18 + extra / 3);
            outwardDamage = 10.0F + extra * 0.6F; // UNLIMITED damage scaling!
            maxRange = 22.0D + Math.min(28.0D, extra * 0.35D);
            waveScale = 1.25F + Math.min(2.0F, extra * 0.025F);
            allowReturn = true;
            maxHitsOut = 8 + extra / 10;
            maxHitsRet = 5 + extra / 15;
        }

        COOLDOWN_END_TICK.put(uuid, now + COOLDOWN_TICKS);
        HIT_CLEANUP_AT.put(channel.castId, now + 260);
        syncState(player, 0);

        // Trigger the 16-tick 3D expanding shockwave ring + hellfire blast dome
        Entity eff = serverLevel.getEntity(channel.effectEntityId);
        if (eff instanceof RequiemEffectEntity effectEntity && effectEntity.isAlive()) {
            effectEntity.triggerBlast(souls);
        }

        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();

        serverLevel.playSound(
                null, px, py + 1.0D, pz,
                ModSounds.REQUIEM_RELEASE.get(),
                SoundSource.PLAYERS,
                powered ? 1.75F : 1.05F,
                powered ? 0.90F : 1.15F
        );
        if (powered) {
            serverLevel.playSound(null, px, py + 1.0D, pz, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.75F, 0.68F);
            serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, px, py + 1.0D, pz, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, py + 0.8D, pz, powered ? 26 : 10, 0.9D, 0.5D, 0.9D, 0.14D);

        player.displayClientMessage(
                Component.translatable("message.pudgehook.requiem_cast_souls", souls, lineCount, String.format("%.1f", outwardDamage)),
                true
        );

        // Spawn surging terrain-hugging 3D shadow+hellfire waves evenly around 360 degrees
        for (int i = 0; i < lineCount; i++) {
            double angle = (Math.PI * 2.0D * i) / lineCount;
            float dirX = (float) Math.cos(angle);
            float dirZ = (float) Math.sin(angle);
            float yRot = (float) (Mth.atan2(dirX, dirZ) * (180.0D / Math.PI));

            RequiemWaveEntity wave = new RequiemWaveEntity(
                    serverLevel,
                    player,
                    channel.castId,
                    dirX,
                    dirZ,
                    outwardDamage,
                    maxRange,
                    waveScale,
                    allowReturn,
                    powered,
                    maxHitsOut,
                    maxHitsRet
            );
            wave.snapTo(px + dirX * 0.75D, py + 0.85D, pz + dirZ * 0.75D, yRot, 0.0F);
            wave.setDeltaMovement(dirX * RequiemWaveEntity.SPEED, 0.0D, dirZ * RequiemWaveEntity.SPEED);
            serverLevel.addFreshEntity(wave);
        }
    }
}
