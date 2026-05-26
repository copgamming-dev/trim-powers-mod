package com.trimpowers;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.Set;

public class TrimPowersMod implements ModInitializer {
    public static final String MOD_ID = "trim_powers";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {

        // Register /trimpowers command
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            TrimCommand.register(dispatcher));

        // Spawn inferno shrine on first start
        ServerLifecycleEvents.SERVER_STARTED.register(server ->
            InfernoStructureSpawner.spawnIfNeeded(server.overworld()));

        // Add players to Phoenix boss bar on join
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {});

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // Tick cooldowns
            WildTrimAbility.tickCooldowns();
            DuneTrimAbility.tickCooldowns();
            EyeTrimAbility.tickCooldowns();
            SilenceTrimAbility.tickCooldowns();
            CoastTrimAbility.tickCooldowns();
            InfernoTrimAbility.tickCooldowns();
            TideWaveAbility.tickCooldowns();
            RemainingTrimAbilities.tickAllCooldowns();
            RemainingTrimAbilities.tickVexCooldowns();

            // Tick Phoenix God boss
            PhoenixGodBoss.tickAll(server.overworld());

            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                boolean fullSet = TrimUniqueSystem.hasFullMatchingSet(player);

                // Warn players with partial trim sets
                if (!fullSet) {
                    if (hasAnyTrim(player) && player.tickCount % 100 == 0) {
                        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                            "\u00a77\u26A0 Equip all 4 matching trim pieces to unlock powers!"), true);
                    }
                    continue;
                }

                // Material-based passive effects (server-side)
                if (player.tickCount % 40 == 0) {
                    applyMaterialEffects(player);
                }

                // Per-trim passive ticks
                RemainingTrimAbilities.tickSentry(player);
                RemainingTrimAbilities.tickWard(player);
                RemainingTrimAbilities.tickRib(player);
                RemainingTrimAbilities.tickSpire(player);
                RemainingTrimAbilities.tickWayfinder(player);
                RemainingTrimAbilities.tickShaper(player);
                RemainingTrimAbilities.tickSnout(player);
                BoltTrimAbility.tick(player);
                CoastTrimAbility.tickRevolver(player);
                InfernoTrimAbility.tick(player);
                FlowTrimAbility.tick(player);
            }
        });

        LOGGER.info("Trim Powers initialized — fully server-side!");
    }

    private static boolean hasAnyTrim(ServerPlayer player) {
        for (ItemStack stack : player.getArmorSlots()) {
            if (stack.get(DataComponents.TRIM) != null) return true;
        }
        return false;
    }

    private static void applyMaterialEffects(ServerPlayer player) {
        Set<String> materials = new HashSet<>();
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            materials.add(trim.material().getRegisteredName().replace("minecraft:", ""));
        }

        int dur = 60, amp = 0;
        for (String mat : materials) {
            switch (mat) {
                case "amethyst"  -> player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,       dur, amp, true, false, true));
                case "copper"    -> player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,     dur, amp, true, false, true));
                case "diamond"   -> player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,  dur, amp, true, false, true));
                case "emerald"   -> player.addEffect(new MobEffectInstance(MobEffects.REGENERATION,       dur, amp, true, false, true));
                case "gold"      -> player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,       dur, amp, true, false, true));
                case "iron"      -> player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,    dur, amp, true, false, true));
                case "lapis"     -> player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,    dur, amp, true, false, true));
                case "netherite" -> player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED,          dur, amp, true, false, true));
                case "quartz"    -> player.addEffect(new MobEffectInstance(MobEffects.JUMP,               dur, amp, true, false, true));
                case "redstone"  -> player.addEffect(new MobEffectInstance(MobEffects.LUCK,               dur, amp, true, false, true));
            }
        }
    }
}
