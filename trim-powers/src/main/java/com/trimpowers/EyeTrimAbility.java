package com.trimpowers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public class EyeTrimAbility {

    public static final int MAX_CHARGE = 60;
    public static final int COOLDOWN   = 300; // 15s
    public static final double BEAM_RANGE = 64.0;

    // Tracked per player on server
    public static final Map<UUID, Integer> chargeTime  = new HashMap<>();
    public static final Map<UUID, Integer> cooldowns   = new HashMap<>();
    public static final Map<UUID, Boolean> wasCharging = new HashMap<>();

    public static boolean hasEyeTrim(Player player) {
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String p = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String m = trim.material().getRegisteredName().replace("minecraft:", "");
            if (p.equals("eye") || m.equals("eye")) return true;
        }
        return false;
    }

    /** Called every tick the beam key is held — server-side */
    public static void onCharging(ServerPlayer player) {
        if (!hasEyeTrim(player)) return;
        UUID id = player.getUUID();
        if (cooldowns.getOrDefault(id, 0) > 0) return;

        int charge = Math.min(chargeTime.getOrDefault(id, 0) + 1, MAX_CHARGE);
        chargeTime.put(id, charge);
        wasCharging.put(id, true);

        // Charge particles
        if (player.level() instanceof ServerLevel sl && charge % 5 == 0) {
            Vec3 eye = player.getEyePosition();
            float progress = charge / (float) MAX_CHARGE;
            sl.sendParticles(ParticleTypes.END_ROD,
                eye.x, eye.y, eye.z,
                (int)(progress * 6) + 1, 0.3, 0.1, 0.3, 0.05);
            if (charge % 15 == 0) {
                sl.playSound(null, player.blockPosition(),
                    SoundEvents.ENDER_EYE_DEATH, SoundSource.PLAYERS,
                    0.4f, 0.5f + progress);
            }
        }
    }

    /** Called when beam key is released — server-side */
    public static void onRelease(ServerPlayer player) {
        UUID id = player.getUUID();
        if (!wasCharging.getOrDefault(id, false)) return;
        wasCharging.put(id, false);

        int charge = chargeTime.getOrDefault(id, 0);
        chargeTime.put(id, 0);
        if (charge < 10 || cooldowns.getOrDefault(id, 0) > 0) return;

        fireBeam(player, charge);
        cooldowns.put(id, COOLDOWN);
    }

    private static void fireBeam(ServerPlayer player, int charge) {
        if (!(player.level() instanceof ServerLevel sl)) return;

        Vec3 origin = player.getEyePosition();
        Vec3 dir    = player.getLookAngle().normalize();
        double range = BEAM_RANGE * (charge / (double) MAX_CHARGE);

        // Beam particles
        for (double dist = 0.5; dist <= range; dist += 0.6) {
            Vec3 pt = origin.add(dir.scale(dist));
            sl.sendParticles(ParticleTypes.DRAGON_BREATH, pt.x, pt.y, pt.z, 2, 0.1, 0.1, 0.1, 0.02);
            sl.sendParticles(ParticleTypes.END_ROD,       pt.x, pt.y, pt.z, 1, 0.05, 0.05, 0.05, 0.01);
        }

        Vec3 end = origin.add(dir.scale(range));
        AABB box = new AABB(
            Math.min(origin.x, end.x) - 1, Math.min(origin.y, end.y) - 1, Math.min(origin.z, end.z) - 1,
            Math.max(origin.x, end.x) + 1, Math.max(origin.y, end.y) + 1, Math.max(origin.z, end.z) + 1
        );

        for (Entity entity : sl.getEntities(player, box)) {
            if (!(entity instanceof LivingEntity living)) continue;
            Vec3 toEntity = entity.getEyePosition().subtract(origin);
            double along  = toEntity.dot(dir);
            if (along < 0 || along > range) continue;
            Vec3 closest = origin.add(dir.scale(along));
            if (entity.getEyePosition().distanceTo(closest) > 1.2) continue;
            living.hurt(sl.damageSources().indirectMagic(player, player), Float.MAX_VALUE);
            sl.sendParticles(ParticleTypes.EXPLOSION,
                entity.getX(), entity.getY() + 1, entity.getZ(), 3, 0.2, 0.2, 0.2, 0.1);
        }

        sl.playSound(null, player.blockPosition(),
            SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.PLAYERS, 1.5f, 0.7f);
    }

    public static void tickCooldowns() {
        cooldowns.replaceAll((id, cd) -> Math.max(0, cd - 1));
    }
}
