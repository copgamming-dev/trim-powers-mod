package com.trimpowers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public class InfernoTrimAbility {

    private static final Map<UUID, Boolean> phoenixUsed     = new HashMap<>();
    private static final Map<UUID, Integer> meteorCooldowns = new HashMap<>();
    private static final Map<UUID, Integer> auraTicks       = new HashMap<>();

    public static boolean hasFullInfernoSet(Player player) {
        int count = 0;
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String p = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String m = trim.material().getRegisteredName().replace("minecraft:", "");
            if (p.equals("inferno") || m.equals("inferno")) count++;
        }
        return count == 4;
    }

    /** Called every server tick per player */
    public static void tick(Player player) {
        if (!hasFullInfernoSet(player)) return;
        if (player.level().isClientSide()) return;
        if (!(player.level() instanceof ServerLevel sl)) return;

        UUID id = player.getUUID();

        // --- PASSIVE BUFFS ---
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,  40, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,     40, 3, true, false, true)); // Strength 4
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,40, 1, true, false, true)); // Resistance 2
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,   40, 2, true, false, true)); // Speed 3
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION,     40, 1, true, false, true)); // Regen 2

        // Player glows orange (simulate with particles)
        if (player.tickCount % 5 == 0) {
            sl.sendParticles(ParticleTypes.FLAME,
                player.getX(), player.getY() + 1, player.getZ(),
                3, 0.3, 0.6, 0.3, 0.02);
            sl.sendParticles(ParticleTypes.LAVA,
                player.getX(), player.getY() + 0.5, player.getZ(),
                1, 0.4, 0.4, 0.4, 0.01);
        }

        // --- INFERNO AURA: sets nearby entities on fire, deals 2 damage every 2s ---
        int aura = auraTicks.getOrDefault(id, 0) + 1;
        auraTicks.put(id, aura);
        if (aura % 40 == 0) {
            AABB box = player.getBoundingBox().inflate(5);
            List<LivingEntity> nearby = sl.getEntitiesOfClass(LivingEntity.class, box);
            for (LivingEntity e : nearby) {
                if (e.getUUID().equals(id)) continue;
                e.setSecondsOnFire(5);
                e.hurt(sl.damageSources().onFire(), 2f);
            }
        }

        // --- METEOR STRIKE: every 8s, 5 fireballs rain on nearby enemies ---
        int mcd = meteorCooldowns.getOrDefault(id, 0);
        if (mcd > 0) {
            meteorCooldowns.put(id, mcd - 1);
        } else {
            meteorCooldowns.put(id, 160); // 8s
            AABB box = player.getBoundingBox().inflate(16);
            List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box);
            targets.removeIf(e -> e.getUUID().equals(id));

            if (!targets.isEmpty()) {
                Random rng = new Random();
                int strikes = Math.min(5, targets.size() * 2);
                for (int i = 0; i < strikes; i++) {
                    LivingEntity target = targets.get(rng.nextInt(targets.size()));
                    BlockPos above = BlockPos.containing(
                        target.getX() + (rng.nextDouble() - 0.5) * 4,
                        target.getY() + 12,
                        target.getZ() + (rng.nextDouble() - 0.5) * 4
                    );
                    net.minecraft.world.entity.projectile.LargeFireball fireball =
                        EntityType.FIREBALL.create(sl, MobSpawnType.MOB_SUMMONED);
                    if (fireball == null) continue;
                    fireball.moveTo(above.getX(), above.getY(), above.getZ());
                    Vec3 dir = target.position().add(0, 1, 0)
                        .subtract(Vec3.atCenterOf(above)).normalize();
                    fireball.setDeltaMovement(dir.scale(1.5));
                    fireball.setOwner(player);
                    sl.addFreshEntity(fireball);
                }
                player.displayClientMessage(
                    net.minecraft.network.chat.Component.literal(
                        "\u00a7c\u2604 METEOR STRIKE!"), true);
            }
        }
    }

    /** Called when player dies — phoenix resurrection */
    public static boolean onDeath(ServerPlayer player) {
        if (!hasFullInfernoSet(player)) return false;
        UUID id = player.getUUID();
        if (phoenixUsed.getOrDefault(id, false)) return false; // one use per life

        phoenixUsed.put(id, true);

        // Heal to full
        player.setHealth(player.getMaxHealth());

        // Massive explosion at death point
        if (player.level() instanceof ServerLevel sl) {
            // Kill all nearby entities
            AABB box = player.getBoundingBox().inflate(6);
            sl.getEntitiesOfClass(LivingEntity.class, box).forEach(e -> {
                if (!e.getUUID().equals(id)) {
                    e.hurt(sl.damageSources().explosion(null, player), Float.MAX_VALUE);
                }
            });

            // Set nearby blocks on fire
            BlockPos center = player.blockPosition();
            Random rng = new Random();
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    BlockPos bp = center.offset(dx, 0, dz);
                    BlockPos above = bp.above();
                    if (sl.getBlockState(above).isAir() && rng.nextFloat() < 0.4f) {
                        sl.setBlock(above, Blocks.FIRE.defaultBlockState(), 3);
                    }
                }
            }

            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                player.getX(), player.getY() + 1, player.getZ(), 5, 1, 1, 1, 0.1);
            sl.sendParticles(ParticleTypes.FLAME,
                player.getX(), player.getY() + 1, player.getZ(), 80, 2, 2, 2, 0.3);
            sl.playSound(null, player.blockPosition(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3f, 0.5f);
        }

        player.displayClientMessage(
            net.minecraft.network.chat.Component.literal(
                "\u00a76\uD83D\uDD25 PHOENIX RESURRECTION! \u00a7cOne use remaining none."), false);

        return true; // cancel death
    }

    /** Reset phoenix on respawn (natural respawn after phoenix is already used) */
    public static void onRespawn(UUID id) {
        phoenixUsed.remove(id); // fresh life = fresh phoenix
    }

    public static void tickCooldowns() {
        meteorCooldowns.replaceAll((id, cd) -> Math.max(0, cd - 1));
    }
}
