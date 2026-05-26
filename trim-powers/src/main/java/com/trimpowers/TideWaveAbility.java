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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class TideWaveAbility {

    private static final double RANGE      = 10.0;
    private static final double CONE_ANGLE = Math.toRadians(45);
    public  static final int    COOLDOWN   = 200; // 10s

    private static final Map<UUID, Integer> cooldowns = new HashMap<>();

    public static boolean hasTideTrim(Player player) {
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String p = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String m = trim.material().getRegisteredName().replace("minecraft:", "");
            if (p.equals("tide") || m.equals("tide")) return true;
        }
        return false;
    }

    /** Called server-side when the player presses the tide key (via command packet) */
    public static void activate(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel sl)) return;

        UUID id = player.getUUID();
        if (cooldowns.getOrDefault(id, 0) > 0) return;
        cooldowns.put(id, COOLDOWN);

        Vec3 origin  = player.getEyePosition();
        Vec3 lookDir = player.getLookAngle().normalize();

        AABB searchBox = player.getBoundingBox().inflate(RANGE);
        List<Entity> nearby = sl.getEntities(player, searchBox);

        for (Entity entity : nearby) {
            if (!(entity instanceof LivingEntity living)) continue;
            Vec3 toEntity = entity.position().add(0, entity.getBbHeight() / 2.0, 0)
                .subtract(origin).normalize();
            double distance = entity.distanceTo(player);
            if (distance > RANGE) continue;
            double dot   = Math.min(1.0, Math.max(-1.0, lookDir.dot(toEntity)));
            double angle = Math.acos(dot);
            if (angle <= CONE_ANGLE) {
                living.hurt(sl.damageSources().playerAttack(player), Float.MAX_VALUE);
            }
        }

        // Particles + sound server-side
        Vec3 perp = new Vec3(-lookDir.z, 0, lookDir.x).normalize();
        for (double dist = 1.0; dist <= RANGE; dist += 1.2) {
            double spread = dist * Math.tan(CONE_ANGLE);
            for (double side = -spread; side <= spread; side += 1.2) {
                Vec3 pt = origin.add(lookDir.scale(dist)).add(perp.scale(side));
                sl.sendParticles(ParticleTypes.SPLASH, pt.x, pt.y, pt.z,
                    2, 0.1, 0.1, 0.1, 0.2);
            }
        }

        sl.playSound(null, player.blockPosition(),
            SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 2f, 0.8f);

        player.displayClientMessage(
            net.minecraft.network.chat.Component.literal("\u00a7b\uD83C\uDF0A Wave!"), true);
    }

    public static void tickCooldowns() {
        cooldowns.replaceAll((id, cd) -> Math.max(0, cd - 1));
    }

    public static int getCooldown(UUID id) {
        return cooldowns.getOrDefault(id, 0);
    }
}
