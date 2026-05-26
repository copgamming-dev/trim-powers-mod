package com.trimpowers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;

import java.util.*;

public class CoastTrimAbility {

    // --- Cannon boat ---
    private static final Map<UUID, UUID> playerBoat = new HashMap<>(); // player -> boat entity id (stored as UUID)
    private static final int CANNON_COOLDOWN = 60; // 3s between cannon salvos
    private static final Map<UUID, Integer> cannonCooldowns = new HashMap<>();

    // --- Revolver ---
    private static final int REVOLVER_TICKS_PER_SHOT = 15; // 0.75s between shots (slow but infinite)
    private static final Map<UUID, Integer> revolverTimers = new HashMap<>();
    private static final Map<UUID, Boolean> revolverTriggerHeld = new HashMap<>();

    public static boolean hasCoastTrim(Player player) {
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String pattern = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String material = trim.material().getRegisteredName().replace("minecraft:", "");
            if (pattern.equals("coast") || material.equals("coast")) return true;
        }
        return false;
    }

    // ===================== CANNON BOAT =====================

    /** Called when player right-clicks holding any boat item */
    public static boolean onRightClickBoat(ServerPlayer player, ItemStack heldItem) {
        if (!hasCoastTrim(player)) return false;

        // Check if holding a boat
        if (!heldItem.is(Items.OAK_BOAT) && !heldItem.is(Items.SPRUCE_BOAT)
         && !heldItem.is(Items.BIRCH_BOAT) && !heldItem.is(Items.JUNGLE_BOAT)
         && !heldItem.is(Items.ACACIA_BOAT) && !heldItem.is(Items.DARK_OAK_BOAT)
         && !heldItem.is(Items.MANGROVE_BOAT) && !heldItem.is(Items.BAMBOO_RAFT)
         && !heldItem.is(Items.CHERRY_BOAT)) {
            return false;
        }

        if (!(player.level() instanceof ServerLevel sl)) return false;

        Vec3 pos = player.position().add(player.getLookAngle().scale(3));

        // Spawn the boat
        Boat boat = EntityType.OAK_BOAT.create(sl, MobSpawnType.MOB_SUMMONED);
        if (boat == null) return false;
        boat.moveTo(pos.x, pos.y, pos.z, player.getYRot(), 0);
        boat.setPersistenceRequired();
        boat.getTags().add("coast_cannon_boat_" + player.getUUID());
        sl.addFreshEntity(boat);

        // Consume one boat item
        if (!player.isCreative()) heldItem.shrink(1);

        player.displayClientMessage(
            Component.literal("§b⚓ Cannon boat deployed! §7Right-click to fire cannons"), false);

        // Store boat reference
        playerBoat.put(player.getUUID(), boat.getUUID());

        // Smoke effect
        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
            pos.x, pos.y + 1, pos.z, 10, 0.5, 0.5, 0.5, 0.02);
        sl.playSound(null, BlockPos.containing(pos),
            SoundEvents.BOAT_PADDLE_WATER, SoundSource.PLAYERS, 1f, 0.8f);

        return true;
    }

    /** Fire cannons from the player's boat — one TNT left, one right */
    public static void fireCannons(ServerPlayer player) {
        UUID id = player.getUUID();
        if (cannonCooldowns.getOrDefault(id, 0) > 0) {
            int secs = (int) Math.ceil(cannonCooldowns.get(id) / 20.0);
            player.displayClientMessage(
                Component.literal("§7Cannons reloading: §e" + secs + "s"), true);
            return;
        }

        if (!(player.level() instanceof ServerLevel sl)) return;

        Vec3 look = player.getLookAngle();
        // Perpendicular vectors for left/right cannon offset
        Vec3 right = new Vec3(-look.z, 0, look.x).normalize();
        Vec3 left  = right.scale(-1);

        Vec3 origin = player.position().add(0, 1.5, 0);

        for (Vec3 side : new Vec3[]{left, right}) {
            Vec3 cannonPos = origin.add(side.scale(2.0));

            PrimedTnt tnt = EntityType.TNT.create(sl, MobSpawnType.MOB_SUMMONED);
            if (tnt == null) continue;
            tnt.moveTo(cannonPos.x, cannonPos.y, cannonPos.z);
            // Fire forward and slightly upward
            tnt.setDeltaMovement(
                look.x * 2.5 + side.x * 0.3,
                look.y * 2.5 + 0.4,
                look.z * 2.5 + side.z * 0.3
            );
            tnt.setFuse(40); // explodes after 2 seconds in flight
            sl.addFreshEntity(tnt);

            // Muzzle flash particles
            sl.sendParticles(ParticleTypes.EXPLOSION,
                cannonPos.x, cannonPos.y, cannonPos.z, 3, 0.1, 0.1, 0.1, 0.1);
            sl.sendParticles(ParticleTypes.SMOKE,
                cannonPos.x, cannonPos.y, cannonPos.z, 8, 0.2, 0.2, 0.2, 0.05);
        }

        sl.playSound(null, player.blockPosition(),
            SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.5f, 1.2f);

        cannonCooldowns.put(id, CANNON_COOLDOWN);
        player.displayClientMessage(Component.literal("§b💥 CANNON FIRE!"), true);
    }

    // ===================== REVOLVER =====================

    /** Call every server tick per player */
    public static void tickRevolver(ServerPlayer player) {
        if (!hasCoastTrim(player)) return;
        if (!(player.level() instanceof ServerLevel sl)) return;

        UUID id = player.getUUID();

        // Decrement revolver timer
        int timer = revolverTimers.getOrDefault(id, 0);
        if (timer > 0) {
            revolverTimers.put(id, timer - 1);
            return;
        }

        // Check if player is holding the revolver (we use crossbow as stand-in)
        boolean holdingRevolver = player.getMainHandItem().is(Items.CROSSBOW)
                               || player.getOffhandItem().is(Items.CROSSBOW);
        if (!holdingRevolver) return;

        // Check if player is attacking (sneaking + use counts as "trigger pulled")
        // Use attack indicator: fire if player recently attacked
        // We detect via a tag set client-side via keybind
        if (!revolverTriggerHeld.getOrDefault(id, false)) return;

        fireRevolver(player, sl);
        revolverTimers.put(id, REVOLVER_TICKS_PER_SHOT);
    }

    private static void fireRevolver(ServerPlayer player, ServerLevel sl) {
        Vec3 origin = player.getEyePosition();
        Vec3 dir    = player.getLookAngle().normalize();

        // Spawn a fast arrow as the bullet
        net.minecraft.world.entity.projectile.Arrow arrow =
            EntityType.ARROW.create(sl, MobSpawnType.MOB_SUMMONED);
        if (arrow == null) return;

        arrow.moveTo(origin.x, origin.y, origin.z, player.getYRot(), player.getXRot());
        arrow.shoot(dir.x, dir.y, dir.z, 4.5f, 0.5f); // very fast, low spread
        arrow.setOwner(player);
        arrow.setBaseDamage(8.0); // high damage per bullet
        arrow.setCritArrow(true);
        arrow.setPierceLevel((byte) 2); // pierces 2 entities
        arrow.setPersistenceRequired();
        sl.addFreshEntity(arrow);

        // Gunshot sound
        sl.playSound(null, player.blockPosition(),
            SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1f, 1.8f);

        // Muzzle flash
        sl.sendParticles(ParticleTypes.CRIT,
            origin.x + dir.x, origin.y + dir.y, origin.z + dir.z,
            5, 0.1, 0.1, 0.1, 0.3);
    }

    public static void setRevolverTrigger(UUID id, boolean held) {
        revolverTriggerHeld.put(id, held);
    }

    public static void tickCooldowns() {
        cannonCooldowns.replaceAll((id, cd) -> Math.max(0, cd - 1));
    }

    /** Called directly from /trimpowers revolver command */
    public static void fireRevolverFromCommand(ServerPlayer player) {
        if (!hasCoastTrim(player)) return;
        if (!(player.level() instanceof ServerLevel sl)) return;
        java.util.UUID id = player.getUUID();
        int timer = revolverTimers.getOrDefault(id, 0);
        if (timer > 0) return; // still on cooldown
        fireRevolver(player, sl);
        revolverTimers.put(id, REVOLVER_TICKS_PER_SHOT);
    }

}