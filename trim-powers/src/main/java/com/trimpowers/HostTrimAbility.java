package com.trimpowers;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

import java.util.*;

public class HostTrimAbility {

    // Maps disguised player -> who they're disguised as
    public static final Map<UUID, UUID> disguiseMap = new HashMap<>();
    // Track original display name
    public static final Map<UUID, String> originalNames = new HashMap<>();

    public static boolean hasHostTrim(Player player) {
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String pattern = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String material = trim.material().getRegisteredName().replace("minecraft:", "");
            if (pattern.equals("host") || material.equals("host")) return true;
        }
        return false;
    }

    /** Perform the disguise server-side */
    public static void disguiseAs(ServerPlayer disguiser, ServerPlayer target) {
        UUID did = disguiser.getUUID();

        // Store original name if first disguise
        if (!originalNames.containsKey(did)) {
            originalNames.put(did, disguiser.getName().getString());
        }

        disguiseMap.put(did, target.getUUID());

        // Change display name to match target
        disguiser.setCustomName(Component.literal(target.getName().getString()));
        disguiser.setCustomNameVisible(true);

        // Apply invisibility + glowing to self so skin swap is sell-able
        // (true skin swap requires a skin-swapping library like Fabric Tailor;
        //  here we apply the best vanilla approximation)
        disguiser.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false, true));

        // Tell the disguiser
        disguiser.displayClientMessage(
            Component.literal("§d👤 Now disguised as §f" + target.getName().getString() + "§d!"), false);

        // Tell the target privately (creepy)
        target.displayClientMessage(
            Component.literal("§c⚠ Someone is wearing your face..."), false);
    }

    /** Revert disguise */
    public static void undisguise(ServerPlayer player) {
        UUID id = player.getUUID();
        disguiseMap.remove(id);
        player.setCustomName(null);
        player.setCustomNameVisible(false);
        player.displayClientMessage(
            Component.literal("§7You reverted to yourself."), false);
    }

    public static boolean isDisguised(UUID id) {
        return disguiseMap.containsKey(id);
    }
}
