package com.trimpowers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Phoenix God — custom multi-phase boss.
 * Spawned from the altar in the Inferno Shrine.
 * Drops the Inferno Trim on death (one time per server restart).
 *
 * Phases:
 *   1. HP > 66%  — flies, shoots fireballs, summons blazes
 *   2. HP 33-66% — faster, rains meteors, sets arena on fire
 *   3. HP < 33%  — berserk, phoenix dives, AOE fire nova every 5s, immune to knockback
 */
public class PhoenixGodBoss {

    // Tracks the living boss per world
    private static final Map<UUID, PhoenixGodBoss> activeBosses = new HashMap<>();

    private final Mob entity; // We use a Blaze as base entity (rides invisible armor stand)
    private final ServerLevel level;
    private final ServerBossEvent bossBar;
    private final UUID bossId;

    private int phase = 1;
    private int tickTimer = 0;
    private boolean dead = false;

    private static final float MAX_HP = 500f;

    // ---- Spawning ----

    public static void spawnAt(ServerLevel level, BlockPos pos) {
        TrimWorldData data = TrimWorldData.get(level);
        if (data.isPhoenixGodAlive()) {
            level.players().forEach(p -> p.displayClientMessage(
                Component.literal("\u00a7c\uD83D\uDD25 The Phoenix God already walks this world!"), false));
            return;
        }

        // Use a Blaze as the base (fire-themed, flies)
        Blaze blaze = EntityType.BLAZE.create(level, MobSpawnType.MOB_SUMMONED);
        if (blaze == null) return;

        // Giant size via attributes
        blaze.moveTo(pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5);
        blaze.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MAX_HP);
        blaze.setHealth(MAX_HP);
        blaze.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.4);
        blaze.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(15.0);
        blaze.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(80.0);
        blaze.setPersistenceRequired();
        blaze.setCustomName(Component.literal("\u00a76\uD83D\uDD25 Phoenix God"));
        blaze.setCustomNameVisible(true);
        // Make it bigger using scale attribute if available
        try {
            var scaleAttr = blaze.getAttribute(Attributes.SCALE);
            if (scaleAttr != null) scaleAttr.setBaseValue(3.0);
        } catch (Exception ignored) {}

        level.addFreshEntity(blaze);

        PhoenixGodBoss boss = new PhoenixGodBoss(blaze, level);
        activeBosses.put(blaze.getUUID(), boss);
        data.markPhoenixGodAlive(blaze.getUUID());

        // Dramatic spawn effects
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.getX(), pos.getY() + 3, pos.getZ(), 10, 2, 2, 2, 0.1);
        level.sendParticles(ParticleTypes.FLAME, pos.getX(), pos.getY() + 3, pos.getZ(), 100, 3, 3, 3, 0.3);
        level.playSound(null, pos, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 5f, 0.5f);

        level.players().forEach(p -> p.displayClientMessage(
            Component.literal("\u00a76\uD83D\uDD25 THE PHOENIX GOD HAS AWAKENED! Find the Inferno Shrine!"), false));
    }

    private PhoenixGodBoss(Blaze entity, ServerLevel level) {
        this.entity = entity;
        this.level  = level;
        this.bossId = entity.getUUID();
        this.bossBar = new ServerBossEvent(
            Component.literal("\u00a76\uD83D\uDD25 Phoenix God"),
            BossEvent.BossBarColor.RED,
            BossEvent.BossBarOverlay.NOTCHED_10
        );
        // Add all players to boss bar
        level.players().forEach(p -> {
            if (p instanceof ServerPlayer sp) bossBar.addPlayer(sp);
        });
    }

    // ---- Tick ----

    public static void tickAll(ServerLevel level) {
        List<UUID> toRemove = new ArrayList<>();
        for (var entry : activeBosses.entrySet()) {
            PhoenixGodBoss boss = entry.getValue();
            if (boss.level != level) continue;
            if (!boss.entity.isAlive() || boss.dead) {
                boss.onDeath();
                toRemove.add(entry.getKey());
            } else {
                boss.tick();
            }
        }
        toRemove.forEach(activeBosses::remove);
    }

    private void tick() {
        tickTimer++;

        float hpPct = entity.getHealth() / MAX_HP;

        // Update boss bar
        bossBar.setProgress(hpPct);

        // Add nearby players to boss bar
        if (tickTimer % 40 == 0) {
            AABB range = entity.getBoundingBox().inflate(80);
            level.getEntitiesOfClass(ServerPlayer.class, range)
                .forEach(bossBar::addPlayer);
        }

        // Update phase
        if (hpPct > 0.66f)      phase = 1;
        else if (hpPct > 0.33f) phase = 2;
        else                     phase = 3;

        // Phase 3: immune to knockback
        if (phase == 3) {
            entity.setDeltaMovement(entity.getDeltaMovement().multiply(0.1, 1, 0.1));
        }

        // Constant fire particles
        if (tickTimer % 3 == 0) {
            level.sendParticles(ParticleTypes.FLAME,
                entity.getX(), entity.getY() + 1, entity.getZ(),
                8, 1.0, 1.0, 1.0, 0.05);
            level.sendParticles(ParticleTypes.LAVA,
                entity.getX(), entity.getY(), entity.getZ(),
                3, 0.5, 0.5, 0.5, 0.02);
        }

        // Phase abilities
        switch (phase) {
            case 1 -> tickPhase1();
            case 2 -> tickPhase2();
            case 3 -> tickPhase3();
        }

        // Set nearby ground on fire always
        if (tickTimer % 60 == 0) spreadFire();
    }

    // PHASE 1: fireballs + blaze minions
    private void tickPhase1() {
        // Shoot fireballs at nearest player every 3s
        if (tickTimer % 60 == 0) {
            getNearestPlayer(40).ifPresent(target -> {
                shootFireball(target, 1);
            });
        }
        // Summon 2 blazes every 20s
        if (tickTimer % 400 == 0) {
            summonBlazeMinions(2);
            broadcast("\u00a7c\uD83D\uDD25 Phoenix God calls its children!");
        }
    }

    // PHASE 2: faster fireballs + meteor shower
    private void tickPhase2() {
        if (tickTimer == 1) {
            entity.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.6);
            broadcast("\u00a7c\uD83D\uDD25 The Phoenix God grows enraged!");
        }
        // Triple fireball spread every 2s
        if (tickTimer % 40 == 0) {
            getNearestPlayer(50).ifPresent(target -> {
                shootFireball(target, 1);
                shootFireball(target, 2);
                shootFireball(target, 3);
            });
        }
        // Meteor shower every 10s
        if (tickTimer % 200 == 0) {
            meteorShower();
        }
        // Summon blazes every 15s
        if (tickTimer % 300 == 0) {
            summonBlazeMinions(3);
        }
    }

    // PHASE 3: berserk — dive attacks, fire nova, rapid fireballs
    private void tickPhase3() {
        if (tickTimer == 1) {
            entity.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.9);
            broadcast("\u00a7c\u2604 PHOENIX GOD ENTERS FINAL FORM! \u00a76RUN!");
            level.playSound(null, entity.blockPosition(),
                SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 5f, 0.4f);
        }
        // Rapid fireballs every second
        if (tickTimer % 20 == 0) {
            getNearestPlayer(60).ifPresent(target -> shootFireball(target, 1));
        }
        // Fire nova every 5s — damages all players in 15 blocks
        if (tickTimer % 100 == 0) {
            fireNova();
        }
        // Phoenix dive every 8s — teleport above nearest player and dive
        if (tickTimer % 160 == 0) {
            getNearestPlayer(50).ifPresent(this::phoenixDive);
        }
        // Constant blaze spam
        if (tickTimer % 200 == 0) {
            summonBlazeMinions(5);
        }
    }

    private void shootFireball(Player target, int spread) {
        Vec3 origin = entity.getEyePosition();
        Vec3 dir = target.getEyePosition().subtract(origin).normalize();
        // Add spread offset
        if (spread > 1) {
            Random rng = new Random();
            dir = dir.add(
                (rng.nextDouble() - 0.5) * 0.3,
                (rng.nextDouble() - 0.5) * 0.1,
                (rng.nextDouble() - 0.5) * 0.3
            ).normalize();
        }
        LargeFireball fireball = EntityType.FIREBALL.create(level, MobSpawnType.MOB_SUMMONED);
        if (fireball == null) return;
        fireball.moveTo(origin.x, origin.y, origin.z);
        fireball.setDeltaMovement(dir.scale(1.8));
        fireball.setOwner(entity);
        level.addFreshEntity(fireball);
    }

    private void meteorShower() {
        broadcast("\u00a7c\u2604 METEOR SHOWER!");
        Random rng = new Random();
        Vec3 center = entity.position();
        for (int i = 0; i < 8; i++) {
            double x = center.x + (rng.nextDouble() - 0.5) * 30;
            double z = center.z + (rng.nextDouble() - 0.5) * 30;
            BlockPos above = BlockPos.containing(x, center.y + 20, z);
            LargeFireball fb = EntityType.FIREBALL.create(level, MobSpawnType.MOB_SUMMONED);
            if (fb == null) continue;
            fb.moveTo(above.getX(), above.getY(), above.getZ());
            fb.setDeltaMovement(0, -2.0, 0);
            fb.setOwner(entity);
            level.addFreshEntity(fb);
        }
        level.playSound(null, entity.blockPosition(),
            SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3f, 0.6f);
    }

    private void fireNova() {
        broadcast("\u00a7c\uD83D\uDD25 FIRE NOVA!");
        AABB box = entity.getBoundingBox().inflate(15);
        level.getEntitiesOfClass(Player.class, box).forEach(p -> {
            p.hurt(level.damageSources().onFire(), 10f);
            p.setSecondsOnFire(5);
            // Knockback away
            Vec3 push = p.position().subtract(entity.position()).normalize().scale(2.5);
            p.setDeltaMovement(push.x, 0.8, push.z);
        });
        // Ring of fire particles
        for (double a = 0; a < Math.PI * 2; a += Math.PI / 12) {
            double px = entity.getX() + Math.cos(a) * 15;
            double pz = entity.getZ() + Math.sin(a) * 15;
            level.sendParticles(ParticleTypes.FLAME, px, entity.getY(), pz, 5, 0.2, 0.5, 0.2, 0.1);
        }
        level.playSound(null, entity.blockPosition(),
            SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 3f, 0.5f);
    }

    private void phoenixDive(Player target) {
        // Teleport above target
        entity.moveTo(target.getX(), target.getY() + 12, target.getZ());
        entity.setDeltaMovement(0, -3.5, 0);
        level.sendParticles(ParticleTypes.FLAME,
            entity.getX(), entity.getY(), entity.getZ(), 30, 1, 1, 1, 0.3);
        level.playSound(null, entity.blockPosition(),
            SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 2f, 1.5f);
    }

    private void summonBlazeMinions(int count) {
        for (int i = 0; i < count; i++) {
            Blaze blaze = EntityType.BLAZE.create(level, MobSpawnType.MOB_SUMMONED);
            if (blaze == null) continue;
            double angle = (Math.PI * 2 / count) * i;
            blaze.moveTo(
                entity.getX() + Math.cos(angle) * 3,
                entity.getY(),
                entity.getZ() + Math.sin(angle) * 3
            );
            blaze.setPersistenceRequired();
            blaze.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 6000, 1, false, false));
            level.addFreshEntity(blaze);
        }
    }

    private void spreadFire() {
        BlockPos center = entity.blockPosition();
        Random rng = new Random();
        for (int i = 0; i < 5; i++) {
            int dx = rng.nextInt(11) - 5;
            int dz = rng.nextInt(11) - 5;
            BlockPos bp = center.offset(dx, -1, dz).above();
            if (level.getBlockState(bp).isAir()) {
                level.setBlock(bp, Blocks.FIRE.defaultBlockState(), 3);
            }
        }
    }

    private void onDeath() {
        dead = true;
        bossBar.removeAllPlayers();

        TrimWorldData data = TrimWorldData.get(level);
        data.markPhoenixGodDead();

        // Drop the Inferno Trim at death location
        ItemStack infernoTrim = InfernoStructureSpawner.createInfernoTrimItem();
        entity.spawnAtLocation(infernoTrim);

        // Also drop loot
        entity.spawnAtLocation(new ItemStack(Items.NETHER_STAR, 3));
        entity.spawnAtLocation(new ItemStack(Items.BLAZE_ROD, 32));
        entity.spawnAtLocation(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 5));

        // Death explosion
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
            entity.getX(), entity.getY() + 2, entity.getZ(), 20, 3, 3, 3, 0.2);
        level.sendParticles(ParticleTypes.FLAME,
            entity.getX(), entity.getY() + 2, entity.getZ(), 200, 4, 4, 4, 0.5);
        level.playSound(null, entity.blockPosition(),
            SoundEvents.ENDER_DRAGON_DEATH, SoundSource.HOSTILE, 5f, 1f);

        broadcast("\u00a76\uD83D\uDD25 The Phoenix God has been slain! The Inferno Trim lies at its feet...");
    }

    private void broadcast(String msg) {
        level.players().forEach(p -> p.displayClientMessage(
            Component.literal(msg), false));
    }

    private Optional<Player> getNearestPlayer(double range) {
        return level.getEntitiesOfClass(Player.class,
                entity.getBoundingBox().inflate(range))
            .stream()
            .filter(p -> !p.isSpectator())
            .min(Comparator.comparingDouble(p -> p.distanceTo(entity)));
    }

    // ---- Static helpers ----

    public static void addPlayerToBossBars(ServerPlayer player) {
        activeBosses.values().forEach(b -> b.bossBar.addPlayer(player));
    }
}
