package com.pudgehook;

import com.pudgehook.registry.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CyberJumpManager {
    public static final double JUMP_Y_VELOCITY = 1.05D;
    public static final double FORWARD_BOOST = 0.28D;
    public static final int COOLDOWN_TICKS = 24;

    private static final DustParticleOptions CYBER_CYAN = new DustParticleOptions(0x00F0FF, 1.25F);
    private static final DustParticleOptions CYBER_YELLOW = new DustParticleOptions(0xFFE600, 0.9F);

    private static final Map<UUID, Boolean> AIR_USED = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COOLDOWN_END_TICK = new ConcurrentHashMap<>();

    private CyberJumpManager() {
    }

    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.onGround() || player.isInWater() || player.onClimbable()) {
            UUID uuid = player.getUUID();
            if (Boolean.TRUE.equals(AIR_USED.get(uuid))) {
                AIR_USED.put(uuid, false);
            }
        }
    }

    public static boolean tryPerformCyberJump(ServerPlayer player) {
        ServerLevel serverLevel = (ServerLevel) player.level();
        UUID uuid = player.getUUID();
        long now = serverLevel.getGameTime();

        long endTick = COOLDOWN_END_TICK.getOrDefault(uuid, 0L);
        if (now < endTick) {
            return false;
        }

        if (!player.onGround() && AIR_USED.getOrDefault(uuid, false)) {
            return false;
        }

        Vec3 look = player.getLookAngle();
        Vec3 flatLook = new Vec3(look.x, 0.0D, look.z);
        Vec3 boost = flatLook.lengthSqr() > 1.0E-4D
                ? flatLook.normalize().scale(FORWARD_BOOST)
                : Vec3.ZERO;

        Vec3 current = player.getDeltaMovement();
        player.setDeltaMovement(current.x + boost.x, JUMP_Y_VELOCITY, current.z + boost.z);
        player.resetFallDistance();
        player.hurtMarked = true;

        AIR_USED.put(uuid, true);
        COOLDOWN_END_TICK.put(uuid, now + COOLDOWN_TICKS);
        HookCastManager.grantFallImmunity(uuid, now + 80);

        // Authentic Cyberpunk hydraulic/pneumatic cyberware jump sound (heard by nearby friends too!)
        serverLevel.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                ModSounds.CYBER_JUMP.get(),
                SoundSource.PLAYERS,
                1.0F,
                1.0F
        );

        // Expanding neon cyan + yellow cyber shockwave ring beneath boots
        double px = player.getX();
        double py = player.getY() + 0.1D;
        double pz = player.getZ();
        int ringCount = 16;
        double radius = 0.75D;
        for (int i = 0; i < ringCount; i++) {
            double angle = (Math.PI * 2.0D * i) / ringCount;
            double ox = Math.cos(angle) * radius;
            double oz = Math.sin(angle) * radius;
            serverLevel.sendParticles(CYBER_CYAN, px + ox, py, pz + oz, 1, 0.03D, 0.02D, 0.03D, 0.0D);
        }
        serverLevel.sendParticles(CYBER_YELLOW, px, py + 0.05D, pz, 8, 0.35D, 0.08D, 0.35D, 0.04D);
        serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, px, py + 0.15D, pz, 10, 0.35D, 0.15D, 0.35D, 0.18D);
        serverLevel.sendParticles(ParticleTypes.SMALL_GUST, px, py, pz, 2, 0.2D, 0.05D, 0.2D, 0.02D);

        return true;
    }
}
