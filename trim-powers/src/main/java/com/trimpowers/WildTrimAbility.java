package com.trimpowers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class WildTrimAbility {

    private static final double PULL_RANGE = 8.0;
    private static final int PULL_COOLDOWN = 100; // 5 seconds

    // Per-player cooldown tracked by entity ID
    private static final java.util.Map<java.util.UUID, Integer> cooldowns = new java.util.HashMap<>();

    public static boolean hasWildTrim(LivingEntity entity) {
        for (ItemStack stack : entity.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String pattern = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String material = trim.material().getRegisteredName().replace("minecraft:", "");
            if (pattern.equals("wild") || material.equals("wild")) return true;
        }
        return false;
    }

    public static void onDamageTaken(LivingEntity victim) {
        if (!(victim instanceof Player player)) return;
        if (!hasWildTrim(player)) return;

        // Check cooldown
        java.util.UUID id = player.getUUID();
        int cd = cooldowns.getOrDefault(id, 0);
        if (cd > 0) return;
        cooldowns.put(id, PULL_COOLDOWN);

        // Apply Hero of the Village 255 + Luck 255 to self
        player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 1200, 254, false, true, true));
        player.addEffect(new MobEffectInstance(MobEffects.LUCK, 1200, 254, false, true, true));

        // Pull all nearby entities into the ground with vines
        AABB searchBox = player.getBoundingBox().inflate(PULL_RANGE);
        List<Entity> nearby = player.level().getEntities(player, searchBox);

        for (Entity entity : nearby) {
            if (!(entity instanceof LivingEntity living)) continue;
            double dist = entity.distanceTo(player);
            if (dist > PULL_RANGE) continue;

            // Drag entity downward
            Vec3 vel = entity.getDeltaMovement();
            entity.setDeltaMovement(vel.x * 0.3, -2.5, vel.z * 0.3);
            entity.hurtMarked = true;

            // Spawn vines on server side around the entity's feet
            if (player.level() instanceof ServerLevel serverLevel) {
                BlockPos feet = entity.blockPosition();
                spawnVinesAround(serverLevel, feet);
            }

            // Apply slowness + blindness for the trapped effect
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 5, false, true, true));
            living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, true, true));
        }

        // Particle burst on the victim's side (handled client via mixin alternative)
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                player.getX(), player.getY() + 1, player.getZ(),
                30, 1.5, 1.0, 1.5, 0.1
            );
        }
    }

    private static void spawnVinesAround(ServerLevel level, BlockPos center) {
        // Place vine blocks in a small ring around feet to visually trap entity
        BlockState vine = Blocks.VINE.defaultBlockState();
        int[][] offsets = {{1,0,0},{-1,0,0},{0,0,1},{0,0,-1},{1,0,1},{-1,0,-1},{1,0,-1},{-1,0,1}};
        for (int[] off : offsets) {
            BlockPos pos = center.offset(off[0], 0, off[2]);
            if (level.getBlockState(pos).isAir()) {
                level.setBlock(pos, vine, 3);
                // Schedule removal after 3 seconds (60 ticks)
                level.scheduleTick(pos, Blocks.VINE, 60);
            }
        }
    }

    // Call this every tick to decrement cooldowns
    public static void tickCooldowns() {
        cooldowns.replaceAll((id, cd) -> Math.max(0, cd - 1));
    }
}
