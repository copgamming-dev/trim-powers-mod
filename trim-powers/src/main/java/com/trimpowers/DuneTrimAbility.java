package com.trimpowers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DuneTrimAbility {

    public static final int SUMMON_COOLDOWN = 200; // 10 seconds
    private static final Map<UUID, Integer> cooldowns = new HashMap<>();

    public static boolean hasDuneTrim(Player player) {
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String pattern = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String material = trim.material().getRegisteredName().replace("minecraft:", "");
            if (pattern.equals("dune") || material.equals("dune")) return true;
        }
        return false;
    }

    /** Count how many armor pieces have dune trim */
    private static int countDuneArmorPieces(Player player) {
        int count = 0;
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String pattern = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String material = trim.material().getRegisteredName().replace("minecraft:", "");
            if (pattern.equals("dune") || material.equals("dune")) count++;
        }
        return count;
    }

    public static void onCrouch(Player player) {
        if (!hasDuneTrim(player)) return;

        UUID id = player.getUUID();
        int cd = cooldowns.getOrDefault(id, 0);
        if (cd > 0) return;
        cooldowns.put(id, SUMMON_COOLDOWN);

        // Apply Speed 3 + Strength 3 to self
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 2, false, true, true));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,   600, 2, false, true, true));

        // Scale summons with dune armor pieces worn (1-4 pieces)
        int pieces = countDuneArmorPieces(player);
        // 1 piece = 1 husk, 2 = 2 husks + 1 phantom, 3 = 3 husks + 2 phantoms, 4 = 4 husks + 3 phantoms
        int huskCount    = pieces;
        int phantomCount = Math.max(0, pieces - 1);

        if (!(player.level() instanceof ServerLevel serverLevel)) return;

        Vec3 pos = player.position();

        // Summon husks in a ring around player
        for (int i = 0; i < huskCount; i++) {
            double angle = (2 * Math.PI / huskCount) * i;
            double spawnX = pos.x + Math.cos(angle) * 2.5;
            double spawnZ = pos.z + Math.sin(angle) * 2.5;
            BlockPos spawnPos = BlockPos.containing(spawnX, pos.y, spawnZ);

            Husk husk = EntityType.HUSK.create(serverLevel, MobSpawnType.MOB_SUMMONED);
            if (husk != null) {
                husk.moveTo(spawnX, pos.y, spawnZ, (float)(Math.toDegrees(angle)), 0);
                husk.setTarget(null);
                // Make husk persistent so it doesn't despawn
                husk.setPersistenceRequired();
                // Give it a strong boost so it's a real threat
                husk.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 1, false, false));
                husk.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 1, false, false));
                serverLevel.addFreshEntity(husk);
                // Set owner as target hint via custom tag
                husk.getTags().add("trim_powers_ally_" + player.getUUID());
            }
        }

        // Summon phantoms above the player
        for (int i = 0; i < phantomCount; i++) {
            double angle = (2 * Math.PI / Math.max(1, phantomCount)) * i;
            double spawnX = pos.x + Math.cos(angle) * 3.0;
            double spawnZ = pos.z + Math.sin(angle) * 3.0;

            Phantom phantom = EntityType.PHANTOM.create(serverLevel, MobSpawnType.MOB_SUMMONED);
            if (phantom != null) {
                phantom.moveTo(spawnX, pos.y + 4, spawnZ, 0, 0);
                phantom.setPersistenceRequired();
                phantom.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 1, false, false));
                serverLevel.addFreshEntity(phantom);
                phantom.getTags().add("trim_powers_ally_" + player.getUUID());
            }
        }

        // Feedback message
        player.displayClientMessage(
            net.minecraft.network.chat.Component.literal(
                "§6🏜 Dune Army! §e" + huskCount + " husks, " + phantomCount + " phantoms summoned!"
            ), true
        );
    }

    public static void tickCooldowns() {
        cooldowns.replaceAll((id, cd) -> Math.max(0, cd - 1));
    }
}
