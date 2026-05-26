package com.trimpowers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.level.block.Blocks;

/**
 * Enforces:
 *  1. Only one of each trim template per world
 *  2. Trim templates have 4 uses before being consumed
 *  3. Powers only work with full 4-piece matching trim set
 */
public class TrimUniqueSystem {

    private static final String[] ALL_TRIM_NAMES = {
        "sentry", "dune", "coast", "wild", "ward", "eye", "vex", "tide",
        "snout", "rib", "wayfinder", "shaper", "raiser", "spire",
        "silence", "flow", "bolt", "host", "inferno"
    };

    /**
     * Called when a player picks up or receives a smithing template.
     * If it's a trim template, checks world uniqueness and cancels if already claimed.
     */
    public static boolean onPickupTrimTemplate(ServerPlayer player, ItemStack stack, ServerLevel level) {
        String trimName = getTrimTemplateName(stack);
        if (trimName == null) return true; // not a trim template, allow

        TrimWorldData data = TrimWorldData.get(level);

        if (data.isClaimed(trimName)) {
            // Already exists in the world — destroy this copy
            stack.setCount(0);
            player.displayClientMessage(Component.literal(
                "\u00a7c\u26A0 The \u00a7e" + capitalize(trimName) + "\u00a7c trim already exists in this world! " +
                "Only one can ever exist."), false);
            return false;
        }

        // First time — claim it
        data.claim(trimName);
        player.displayClientMessage(Component.literal(
            "\u00a76\u2605 You found the world's only \u00a7e" + capitalize(trimName) +
            "\u00a76 trim! \u00a77(4 uses remaining)"), false);
        return true;
    }

    /**
     * Called when a trim template is used at a smithing table.
     * Reduces uses and destroys when depleted.
     */
    public static boolean onUseTrimTemplate(ServerPlayer player, ItemStack templateStack, ServerLevel level) {
        String trimName = getTrimTemplateName(templateStack);
        if (trimName == null) return true;

        TrimWorldData data = TrimWorldData.get(level);
        boolean consumed = data.consumeUse(trimName);

        if (!consumed) {
            player.displayClientMessage(Component.literal(
                "\u00a7c This trim template is out of uses!"), false);
            return false;
        }

        int remaining = data.getUses(trimName);
        if (remaining == 0) {
            templateStack.setCount(0);
            player.displayClientMessage(Component.literal(
                "\u00a7c\uD83D\uDD25 The \u00a7e" + capitalize(trimName) +
                "\u00a7c trim template crumbled to dust! \u00a77(No uses left)"), false);
        } else {
            player.displayClientMessage(Component.literal(
                "\u00a77Trim template: \u00a7e" + remaining + " use(s) remaining"), true);
        }
        return true;
    }

    /**
     * Checks if a player has a full matching set of 4 armor pieces
     * all wearing the SAME trim pattern.
     */
    public static boolean hasFullMatchingSet(net.minecraft.world.entity.player.Player player) {
        String trimPattern = null;
        int count = 0;

        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) return false; // bare slot = no full set

            String pattern = trim.pattern().getRegisteredName().replace("minecraft:", "");
            if (trimPattern == null) {
                trimPattern = pattern;
            } else if (!trimPattern.equals(pattern)) {
                return false; // mismatched patterns
            }
            count++;
        }

        return count == 4 && trimPattern != null;
    }

    /** Gets the trim name from a smithing template item */
    public static String getTrimTemplateName(ItemStack stack) {
        // Smithing templates have IDs like "minecraft:sentry_armor_trim_smithing_template"
        String id = stack.getItem().toString();
        for (String name : ALL_TRIM_NAMES) {
            if (id.contains(name)) return name;
        }
        return null;
    }

    public static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
