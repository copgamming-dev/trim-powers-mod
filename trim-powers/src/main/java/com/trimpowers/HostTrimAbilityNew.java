package com.trimpowers;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class HostTrimAbilityNew {

    private static final Map<UUID, String> originalNames = new HashMap<>();

    public static boolean hasHostTrim(ServerPlayer player) {
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String p = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String m = trim.material().getRegisteredName().replace("minecraft:", "");
            if (p.equals("host") || m.equals("host")) return true;
        }
        return false;
    }

    public static void disguiseAs(ServerPlayer disguiser, String targetName, MinecraftServer server) {
        if (!hasHostTrim(disguiser)) {
            disguiser.displayClientMessage(Component.literal("\u00a77Need \u00a7dhost trim\u00a77!"), true);
            return;
        }

        ServerPlayer target = server.getPlayerList().getPlayerByName(targetName);
        if (target == null) {
            disguiser.displayClientMessage(Component.literal("\u00a7c" + targetName + " is not online!"), true);
            return;
        }
        if (target.getUUID().equals(disguiser.getUUID())) {
            disguiser.displayClientMessage(Component.literal("\u00a77You can't disguise as yourself!"), true);
            return;
        }

        // Store original name
        originalNames.putIfAbsent(disguiser.getUUID(), disguiser.getName().getString());

        // Set display name
        disguiser.setCustomName(Component.literal(target.getName().getString()));
        disguiser.setCustomNameVisible(true);

        disguiser.displayClientMessage(
            Component.literal("\u00a7d\uD83D\uDC64 Disguised as \u00a7f" + targetName + "\u00a7d!"), false);
        target.displayClientMessage(
            Component.literal("\u00a7c\u26A0 Someone is wearing your face..."), false);
    }

    public static void undisguise(ServerPlayer player) {
        originalNames.remove(player.getUUID());
        player.setCustomName(null);
        player.setCustomNameVisible(false);
        player.displayClientMessage(Component.literal("\u00a77Disguise removed."), false);
    }
}
