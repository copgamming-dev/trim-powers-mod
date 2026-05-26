package com.trimpowers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;

import java.util.List;

public class SilenceTrimAbility {

    private static final double BOOM_RANGE = 6.0;
    private static final float  BOOM_DAMAGE = 12.0f;
    private static final int    COOLDOWN = 20; // 1 second between sonic booms

    private static final java.util.Map<java.util.UUID, Integer> cooldowns = new java.util.HashMap<>();

    public static boolean hasSilenceTrim(Player player) {
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String pattern = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String material = trim.material().getRegisteredName().replace("minecraft:", "");
            if (pattern.equals("silence") || material.equals("silence")) return true;
        }
        return false;
    }

    public static void onHitEntity(Player player, LivingEntity target) {
        if (!hasSilenceTrim(player)) return;

        java.util.UUID id = player.getUUID();
        if (cooldowns.getOrDefault(id, 0) > 0) return;
        cooldowns.put(id, COOLDOWN);

        if (!(player.level() instanceof ServerLevel sl)) return;

        Vec3 origin = target.position().add(0, target.getBbHeight() / 2, 0);

        // Sonic boom wave — push all nearby entities away from target
        AABB box = target.getBoundingBox().inflate(BOOM_RANGE);
        List<Entity> nearby = sl.getEntities(player, box);

        for (Entity entity : nearby) {
            if (!(entity instanceof LivingEntity living)) continue;
            double dist = entity.distanceTo(target);
            if (dist > BOOM_RANGE) continue;

            // Knockback direction away from impact point
            Vec3 push = entity.position().subtract(origin).normalize();
            double strength = 2.5 * (1.0 - (dist / BOOM_RANGE));
            entity.setDeltaMovement(
                entity.getDeltaMovement().add(push.x * strength, 0.6, push.z * strength)
            );
            entity.hurtMarked = true;

            // Damage
            living.hurt(sl.damageSources().playerAttack(player), BOOM_DAMAGE);
        }

        // Sonic boom particles - expanding ring
        for (double angle = 0; angle < Math.PI * 2; angle += Math.PI / 16) {
            for (double r = 0.5; r <= BOOM_RANGE; r += 0.8) {
                double px = origin.x + Math.cos(angle) * r;
                double pz = origin.z + Math.sin(angle) * r;
                sl.sendParticles(ParticleTypes.SONIC_BOOM,
                    px, origin.y, pz, 1, 0, 0, 0, 0);
            }
        }

        // Warden sonic boom sound
        sl.playSound(null, BlockPos.containing(origin),
            SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS,
            1.5f, 1.0f);
    }

    public static void tickCooldowns() {
        cooldowns.replaceAll((id, cd) -> Math.max(0, cd - 1));
    }
}
