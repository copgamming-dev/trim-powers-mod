package com.trimpowers;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

public class FlowTrimAbility {

    public static boolean hasFlowTrim(Player player) {
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String pattern = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String material = trim.material().getRegisteredName().replace("minecraft:", "");
            if (pattern.equals("flow") || material.equals("flow")) return true;
        }
        return false;
    }

    public static boolean isHoldingMace(Player player) {
        return player.getMainHandItem().is(Items.MACE)
            || player.getOffhandItem().is(Items.MACE);
    }

    /** Called every tick — passively buffs mace and removes attack cooldown */
    public static void tick(Player player) {
        if (!hasFlowTrim(player)) return;
        if (!isHoldingMace(player)) return;

        // Remove attack cooldown entirely every tick
        player.resetAttackStrengthTicker();

        // Massive mace buffs while holding it
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,   40, 4, true, false, true)); // Strength 5
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1, true, false, true)); // Speed 2
        player.addEffect(new MobEffectInstance(MobEffects.JUMP,           40, 2, true, false, true)); // Jump Boost 3 (for mace fall damage)
        player.addEffect(new MobEffectInstance(MobEffects.LUCK,           40, 2, true, false, true)); // Luck 3
    }
}
