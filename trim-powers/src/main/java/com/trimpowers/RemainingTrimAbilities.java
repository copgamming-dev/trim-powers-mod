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
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.*;

public class RemainingTrimAbilities {

    public static boolean hasTrim(Player player, String name) {
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String p = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String m = trim.material().getRegisteredName().replace("minecraft:", "");
            if (p.equals(name) || m.equals(name)) return true;
        }
        return false;
    }

    private static final Map<String, Integer> cooldowns = new HashMap<>();

    private static boolean checkCooldown(String trim, UUID id, int ticks) {
        String key = trim + ":" + id;
        if (cooldowns.getOrDefault(key, 0) > 0) return false;
        cooldowns.put(key, ticks);
        return true;
    }

    public static void tickAllCooldowns() {
        cooldowns.replaceAll((k, v) -> Math.max(0, v - 1));
    }

    // ===================== SENTRY =====================
    public static void tickSentry(Player player) {
        if (!hasTrim(player, "sentry")) return;
        if (player.level().isClientSide()) return;
        if (player.tickCount % 40 != 0) return;

        AABB box = player.getBoundingBox().inflate(20);
        List<Player> nearby = player.level().getEntitiesOfClass(Player.class, box);
        int found = 0;
        for (Player other : nearby) {
            if (other.getUUID().equals(player.getUUID())) continue;
            if (other.isInvisible() || other.isCrouching()) {
                other.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false, true));
                found++;
            }
        }
        if (found > 0) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                "\u00a7c\uD83D\uDD0D Sentry: \u00a7e" + found + " hidden player(s) revealed!"), true);
        }
    }

    // ===================== VEX =====================
    private static final Map<UUID, Integer> vexCooldowns = new HashMap<>();

    public static void onVexDamage(Player player) {
        if (!hasTrim(player, "vex")) return;
        if (player.level().isClientSide()) return;
        UUID id = player.getUUID();
        if (vexCooldowns.getOrDefault(id, 0) > 0) return;
        vexCooldowns.put(id, 160);
        if (!(player.level() instanceof ServerLevel sl)) return;
        for (int i = 0; i < 2; i++) {
            Vex vex = EntityType.VEX.create(sl, MobSpawnType.MOB_SUMMONED);
            if (vex == null) continue;
            double angle = Math.PI * i;
            vex.moveTo(player.getX() + Math.cos(angle) * 1.5, player.getY() + 1.5, player.getZ() + Math.sin(angle) * 1.5);
            vex.setPersistenceRequired();
            vex.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 400, 2, false, false));
            vex.getTags().add("trim_vex_ally_" + id);
            sl.addFreshEntity(vex);
        }
        sl.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1, player.getZ(), 20, 0.5, 0.5, 0.5, 0.1);
        sl.playSound(null, player.blockPosition(), SoundEvents.VEX_CHARGE, SoundSource.PLAYERS, 1f, 1f);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("\u00a75\uD83D\uDC7B Vex allies summoned!"), true);
    }

    public static void tickVexCooldowns() {
        vexCooldowns.replaceAll((id, cd) -> Math.max(0, cd - 1));
    }

    // ===================== WARD =====================
    private static final Map<UUID, Boolean> wardShieldActive = new HashMap<>();
    private static final Map<UUID, Integer> wardRechargeTimers = new HashMap<>();

    public static void tickWard(Player player) {
        if (!hasTrim(player, "ward")) return;
        if (player.level().isClientSide()) return;
        UUID id = player.getUUID();
        if (!wardShieldActive.getOrDefault(id, false)) {
            int timer = wardRechargeTimers.getOrDefault(id, 0) + 1;
            wardRechargeTimers.put(id, timer);
            if (timer >= 600) {
                wardShieldActive.put(id, true);
                wardRechargeTimers.put(id, 0);
                player.displayClientMessage(net.minecraft.network.chat.Component.literal("\u00a7b\uD83D\uDEE1 Ward Shield ready!"), true);
                if (player.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(), 30, 0.8, 0.8, 0.8, 0.05);
                    sl.playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 1.5f);
                }
            }
        }
    }

    public static boolean onWardHit(Player player) {
        if (!hasTrim(player, "ward")) return false;
        UUID id = player.getUUID();
        if (!wardShieldActive.getOrDefault(id, false)) return false;
        wardShieldActive.put(id, false);
        wardRechargeTimers.put(id, 0);
        if (player.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 1, player.getZ(), 5, 0.3, 0.3, 0.3, 0.1);
            sl.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.5f, 0.5f);
        }
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("\u00a7b\uD83D\uDEE1 Ward Shield absorbed the hit! Recharging..."), true);
        return true;
    }

    // ===================== RIB =====================
    private static final Map<UUID, Boolean> ribBerserk = new HashMap<>();

    public static void tickRib(Player player) {
        if (!hasTrim(player, "rib")) return;
        if (player.level().isClientSide()) return;
        UUID id = player.getUUID();
        boolean lowHp = player.getHealth() / player.getMaxHealth() <= 0.2f;
        boolean wasBerserk = ribBerserk.getOrDefault(id, false);
        if (lowHp) {
            ribBerserk.put(id, true);
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,    60, 2, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,      60, 2, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 1, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION,      60, 0, true, false, true));
            if (!wasBerserk && player.level() instanceof ServerLevel sl) {
                for (int i = 0; i < 2; i++) {
                    Skeleton sk = EntityType.SKELETON.create(sl, MobSpawnType.MOB_SUMMONED);
                    if (sk == null) continue;
                    double angle = Math.PI * i;
                    sk.moveTo(player.getX() + Math.cos(angle) * 2, player.getY(), player.getZ() + Math.sin(angle) * 2);
                    sk.setPersistenceRequired();
                    sk.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 1, false, false));
                    sk.getTags().add("trim_rib_ally_" + id);
                    sl.addFreshEntity(sk);
                }
                sl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, player.getX(), player.getY()+1, player.getZ(), 15, 0.5, 0.5, 0.5, 0.2);
                sl.playSound(null, player.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6f, 1.5f);
                player.displayClientMessage(net.minecraft.network.chat.Component.literal("\u00a7c\uD83D\uDC80 RIB BERSERK!"), true);
            }
        } else {
            ribBerserk.put(id, false);
        }
    }

    // ===================== SPIRE =====================
    public static void tickSpire(Player player) {
        if (!hasTrim(player, "spire")) return;
        if (player.level().isClientSide()) return;
        if (!checkCooldown("spire", player.getUUID(), 80)) return;
        AABB box = player.getBoundingBox().inflate(8);
        List<LivingEntity> nearby = player.level().getEntitiesOfClass(LivingEntity.class, box);
        for (LivingEntity e : nearby) {
            if (e.getUUID().equals(player.getUUID())) continue;
            if (e instanceof Player) continue;
            e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 40, 3, false, true, true));
        }
        if (!nearby.isEmpty() && player.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.DRAGON_BREATH, player.getX(), player.getY()+1, player.getZ(), 20, 1.5, 0.5, 1.5, 0.05);
            sl.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.5f, 1.8f);
        }
    }

    // ===================== WAYFINDER =====================
    private static final Map<UUID, Integer> wayfinderCrouchTicks = new HashMap<>();

    @SuppressWarnings("unchecked")
    private static final ResourceKey<Structure>[] STRUCTURES = new ResourceKey[]{
        BuiltinStructures.VILLAGE_PLAINS,
        BuiltinStructures.VILLAGE_DESERT,
        BuiltinStructures.VILLAGE_SAVANNA,
        BuiltinStructures.VILLAGE_SNOWY,
        BuiltinStructures.VILLAGE_TAIGA,
        BuiltinStructures.PILLAGER_OUTPOST,
        BuiltinStructures.WOODLAND_MANSION,
        BuiltinStructures.JUNGLE_TEMPLE,
        BuiltinStructures.DESERT_PYRAMID,
        BuiltinStructures.IGLOO,
        BuiltinStructures.SHIPWRECK,
        BuiltinStructures.SWAMP_HUT,
        BuiltinStructures.STRONGHOLD,
        BuiltinStructures.OCEAN_MONUMENT,
        BuiltinStructures.FORTRESS,
        BuiltinStructures.BASTION_REMNANT,
        BuiltinStructures.END_CITY,
        BuiltinStructures.ANCIENT_CITY,
        BuiltinStructures.TRAIL_RUINS,
        BuiltinStructures.TRIAL_CHAMBERS,
    };

    private static final Random wayfinderRandom = new Random();

    @SuppressWarnings("unchecked")
    public static void tickWayfinder(Player player) {
        if (!hasTrim(player, "wayfinder")) return;
        if (player.level().isClientSide()) return;

        // Passive buffs
        player.addEffect(new MobEffectInstance(MobEffects.SATURATION,     40, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,  40, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,    40, 0, true, false, true));

        UUID id = player.getUUID();
        if (player.isCrouching()) {
            int ticks = wayfinderCrouchTicks.getOrDefault(id, 0) + 1;
            wayfinderCrouchTicks.put(id, ticks);

            if (ticks < 60 && ticks % 20 == 0) {
                int secsLeft = (60 - ticks) / 20;
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "\u00a7a\uD83E\uDDED Wayfinder charging... \u00a7e" + secsLeft + "s"), true);
            }

            if (ticks >= 60) {
                wayfinderCrouchTicks.put(id, 0);
                if (!(player.level() instanceof ServerLevel sl)) return;

                ResourceKey<Structure> structureKey =
                    (ResourceKey<Structure>) STRUCTURES[wayfinderRandom.nextInt(STRUCTURES.length)];

                var structureRegistry = sl.registryAccess()
                    .registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
                var structure = structureRegistry.get(structureKey);

                if (structure == null) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "\u00a7c\uD83E\uDDED Structure registry error!"), false);
                    return;
                }

                var result = sl.getChunkSource().getGenerator()
                    .findNearestMapStructure(sl,
                        net.minecraft.core.HolderSet.direct(structureRegistry.wrapAsHolder(structure)),
                        player.blockPosition(), 100, false);

                if (result == null) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "\u00a7c\uD83E\uDDED No nearby structure found \u2014 try again!"), false);
                    return;
                }

                BlockPos dest = result.getFirst();
                String rawName = structureKey.location().getPath().replace("_", " ");
                String[] words = rawName.split(" ");
                StringBuilder pretty = new StringBuilder();
                for (String w : words)
                    pretty.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(" ");

                player.teleportTo(dest.getX() + 0.5, dest.getY() + 1, dest.getZ() + 0.5);

                sl.sendParticles(ParticleTypes.PORTAL,
                    dest.getX(), dest.getY() + 1, dest.getZ(), 40, 0.8, 1.2, 0.8, 0.4);
                sl.playSound(null, dest, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1f, 0.8f);

                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "\u00a7a\uD83E\uDDED Transported to: \u00a7e" + pretty.toString().trim() + "\u00a7a!"), false);
            }
        } else {
            wayfinderCrouchTicks.put(id, 0);
        }
    }

    // ===================== SHAPER =====================
    private static final Set<UUID> shaperTunnelActive = new HashSet<>();

    public static void onShaperCrouchJump(Player player) {
        if (!hasTrim(player, "shaper")) return;
        UUID id = player.getUUID();
        if (shaperTunnelActive.contains(id)) {
            shaperTunnelActive.remove(id);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("\u00a76\u26CF Shaper tunnel OFF"), true);
        } else {
            shaperTunnelActive.add(id);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("\u00a76\u26CF Shaper tunnel ON!"), true);
        }
    }

    public static void tickShaper(Player player) {
        if (!hasTrim(player, "shaper")) return;
        if (player.level().isClientSide()) return;
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 40, 1, true, false, true));
        UUID id = player.getUUID();
        if (!shaperTunnelActive.contains(id)) return;
        if (player.tickCount % 5 != 0) return;
        if (!(player.level() instanceof ServerLevel sl)) return;
        net.minecraft.world.phys.Vec3 look = player.getLookAngle();
        look = new net.minecraft.world.phys.Vec3(look.x, 0, look.z).normalize();
        BlockPos center = player.blockPosition();
        for (int forward = 1; forward <= 2; forward++) {
            for (int height = 0; height <= 1; height++) {
                BlockPos bp = BlockPos.containing(
                    center.getX() + look.x * forward,
                    center.getY() + height,
                    center.getZ() + look.z * forward
                );
                var state = sl.getBlockState(bp);
                if (!state.isAir() && state.getDestroySpeed(sl, bp) < 50f) {
                    sl.destroyBlock(bp, true, player);
                }
            }
        }
    }

    // ===================== RAISER =====================
    private static final Map<UUID, Integer> raiserZombieCount = new HashMap<>();

    public static void onRaiserKill(Player player, LivingEntity killed) {
        if (!hasTrim(player, "raiser")) return;
        if (player.level().isClientSide()) return;
        if (!(player.level() instanceof ServerLevel sl)) return;
        UUID id = player.getUUID();
        int count = raiserZombieCount.getOrDefault(id, 0);
        if (count >= 5) return;
        Zombie zombie = EntityType.ZOMBIE.create(sl, MobSpawnType.MOB_SUMMONED);
        if (zombie == null) return;
        zombie.moveTo(killed.getX(), killed.getY(), killed.getZ(), 0, 0);
        zombie.setPersistenceRequired();
        zombie.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,   600, 1, false, false));
        zombie.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 0, false, false));
        zombie.getTags().add("trim_raiser_ally_" + id);
        sl.addFreshEntity(zombie);
        raiserZombieCount.put(id, count + 1);
        sl.sendParticles(ParticleTypes.SOUL, killed.getX(), killed.getY() + 1, killed.getZ(), 10, 0.3, 0.5, 0.3, 0.05);
        sl.playSound(null, BlockPos.containing(killed.position()), SoundEvents.ZOMBIE_AMBIENT, SoundSource.PLAYERS, 1f, 0.5f);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
            "\u00a72\u2620 Raised! \u00a77(" + (count+1) + "/5 undead)"), true);
    }

    // ===================== SNOUT =====================
    public static void tickSnout(Player player) {
        if (!hasTrim(player, "snout")) return;
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,    40, 1, true, false, true));
    }

    public static void onSnoutAttack(Player player, LivingEntity target) {
        if (!hasTrim(player, "snout")) return;
        if (player.level().isClientSide()) return;
        if (target instanceof Player targetPlayer && targetPlayer.isBlocking()) {
            targetPlayer.getCooldowns().addCooldown(net.minecraft.world.item.Items.SHIELD, 100);
            targetPlayer.stopUsingItem();
            if (player.level() instanceof ServerLevel sl) {
                sl.playSound(null, targetPlayer.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 1f, 1f);
            }
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("\u00a76\uD83D\uDC17 Shield BASHED!"), true);
        }
    }
}
